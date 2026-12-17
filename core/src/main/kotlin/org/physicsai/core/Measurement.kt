package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

/** Assumes a fixed frontoparallel plane. Error inputs are user-specified bounds. */
@Serializable
data class Ruler(
    val scale: Calibration, val start: Point, val end: Point, val camera: String,
    val widthPx: Int, val heightPx: Int, val model: String = "planar-ruler/1"
) {
    init {
        require(widthPx > 0 && heightPx > 0)
        require(listOf(start, end, scale.first, scale.second).all {
            it.x in 0.0..widthPx.toDouble() && it.y in 0.0..heightPx.toDouble()
        })
        require(start.distance(end) >= 8.0)
    }
    val pixels get() = start.distance(end)
    val length get() = scale.metresPerPixel * pixels
    val bearing get() = Math.toDegrees(atan2(start.y - end.y, end.x - start.x))
    val bounds get() = scale.bounds?.let {
        val delta = 2 * requireNotNull(scale.tapRadiusPx)
        max(0.0, pixels - delta) * it.start..(pixels + delta) * it.endInclusive
    }
}

data class IntervalMeasurement(
    val seconds: Double, val dx: Double, val dy: Double, val path: Double, val units: String
) {
    val displacement get() = hypot(dx, dy)
    val averageSpeed get() = path / seconds
    val vx get() = dx / seconds
    val vy get() = dy / seconds
}

data class LocalMotion(
    val position: Point, val vx: Double, val vy: Double, val ax: Double, val ay: Double,
    val rmsPx: Double, val spanSec: Double, val count: Int
) {
    val speed get() = hypot(vx, vy)
}

data class CheckResult(val eligible: Int, val comparisons: Int, val meanErrorPx: Double?, val worstPx: Double?)

object Measurement {
    const val MODEL = "local-quadratic/1"
    private const val HALF_NS = 300_000_000L
    private const val HORIZON_NS = 250_000_000L

    fun interval(track: Track, a: Int, b: Int): IntervalMeasurement? {
        val s = track.samples
        if (a !in s.indices || b !in s.indices || a == b) return null
        val start = min(a, b)
        val end = max(a, b)
        val k = track.calibration?.metresPerPixel ?: 1.0
        val first = s[start]
        val last = s[end]
        var path = 0.0
        for (i in start until end) {
            if (s[i+1].ns - s[i].ns !in 1..Motion.GAP_NS) return null
            path += s[i].position.distance(s[i+1].position)
        }
        val seconds = (last.ns - first.ns) * 1e-9
        if (seconds < 0.001) return null
        return IntervalMeasurement(seconds, (last.position.x - first.position.x) * k,
            (last.position.y - first.position.y) * k, path * k, if (track.calibration == null) "px" else "m")
    }

    /** Retrospective only. Orthogonalize the quadratic term against constant and linear terms. */
    fun local(samples: List<Observation>, index: Int): LocalMotion? {
        if (index !in samples.indices) return null
        val center = samples[index].ns
        var left = index
        var right = index
        while (left > 0 && center - samples[left-1].ns <= HALF_NS) left--
        while (right < samples.lastIndex && samples[right+1].ns - center <= HALF_NS) right++
        val n = right - left + 1
        val span = (samples[right].ns - samples[left].ns) * 1e-9
        if (n < 7 || span < .24 || index - left < 2 || right - index < 2) return null
        val t = DoubleArray(n) { (samples[it + left].ns - center) * 1e-9 }
        val mean = t.average()
        var s2 = 0.0
        var s3 = 0.0
        var mx = 0.0
        var my = 0.0
        for (i in t.indices) {
            val s = samples[i + left]
            if (s.ns < 0 || !s.position.finite || s.correlation !in Motion.MIN_MATCH..1.0 ||
                (i > 0 && s.ns - samples[left + i - 1].ns !in 1..Motion.GAP_NS)) return null
            t[i] -= mean
            s2 += t[i] * t[i]
            s3 += t[i] * t[i] * t[i]
            mx += s.position.x
            my += s.position.y
        }
        mx /= n
        my /= n
        if (s2 < 1e-8) return null
        val tilt = s3 / s2
        fun q(u: Double) = u * u - s2 / n - tilt * u
        var qq = 0.0
        var lx = 0.0
        var ly = 0.0
        var cx = 0.0
        var cy = 0.0
        for (i in t.indices) {
            val p = samples[left + i].position
            val v = q(t[i])
            qq += v * v
            lx += (p.x - mx) * t[i]
            ly += (p.y - my) * t[i]
            cx += (p.x - mx) * v
            cy += (p.y - my) * v
        }
        if (qq < 1e-7) return null
        lx /= s2
        ly /= s2
        cx /= qq
        cy /= qq
        fun fit(u: Double) = Point(mx + lx * u + cx * q(u), my + ly * u + cy * q(u))
        val rms = sqrt(t.indices.sumOf { i ->
            val d = fit(t[i]).distance(samples[left + i].position)
            d * d
        } / n)
        if (!rms.isFinite() || rms > 6.0) return null
        return LocalMotion(fit(-mean), lx - cx * (2 * mean + tilt), ly - cy * (2 * mean + tilt),
            2 * cx, 2 * cy, rms, span, n)
    }

    /** Fit prefixes only. Do not interpolate a later position or reuse it when fitting. */
    fun check(samples: List<Observation>): CheckResult {
        var eligible = 0
        var count = 0
        var total = 0.0
        var worst = 0.0
        var cursor = 0
        var left = 0
        for (i in samples.indices) {
            if (samples.last().ns - samples[i].ns < HORIZON_NS) break
            while (samples[i].ns - samples[left].ns > Motion.WINDOW_NS) left++
            if (i - left < 4 || samples[i].ns - samples[left].ns < 160_000_000L) continue
            while (cursor < samples.lastIndex && samples[cursor].ns - samples[i].ns < HORIZON_NS) cursor++
            fun skew(j: Int) = abs(samples[j].ns - samples[i].ns - HORIZON_NS)
            val j = if (cursor > i + 1 && skew(cursor - 1) < skew(cursor)) cursor - 1 else cursor
            if (skew(j) > 15_000_000L) continue
            eligible++
            val forecast = Motion.fit(samples.subList(left, i + 1)) as? Estimate.Forecast ?: continue
            val error = forecast.at.distance(samples[j].position)
            worst = max(worst, error)
            total += error
            count++
        }
        return CheckResult(eligible, count, if (count > 0) total / count else null, worst.takeIf { count > 0 })
    }
}
