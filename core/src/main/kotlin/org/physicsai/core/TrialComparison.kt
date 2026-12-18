package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.abs

/** Optional second prediction. Never replaces or edits the original simulation. */
@Serializable
data class TrialComparison(
    val modelId: String, val trainedMs: Long, val p: List<Double>,
    val fit: DiceFit, val cohort: Cohort, val imported: Boolean = false
) {
    init {
        require(modelId == fit.identifier(cohort,false) && trainedMs > 0)
        require(p.size == 6 && p.all { it > 0 && it <= 1 } && abs(p.sum()-1) < 1e-8)
    }
    fun checkBeforeLock(forecast: DiceForecast,lockTime: Long) {
        val path = forecast.config.path
        val start = requireNotNull(path.sourceStartMs)
        require(trainedMs < start && start < lockTime && lockTime-start >= (path.duration*1000).toLong())
        val x = TrialFeatures.from(forecast)
        require(cohort.accepts(x))
        val expected = fit.predict(x)
        require(p.indices.all { abs(p[it]-expected[it]) <= 1e-10 })
    }
}

fun Record.proposeComparison(forecast: DiceForecast): TrialComparison {
    val saved = requireNotNull(study) { "Select a saved learning study." }
    require(!saved.synthetic) { "Example models cannot be used on a recording." }
    val path = forecast.config.path
    require(path.source == "track" && createdMs < (path.sourceStartMs ?: 0)) {
        "Use a new recording made after saving this version."
    }
    require(!forecast.withheld) { "A withheld forecast cannot be corrected." }
    val x = TrialFeatures.from(forecast)
    require(!saved.outside(x)) {
        "This recording falls outside the training range for vessel, model, speed or duration."
    }
    return TrialComparison(saved.versionId,createdMs,saved.model.predict(x),saved.model,saved.cohort,importedStudy)
}

data class VersionScores(val version: String,val count: Int,val original: Double,val fitted: Double)

fun lockedScores(trials: List<Pair<Long,DiceTrial>>): List<VersionScores> =
    trials.map { it.second }.filter { it.comparison != null && it.result != null && it.revealedMs!! > it.lockedMs }
        .groupBy { it.comparison!!.modelId }.map { (id,items) ->
            VersionScores(id,items.size,items.map { it.score!!.brier }.average(),
                items.map { DiceTrial.score(it.comparison!!.p,it.result!!).brier }.average())
        }
