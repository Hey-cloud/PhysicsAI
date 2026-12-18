package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

/** A lock never contains the later observation in its prediction inputs. */
@Serializable
data class DiceTrial(
    val forecast: DiceForecast,
    val lockedMs: Long,
    val result: Int? = null,
    val revealedMs: Long? = null,
    val comparison: TrialComparison? = null,
    val light: Lighting = Lighting.UNKNOWN
) {
    init {
        require(lockedMs > 0)
        require(forecast.generatedMs?.let { it<=lockedMs } != false)
        require(light == Lighting.UNKNOWN || measured)
        comparison?.checkBeforeLock(forecast,lockedMs)
        require((result == null) == (revealedMs == null))
        require(result == null || (result in 1..6 && revealedMs!! >= lockedMs))
    }
    fun reveal(face: Int, now: Long): DiceTrial {
        check(result == null)
        return copy(result = face, revealedMs = now)
    }
    val measured get() = forecast.config.path.source == "track"
    val score get() = result?.let { face -> forecast.probabilities?.let { score(it, face) } }

    companion object {
        val uniform = List(6) { 1.0/6 }
        fun score(p: List<Double>, face: Int): DiceScore {
            require(face in 1..6 && p.size == 6 && p.all { it in 0.0..1.0 } && abs(p.sum()-1.0) < 1e-8)
            val brier = p.indices.sumOf { (p[it] - if (it == face-1) 1.0 else 0.0).pow(2) }
            return DiceScore(brier, -ln(p[face-1]))
        }
    }
}

data class DiceScore(val brier: Double, val logLoss: Double)

data class DiceStats(val measured: Int, val pending: Int, val withheld: Int, val scored: Int,
                     val unique: Int, val hits: Int, val mean: DiceScore?) {
    companion object {
        fun of(trials: List<DiceTrial>): DiceStats {
            val measured = trials.filter { it.measured }
            val completed = measured.filter { it.result != null }
            val scores = completed.mapNotNull { it.score }
            val leaders = completed.filter { it.forecast.leader != null }
            val mean = if (scores.isEmpty()) null else DiceScore(scores.map { it.brier }.average(), scores.map { it.logLoss }.average())
            return DiceStats(measured.size, measured.size-completed.size, completed.size-scores.size,
                scores.size, leaders.size, leaders.count { it.forecast.leader == it.result }, mean)
        }
    }
}

fun DiceTrial.toCsv(): String = buildString {
    append("face,settled,model_probability,uniform,locked_ms,revealed_ms,actual,practice,unresolved,brier,log_loss")
    if (comparison != null) append(",second_version,second_probability,second_brier,second_log_loss")
    append("\r\n")
    val p = forecast.probabilities
    val metrics = score
    val alternative = comparison?.let { v -> result?.let { DiceTrial.score(v.p,it) } }
    for (i in 0..5) {
        append(listOf(i+1, forecast.settled[i], p?.get(i), 1.0/6, lockedMs, revealedMs, result,
            if (measured) 0 else 1, forecast.config.count-forecast.resolved, metrics?.brier, metrics?.logLoss)
            .joinToString(",") { it?.toString().orEmpty() })
        comparison?.let {
            append(",${it.modelId},${it.p[i]},${alternative?.brier ?: ""},${alternative?.logLoss ?: ""}")
        }
        append("\r\n")
    }
}
