package org.physicsai.core

import kotlin.math.hypot
import kotlin.math.sqrt

@kotlinx.serialization.Serializable
data class Point(val x: Double, val y: Double) {
    val finite get() = x.isFinite() && y.isFinite()
    fun distance(other: Point) = hypot(x - other.x, y - other.y)
}

@kotlinx.serialization.Serializable
data class Observation(
    val ns: Long, val position: Point, val correlation: Double,
    val phone: PhoneSample? = null, val gyro: PhoneSample? = null, val quality: PatchQuality? = null
)
@kotlinx.serialization.Serializable
data class Calibration(
    val first: Point, val second: Point, val metres: Double,
    val tapRadiusPx: Double? = null, val lengthToleranceM: Double? = null
) {
    val pixels get() = first.distance(second)
    init {
        require(first.finite && second.finite && pixels.isFinite() && pixels >= 24.0)
        require(metres.isFinite() && metres in 0.001..1000.0)
        require((tapRadiusPx == null) == (lengthToleranceM == null))
        require(tapRadiusPx == null || (tapRadiusPx >= 0 && tapRadiusPx * 2 < pixels))
        require(lengthToleranceM == null || (lengthToleranceM >= 0 && lengthToleranceM < metres))
    }
    val metresPerPixel get() = metres / pixels
    val bounds: ClosedFloatingPointRange<Double>? get() {
        val dr = 2 * (tapRadiusPx ?: return null)
        val dl = lengthToleranceM ?: return null
        return (metres - dl) / (pixels + dr)..(metres + dl) / (pixels - dr)
    }
}

sealed interface Estimate {
    data class Withheld(val reason: String) : Estimate
    data class Forecast(
        val at: Point,
        val vx: Double, val vy: Double,
        val rmsPx: Double, val count: Int, val spanS: Double
    ) : Estimate {
        val speed get() = hypot(vx, vy)
    }
}

object Motion {
    const val MODEL = "planar-velocity/1"
    const val HORIZON = 0.25
    const val GAP_NS = 200_000_000L
    const val WINDOW_NS = 600_000_000L
    const val MIN_MATCH = 0.82

    // Center time at the last observation before taking moments to avoid large clock offsets.
    fun fit(samples: List<Observation>): Estimate {
        if (samples.size < 5) return Estimate.Withheld("Need at least five tracked frames.")
        if (samples.any { it.ns < 0 || !it.position.finite || it.correlation !in MIN_MATCH..1.0 })
            return Estimate.Withheld("Invalid or weak observation.")
        if (samples.zipWithNext().any { (a, b) -> b.ns - a.ns !in 1..GAP_NS })
            return Estimate.Withheld("Tracking gap or invalid timing.")
        val last = samples.last().ns
        val window = samples.takeLastWhile { last - it.ns <= WINDOW_NS }
        val span = (last - window.first().ns) * 1e-9
        if (window.size < 5 || span < 0.16) return Estimate.Withheld("Gathering a longer track.")
        val n = window.size
        val meanT = window.sumOf { (it.ns - last) * 1e-9 } / n
        val meanX = window.sumOf { it.position.x } / n
        val meanY = window.sumOf { it.position.y } / n
        var tt = 0.0
        var tx = 0.0
        var ty = 0.0
        for ((ns, p) in window) {
            val dt = (ns - last) * 1e-9 - meanT
            tt += dt * dt
            tx += dt * (p.x - meanX)
            ty += dt * (p.y - meanY)
        }
        val vx = tx / tt
        val vy = ty / tt
        fun at(t: Double) = Point(meanX + vx * (t - meanT), meanY + vy * (t - meanT))
        val rms = sqrt(window.sumOf {
            val d = it.position.distance(at((it.ns - last) * 1e-9))
            d * d
        } / n)
        val future = at(HORIZON)
        if (!future.finite || !rms.isFinite() || rms > 6.0)
            return Estimate.Withheld("Motion does not fit a straight path at steady speed.")
        return Estimate.Forecast(future, vx, vy, rms, n, span)
    }
}
