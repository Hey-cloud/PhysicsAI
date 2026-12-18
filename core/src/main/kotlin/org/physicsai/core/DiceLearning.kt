package org.physicsai.core

import kotlinx.serialization.Serializable
import java.security.MessageDigest
import kotlin.math.*

/** Learn an additive correction to the six log probabilities, with shared slopes and face intercepts. */
@Serializable
data class DiceFit(val penalty: Double,val weights: List<Double>,val version: String = MODEL) {
    init {
        require(version == MODEL && penalty in penalties)
        require(weights.size == TERMS && weights.all { it.isFinite() && abs(it) <= 20 })
    }

    fun predict(inputs: TrialFeatures): List<Double> =
        predict(design(inputs),weights.toDoubleArray()).toList()

    companion object {
        const val MODEL = "dice-correction/1"
        private const val TERMS = 12
        val penalties = listOf(.01,.08,.5)

        // The training design contains no target, timestamps, filenames or record identifiers.
        private fun design(x: TrialFeatures) = Array(6) { i ->
            val initial = if (i+1 == x.start) 1.0 else .0
            DoubleArray(TERMS).apply {
                this[i] = 1.0
                this[6] = ln(x.probabilities[i])/4
                this[7] = initial
                this[8] = initial*x.peakSpeed/2
                this[9] = initial*x.duration/6
                this[10] = if (x.closed) initial else .0
                this[11] = if (x.round) initial else .0
            }
        }

        private fun predict(x: Array<DoubleArray>,w: DoubleArray): DoubleArray {
            val logits = DoubleArray(6) { i ->
                var z = 4*x[i][6]
                for (j in w.indices) z += x[i][j]*w[j]
                z
            }
            val high = logits.max()
            var total = .0
            for (i in logits.indices) {
                logits[i] = exp(logits[i]-high)
                total += logits[i]
            }
            for (i in logits.indices) logits[i] /= total
            return logits
        }

        internal fun train(rows: List<LabeledTrial>, penalty: Double, check: () -> Unit): DiceFit {
            require(rows.isNotEmpty() && penalty in penalties)
            val inputs = rows.map { design(it.inputs) }
            val w = DoubleArray(TERMS)
            val gradient = DoubleArray(TERMS)
            repeat(160) {
                check()
                gradient.fill(.0)
                for (n in rows.indices) {
                    val x = inputs[n]
                    val p = predict(x,w)
                    for (i in p.indices) {
                        val error = p[i] - if (i+1 == rows[n].actual) 1.0 else 0.0
                        for (j in w.indices) gradient[j] += error*x[i][j]
                    }
                }
                for (j in w.indices) w[j] -= .35*(gradient[j]/rows.size + penalty*w[j])
            }
            return DiceFit(penalty,w.toList())
        }
    }
}

/** Order and exact derived rows are retained. Absolute capture times stay in the source journal. */
@Serializable
data class LearningStudy(
    val synthetic: Boolean, val cohort: Cohort,val audit: AuditCounts,val filtered: Int,
    val rows: List<LabeledTrial>, val model: DiceFit,val validationLosses: List<Double>,
    val protocol: String = "forward-60-20-20/1"
) {
    init {
        require(protocol == "forward-60-20-20/1" && rows.size in MIN..TrainingPool.MAX)
        require(filtered in 0..TrainingPool.MAX && rows.size+filtered+audit.excluded <= TrainingPool.MAX)
        require(rows.all { cohort.accepts(it.inputs) && (it.inputs.sourceModel == TrialFeatures.EXAMPLE) == synthetic })
        require(validationLosses.size == DiceFit.penalties.size && validationLosses.all { it.isFinite() && it >= 0 })
        require(model.penalty == DiceFit.penalties[validationLosses.indexOf(validationLosses.min())])
    }
    val trainEnd get() = rows.size*3/5
    val testStart get() = rows.size*4/5
    val train get() = rows.subList(0,trainEnd)
    val validation get() = rows.subList(trainEnd,testStart)
    val test get() = rows.drop(testStart)
    val reference get() = frequencies(train)
    val versionId get() = model.identifier(cohort,synthetic)

    /** A simple training support check, not a guarantee of in-distribution data. */
    fun outside(x: TrialFeatures): Boolean {
        val seen = train.map { it.inputs }
        return !cohort.accepts(x) || seen.none { it.vessel == x.vessel && it.sourceModel == x.sourceModel } ||
            x.duration !in seen.minOf { it.duration }..seen.maxOf { it.duration } ||
            x.peakSpeed !in seen.minOf { it.peakSpeed }..seen.maxOf { it.peakSpeed }
    }

    companion object {
        const val MIN = 30
        fun frequencies(training: List<LabeledTrial>): List<Double> =
            (1..6).map { i -> (training.count { it.actual == i }+.5)/(training.size+3.0) }

        fun fit(pool: TrainingPool, cohort: Cohort, check: () -> Unit = {}): LearningStudy {
            val rows = pool.rows.filter { cohort.accepts(it.inputs) }
            require(rows.size >= MIN) { "Select at least $MIN eligible trials." }
            val trainEnd = rows.size*3/5
            val train = rows.take(trainEnd)
            val validation = rows.subList(trainEnd,rows.size*4/5)
            val models = DiceFit.penalties.map { DiceFit.train(train,it,check) }
            val losses = models.map { candidate ->
                validation.map { -ln(candidate.predict(it.inputs)[it.actual-1]) }.average()
            }
            val chosen = models[losses.indexOf(losses.min())]
            return LearningStudy(pool.synthetic,cohort,pool.audit,pool.rows.size-rows.size,rows,chosen,losses)
        }
    }
}

// Use exact coefficient bits so Android and desktop floating-point formatters cannot change a version.
internal fun DiceFit.identifier(cohort: Cohort, synthetic: Boolean): String {
    val text = listOf("forward-60-20-20/1",version,penalty.toBits(),weights.map { it.toBits() },
        cohort.name,synthetic).joinToString("|")
    return MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).take(8)
        .joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') }
}
