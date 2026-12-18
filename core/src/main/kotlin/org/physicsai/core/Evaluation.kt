package org.physicsai.core

import kotlin.math.*

enum class Predictor(val title: String) {
    FIT("Fitted"), LOCK("Original"), HISTORY("Frequency"), UNIFORM("Uniform")
}

data class ReliabilityBin(val lower: Int,val count: Int,val confidence: Double,val observed: Double)
data class Accuracy(val hits: Int,val total: Int) {
    val fraction get() = if (total == 0) null else hits.toDouble()/total
    /** Approximate 95% binomial interval. Does not correct for dependent trials. */
    fun wilson(): ClosedFloatingPointRange<Double>? {
        val p = fraction ?: return null
        val z = 1.959963984540054
        val z2 = z*z
        val center = (p*total + z2/2)/(total + z2)
        val radius = z*sqrt(p*(1-p)*total+z2/4)/(total+z2)
        return max(0.0,center-radius)..min(1.0,center+radius)
    }
}

data class PredictionScore(val p: List<Double>,val face: Int) {
    val score = DiceTrial.score(p,face)
    val entropy = -p.sumOf { if (it == 0.0) 0.0 else it*log2(it) }
    private val order = p.indices.sortedByDescending { p[it] }
    val confidence = p[order[0]]
    val winner = if (confidence-p[order[1]] > 1e-12) order[0]+1 else null
    val topTwo = if (p[order[1]]-p[order[2]] > 1e-12) (face-1) in order.take(2) else null
    val topThree = if (p[order[2]]-p[order[3]] > 1e-12) (face-1) in order.take(3) else null
}

data class ModelReport(val predictions: List<PredictionScore>) {
    init { require(predictions.isNotEmpty()) }
    val brier = predictions.map { it.score.brier }.average()
    val logLoss = predictions.map { it.score.logLoss }.average()
    val entropy = predictions.map { it.entropy }.average()
    private val unique = predictions.filter { it.winner != null }
    val topOne = Accuracy(unique.count { it.winner == it.face },unique.size)
    val topTwo = Accuracy(predictions.count { it.topTwo == true },predictions.count { it.topTwo != null })
    val topThree = Accuracy(predictions.count { it.topThree == true },predictions.count { it.topThree != null })
    val bins = (0..4).map { i ->
        val items = unique.filter { min(4,(it.confidence*5).toInt()) == i }
        if (items.isEmpty()) ReliabilityBin(i*20,0,.0,.0)
        else ReliabilityBin(i*20,items.size,items.map { it.confidence }.average(),
            items.count { it.winner == it.face }.toDouble()/items.size)
    }
    val calibrationError = if (unique.isEmpty()) null
        else bins.sumOf { it.count*abs(it.confidence-it.observed) }/unique.size
    // Last column holds ambiguous results, so every row sums to the actual label count.
    val matrix = (1..6).map { face ->
        (1..7).map { predicted -> predictions.count { it.face == face && (it.winner ?: 7) == predicted } }
    }
}

data class ComparisonGroup(val name: String,val count: Int,val fitted: Double,val original: Double)
data class ScoreWindow(val first: Int,val last: Int,val fit: ModelReport,val original: ModelReport)

class Evaluation(val study: LearningStudy) {
    private val test = study.test
    val models = Predictor.entries.associateWith { type ->
        val fixed = study.reference
        ModelReport(test.map { row ->
            val p = when (type) {
                Predictor.FIT -> study.model.predict(row.inputs)
                Predictor.LOCK -> row.inputs.probabilities
                Predictor.HISTORY -> fixed
                Predictor.UNIFORM -> DiceTrial.uniform
            }
            PredictionScore(p,row.actual)
        })
    }
    val outside = test.count { study.outside(it.inputs) }
    val trends = run {
        val count = min(5,test.size/3)
        List(count) { i ->
            val first = i*test.size/count
            val end = (i+1)*test.size/count
            fun part(type: Predictor) = ModelReport(models.getValue(type).predictions.subList(first,end))
            ScoreWindow(first+1,end,part(Predictor.FIT),part(Predictor.LOCK))
        }
    }
    fun faceGaps(type: Predictor): List<Double> = (0..5).map { face ->
        models.getValue(type).predictions.map { it.p[face] - if (it.face == face+1) 1.0 else 0.0 }.average()
    }
    val initial = Accuracy(test.count { it.inputs.start == it.actual },test.size)
    val trainLabels = (1..6).map { f -> study.train.count { it.actual == f } }
    val testLabels = (1..6).map { f -> test.count { it.actual == f } }
    val labelShift = trainLabels.indices.sumOf { i ->
        abs(trainLabels[i].toDouble()/study.train.size-testLabels[i].toDouble()/test.size)
    } / 2
    private fun groups(label: (Int) -> String) = test.indices.groupBy(label).map { (key,indices) ->
        fun mean(type: Predictor) = indices.map { models.getValue(type).predictions[it].score.brier }.average()
        ComparisonGroup(key,indices.size,mean(Predictor.FIT),mean(Predictor.LOCK))
    }
    val slices = groups { test[it].inputs.vessel } + groups { test[it].inputs.sourceModel } +
        groups { if (it < test.size/2) "Earlier test rows" else "Later test rows" } +
        groups { if (test[it].inputs.duration < 2.0) "Motion under 2 s" else "Motion ≥ 2 s" } +
        if (test.none { it.conditions != null }) emptyList() else
            groups { "Light · " + (test[it].conditions?.light ?: Lighting.UNKNOWN).label } +
            groups { i -> test[i].conditions?.let {
                if (it.similarity < .95) "Similarity < 0.95" else "Similarity ≥ 0.95"
            } ?: "Similarity unknown" } +
            groups { i -> test[i].conditions?.let {
                if (it.sampleHz < 25) "Sampling < 25 Hz" else "Sampling ≥ 25 Hz"
            } ?: "Sampling unknown" }
}

/** Generated solely from a saved study. No free text or private capture times. */
fun LearningStudy.writeLearningCsv(out: Appendable) {
    val fields = (1..6).joinToString(",") { "original_$it" }
    val fitted = (1..6).joinToString(",") { "fit_$it" }
    val conditions = rows.any { it.conditions != null }
    out.append("number,source,split,top,round,closed,duration_s,peak_m_s,original_model,actual,$fields,$fitted,fit_brier,fit_log_loss")
    if (conditions) out.append(",lighting,mean_similarity,sample_hz")
    out.append("\r\n")
    rows.forEachIndexed { i,row ->
        val x = row.inputs
        val split = when {
            i < trainEnd -> "train"
            i < testStart -> "validation"
            else -> "test"
        }
        val p = model.predict(x)
        val score = DiceTrial.score(p,row.actual)
        val source = if (synthetic) "example" else "recorded"
        out.append(listOf(i+1,source,split,x.start,x.round,x.closed,x.duration,x.peakSpeed,x.sourceModel,row.actual)
            .joinToString(","))
        out.append(",${x.probabilities.joinToString(",")},${p.joinToString(",")},${score.brier},${score.logLoss}")
        if (conditions) out.append(row.conditions?.let { ",${it.light},${it.similarity},${it.sampleHz}" } ?: ",,,")
        out.append("\r\n")
    }
}
