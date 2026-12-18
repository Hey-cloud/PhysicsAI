package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*
import java.util.Random

/** Derived inputs only. Never copy camera points, images, notes or phone readings. */
@Serializable
data class TrialFeatures(
    val probabilities: List<Double>,
    val start: Int,
    val round: Boolean,
    val closed: Boolean,
    val duration: Double,
    val peakSpeed: Double,
    val sourceModel: String
) {
    init {
        require(probabilities.size == 6 && probabilities.all { it > 0 && it <= 1 } &&
            abs(probabilities.sum()-1) < 1e-8)
        require(start in 1..6 && duration in .25..CupPath.MAX_SECONDS && peakSpeed in 0.0..2.00001)
        require(sourceModel in setOf(DiceSimulation.MODEL,DiceSimulation.EXTENDED,DiceSimulation.LEGACY,EXAMPLE))
        require(duration <= 6.01 || sourceModel == DiceSimulation.EXTENDED)
    }
    val vessel get() = (if (round) "Round" else "Square") + if (closed) " · closed" else " · table"

    companion object {
        const val EXAMPLE = "synthetic-scores/1"
        fun from(f: DiceForecast): TrialFeatures {
            val c = f.config
            require(c.path.source == "track")
            return TrialFeatures(requireNotNull(f.probabilities),c.pose.top,c.round,c.closed,
                c.path.duration,c.path.maxSpeed,c.model)
        }
    }
}

@Serializable
data class LabeledTrial(val inputs: TrialFeatures, val actual: Int, val conditions: CaptureConditions? = null) {
    init {
        require(actual in 1..6)
        require(conditions == null || inputs.sourceModel != TrialFeatures.EXAMPLE)
    }
}

enum class Cohort(val title: String) {
    ALL("All vessels"), ROUND("Round"), SQUARE("Square"), CLOSED("Closed"), TABLE("On table");
    fun accepts(f: TrialFeatures) = when (this) {
        ALL -> true
        ROUND -> f.round
        SQUARE -> !f.round
        CLOSED -> f.closed
        TABLE -> !f.closed
    }
}

@Serializable
data class AuditCounts(val practice: Int = 0,val pending: Int = 0,val withheld: Int = 0,
                       val chronology: Int = 0,val duplicate: Int = 0,val unreadable: Int = 0) {
    init { require(listOf(practice,pending,withheld,chronology,duplicate,unreadable).all { it in 0..TrainingPool.MAX }) }
    val excluded get() = practice+pending+withheld+chronology+duplicate+unreadable
}

data class TrainingPool(val rows: List<LabeledTrial>,val audit: AuditCounts, val synthetic: Boolean) {
    init {
        require(rows.size+audit.excluded <= MAX)
        require(rows.all { (it.inputs.sourceModel == TrialFeatures.EXAMPLE) == synthetic })
    }
    companion object {
        const val MAX = 500

        /** ID order is independent of the wall clock. Keep only strictly sequential observations. */
        fun prepare(locks: List<Pair<Long,DiceTrial>>,unreadable: Int = 0): TrainingPool {
            require(locks.size+unreadable <= MAX)
            var practice = 0
            var pending = 0
            var withheld = 0
            var chronology = 0
            var duplicates = 0
            var lastReveal = 0L
            val seen = mutableSetOf<Long>()
            val ids = mutableSetOf<Long>()
            val keep = mutableListOf<LabeledTrial>()
            for ((id,lock) in locks.sortedBy { it.first }) {
                val f = lock.forecast
                val path = f.config.path
                val start = path.sourceStartMs
                val reveal = lock.revealedMs
                when {
                    !lock.measured -> practice++
                    !ids.add(id) || (start != null && !seen.add(start)) -> duplicates++
                    reveal == null -> pending++
                    f.withheld -> withheld++
                    start == null || start <= lastReveal || start >= lock.lockedMs ||
                        lock.lockedMs-start < (path.duration*1000).toLong() || reveal <= lock.lockedMs -> chronology++
                    else -> {
                        keep += LabeledTrial(TrialFeatures.from(f),requireNotNull(lock.result),CaptureConditions.of(lock))
                        lastReveal = reveal
                    }
                }
            }
            return TrainingPool(keep,AuditCounts(practice,pending,withheld,chronology,duplicates,unreadable),false)
        }

        /** Reproducible statistical exercise. There is no physical die or claimed observation. */
        fun example(): TrainingPool {
            val rng = Random(6143)
            val rows = List(180) { i ->
                val start = rng.nextInt(6)+1
                val speed = rng.nextDouble()*1.6
                val round = i%2 == 0
                val closed = i%4 < 2
                val weights = List(6) { -ln(1-rng.nextDouble())+.01 }
                val p = weights.map { it/weights.sum() }
                val features = TrialFeatures(p,start,round,closed,.5+rng.nextDouble()*4,speed,TrialFeatures.EXAMPLE)
                // A known start-face effect, decreasing with speed, plus a noisy score distribution.
                val y = if (rng.nextDouble() < exp(-speed*1.8)) start else {
                    val u = rng.nextDouble()
                    var sum = 0.0
                    (1..6).first { face -> sum += p[face-1]; u < sum || face == 6 }
                }
                LabeledTrial(features,y)
            }
            return TrainingPool(rows,AuditCounts(),true)
        }
    }
}
