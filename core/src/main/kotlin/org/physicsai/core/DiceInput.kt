package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

/** Interprets body axes +Z, -Y and +X. The user observes the actual numbering. */
@Serializable
data class DiePose(val top: Int = 1, val front: Int = 2, val right: Int = 3) {
    init {
        val faces = listOf(top, front, right)
        require(faces.all { it in 1..6 } && faces.map { min(it, 7 - it) }.distinct().size == 3)
    }
    fun face(axis: Int): Int = when (axis) {
        1 -> right; -1 -> 7 - right
        2 -> 7 - front; -2 -> front
        3 -> top; -3 -> 7 - top
        else -> error("Unknown cube normal")
    }
}

@Serializable
data class CupPoint(val time: Double, val x: Double, val y: Double)

@Serializable
data class CupPath(val points: List<CupPoint>, val source: String, val scale: Double? = null,
                   val meanMatch: Double? = null, val sourceStartMs: Long? = null) {
    init {
        require(points.size in 6..600 && points.first() == CupPoint(0.0, 0.0, 0.0))
        require(points.last().time in .25..6.01)
        require(points.all { it.x.isFinite() && it.y.isFinite() && it.time.isFinite() })
        require(points.zipWithNext().all { (a, b) ->
            val dt = b.time - a.time
            dt in 0.0001..0.100001 && hypot(b.x - a.x, b.y - a.y) <= dt * 2.0
        })
        require(source in listOf("practice", "track"))
        if (source == "track") {
            require(scale != null && scale.isFinite() && scale > 0 && meanMatch != null && meanMatch in Motion.MIN_MATCH..1.0)
        }
    }
    val duration get() = points.last().time
    val distance get() = points.zipWithNext().sumOf { (a,b) -> hypot(b.x-a.x,b.y-a.y) }
    val maxSpeed get() = points.zipWithNext().maxOf { (a,b) -> hypot(b.x-a.x,b.y-a.y)/(b.time-a.time) }

    companion object {
        /** A smooth start and stop with an explicit practice label. */
        fun practice(amplitudeMm: Int = 60, cycles: Int = 3, seconds: Int = 2): CupPath {
            require(amplitudeMm in 0..100 && cycles in 1..4 && seconds in 2..5)
            val n = seconds * 60
            val samples = List(n + 1) { i ->
                val u = i.toDouble() / n
                val envelope = sin(PI * u).pow(2)
                val a = amplitudeMm * .001 * envelope
                val phase = 2 * PI * cycles * u
                if (i == 0) CupPoint(0.0,0.0,0.0) else CupPoint(i / 60.0, a * sin(phase), .45 * a * sin(phase * 2))
            }
            return CupPath(samples, "practice")
        }

        fun measured(track: Track): CupPath {
            val m = requireNotNull(track.calibration) { "Calibrate the table plane in Live first." }.metresPerPixel
            val s = track.samples
            val first = s.first()
            require(s.size >= 6 && s.last().ns - first.ns in 250_000_000L..6_000_000_000L) {
                "Use a track lasting 0.25 to 6 seconds with at least six positions."
            }
            require(track.forecast != null && track.returnCandidate == null && track.termination == "Stopped by user") {
                "Use an uninterrupted track. Hold still at the end, then tap Stop tracking."
            }
            val points = s.mapIndexed { index, sample ->
                if (index == 0) CupPoint(0.0,0.0,0.0) else CupPoint((sample.ns-first.ns)*1e-9,
                    (sample.position.x-first.position.x)*m,(first.position.y-sample.position.y)*m)
            }
            require(points.zipWithNext().all { (a,b) ->
                val dt = b.time-a.time
                dt in .0001.. .100001 && hypot(b.x-a.x,b.y-a.y) <= 2 * dt
            }) { "Use smoother motion below 2 m/s and fewer than 100 ms between frames." }
            val last = points.last()
            require(points.filter { last.time-it.time <= .15 }.all { hypot(last.x-it.x,last.y-it.y) <= .005 }) {
                "Finish with the cup stationary for at least 0.15 seconds."
            }
            return CupPath(points, "track", m, s.drop(1).map { it.correlation }.average(), track.captureStartMs)
        }
    }
}

@Serializable
data class DiceConfig(
    val path: CupPath, val pose: DiePose, val edgeMm: Int = 16, val massG: Int = 5,
    val widthMm: Int = 80, val heightMm: Int = 60,
    val friction: Double = .35, val restitution: Double = .35,
    val offsetMm: Int = 3, val yawError: Int = 5, val count: Int = 64, val seed: Int = 42,
    val model: String = DiceSimulation.MODEL, val hz: Int = 720, val round: Boolean = false
) {
    init {
        require(edgeMm in 12..25 && massG in 1..30)
        require(widthMm in 55..140 && heightMm in 50..140)
        require(friction in 0.0..1.0 && restitution in 0.0.. .85)
        require(offsetMm in 0..8 && yawError in 0..45 && count in listOf(32,64,128))
        require(widthMm > 2 * offsetMm + sqrt(2.0) * edgeMm)
        if (round) require(widthMm > sqrt(2.0) * (2 * offsetMm + edgeMm))
        require(hz == 720 || hz == 1440)
    }
}
