package org.physicsai.core

import kotlin.math.abs

/** Post-lock diagnostics consume no reveal fields and cannot mutate the original forecast. */
enum class DiceSensitivity(val label: String) {
    RATE("Integration rate"), BUDGET("Ensemble size"), MATERIAL("Contact friction");

    fun alternative(c: DiceConfig): DiceConfig? = when (this) {
        RATE -> c.copy(hz=if (c.hz==720) 1440 else 720)
        BUDGET -> c.copy(count=if (c.count==32) 64 else c.count/2)
        MATERIAL -> {
            val delta = if (c.friction>=.5) -.05 else .05
            val next = c.friction+delta
            if (next-c.frictionSpread < -1e-12 || next+c.frictionSpread>1+1e-12) null
            else c.copy(friction=next)
        }
    }

    fun describe(c: DiceConfig) = when (this) {
        RATE -> "${c.hz} Hz"
        BUDGET -> "${c.count} draws"
        MATERIAL -> "μ = ${kotlin.math.round(c.friction*10000)/10000}"
    }

    fun compare(original: DiceForecast,check: ()->Unit = {}): SensitivityResult {
        val other = DiceSimulation.run(requireNotNull(alternative(original.config)),check=check)
        val p = original.probabilities
        val q = other.probabilities
        val distance = if (p==null || q==null) null else p.indices.sumOf { abs(p[it]-q[it]) }/2
        return SensitivityResult(other,distance)
    }
}

data class SensitivityResult(val alternative: DiceForecast, val totalVariation: Double?)
