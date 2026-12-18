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
data class CupPoint(val time: Double, val x: Double, val y: Double, val yaw: Double = 0.0, val lift: Double = 0.0)

/** The two marks lie in a fixed horizontal plane. Convert preview Y-down to world Y-up. */
fun markerAngle(center: Point, mark: Point) = atan2(center.y-mark.y, mark.x-center.x)

internal fun relativeTurns(samples: List<Observation>, marks: List<Observation>, camera: String): DoubleArray {
    val result = DoubleArray(samples.size)
    if (marks.isEmpty()) return result
    require(camera != "Front") { "Use the rear camera to measure lid rotation." }
    val radius = samples.first().position.distance(marks.first().position)
    require(radius >= 36) { "Place the second mark at least 36 preview pixels from the center." }
    var previous = markerAngle(samples.first().position, marks.first().position)
    for (i in 1..samples.lastIndex) {
        val p = samples[i].position
        val m = marks[i].position
        require(abs(p.distance(m)/radius - 1) <= .10) { "Marker spacing changed. Keep both marks level and visible." }
        val angle = markerAngle(p, m)
        val delta = atan2(sin(angle-previous), cos(angle-previous))
        val dt = (samples[i].ns - samples[i-1].ns) * 1e-9
        require(abs(delta) <= min(10.0 * dt, Math.toRadians(25.0))) { "Turn more slowly and keep both marks visible." }
        result[i] = result[i-1] + delta
        previous = angle
    }
    return result
}

@Serializable
data class CupPath(val points: List<CupPoint>, val source: String, val scale: Double? = null,
                   val meanMatch: Double? = null, val sourceStartMs: Long? = null,
                   val markMatch: Double? = null) {
    init {
        require(points.size in 6..600 && points.first() == CupPoint(0.0, 0.0, 0.0))
        require(points.last().time in .25..MAX_SECONDS)
        require(points.all { it.x.isFinite() && it.y.isFinite() && it.time.isFinite() &&
            it.yaw.isFinite() && it.lift in 0.0..0.1 })
        require(points.zipWithNext().all { (a, b) ->
            val dt = b.time - a.time
            dt in 0.0001..0.100001 && hypot(b.x - a.x, b.y - a.y) <= dt * 2.0 &&
                abs(b.yaw-a.yaw) <= dt * 16 && abs(b.lift-a.lift) <= dt * 2
        })
        require(source in listOf("practice", "track"))
        if (source == "track") {
            require(markMatch == null || markMatch in Motion.MIN_MATCH..1.0)
            require(points.all { it.lift == 0.0 && (markMatch != null || it.yaw == 0.0) })
            require(scale != null && scale.isFinite() && scale > 0 && meanMatch != null && meanMatch in Motion.MIN_MATCH..1.0)
        }
    }
    val duration get() = points.last().time
    val worstGap get() = points.zipWithNext { a,b -> b.time-a.time }.max()
    val turn get() = points.zipWithNext().sumOf { (a,b) -> abs(b.yaw-a.yaw) }
    val maxLift get() = points.maxOf { it.lift }
    val distance get() = points.zipWithNext().sumOf { (a,b) -> hypot(b.x-a.x,b.y-a.y) }
    val maxSpeed get() = points.zipWithNext().maxOf { (a,b) -> hypot(b.x-a.x,b.y-a.y)/(b.time-a.time) }

    companion object {
        const val MAX_SECONDS = 15.0
        const val GATE = "cup-planar/2"
        /** A smooth start and stop with an explicit practice label. */
        fun practice(amplitudeMm: Int = 60, cycles: Int = 3, seconds: Int = 2,
                     turnDegrees: Int = 0, liftMm: Int = 0): CupPath {
            require(amplitudeMm in 0..100 && cycles in 1..4 && seconds in 2..5)
            require(turnDegrees in 0..60 && liftMm in 0..80)
            val n = seconds * 60
            val samples = List(n + 1) { i ->
                val u = i.toDouble() / n
                val envelope = sin(PI * u).pow(2)
                val a = amplitudeMm * .001 * envelope
                val phase = 2 * PI * cycles * u
                if (i == 0) CupPoint(0.0,0.0,0.0) else CupPoint(i / 60.0, a * sin(phase), .45 * a * sin(phase * 2),
                    Math.toRadians(turnDegrees.toDouble()) * envelope * sin(phase),
                    .001 * liftMm * sin(phase).pow(2))
            }
            return CupPath(samples, "practice")
        }

        fun measured(track: Track): CupPath {
            val m = requireNotNull(track.calibration) { "Calibrate the table plane in Live first." }.metresPerPixel
            val s = track.samples
            val first = s.first()
            require(s.size >= 6 && s.last().ns - first.ns in 250_000_000L..15_000_000_000L) {
                "Use a track lasting 0.25 to 15 seconds with at least six positions."
            }
            require(s.all { it.position.x in 0.0..track.widthPx.toDouble() &&
                it.position.y in 0.0..track.heightPx.toDouble() }) { "The cup center left the image." }
            require(track.forecast != null && track.returnCandidate == null && track.termination == "Stopped by user") {
                "Use an uninterrupted track. Hold still at the end, then tap Stop tracking."
            }
            val yaw = relativeTurns(s,track.marks,track.camera)
            val points = s.mapIndexed { index, sample ->
                if (index == 0) CupPoint(0.0,0.0,0.0) else CupPoint(((sample.ns-first.ns)*1e-9).coerceAtMost(MAX_SECONDS),
                    (sample.position.x-first.position.x)*m,(first.position.y-sample.position.y)*m, yaw[index])
            }
            require(points.zipWithNext().all { (a,b) ->
                val dt = b.time-a.time
                dt in .0001.. .100001 && hypot(b.x-a.x,b.y-a.y) <= 2 * dt
            }) { "Use smoother motion below 2 m/s and fewer than 100 ms between frames." }
            val last = points.last()
            // Include the frame bracketing the boundary, even at irregular sample rates.
            val stop = s.indexOfLast { s.last().ns-it.ns >= 150_000_000L }
            val tail = points.subList(stop,points.size)
            require(tail.all { hypot(last.x-it.x,last.y-it.y) <= .005 }) {
                "Finish with the cup stationary for at least 0.15 seconds."
            }
            require(tail.all { abs(last.yaw-it.yaw) <= .055 }) {
                "Stop rotating the cup before ending the track."
            }
            return CupPath(points, "track", m, s.drop(1).map { it.correlation }.average(), track.captureStartMs,
                track.marks.takeIf { it.isNotEmpty() }?.drop(1)?.map { it.correlation }?.average())
        }
    }
}

@Serializable
data class DiceConfig(
    val path: CupPath, val pose: DiePose, val edgeMm: Int = 16, val massG: Int = 5,
    val widthMm: Int = 80, val heightMm: Int = 60,
    val friction: Double = .35, val restitution: Double = .35,
    val offsetMm: Int = 3, val yawError: Int = 5, val count: Int = 64, val seed: Int = 42,
    val model: String = if (count > 128 || path.duration > 6.01) DiceSimulation.EXTENDED else DiceSimulation.MODEL,
    val hz: Int = 720, val round: Boolean = false,
    val closed: Boolean = false, val baseFriction: Double? = null, val baseRebound: Double? = null,
    val frictionSpread: Double = 0.0
) {
    init {
        require(edgeMm in 12..25 && massG in 1..30)
        require(widthMm in 55..140 && heightMm in 50..140)
        require(friction in 0.0..1.0 && restitution in 0.0.. .85)
        require(baseFriction == null || baseFriction in 0.0..1.0)
        require(baseRebound == null || baseRebound in 0.0.. .85)
        require(closed || path.maxLift == 0.0)
        if (model == DiceSimulation.LEGACY) require(!closed && path.turn == 0.0 && path.markMatch == null &&
            baseFriction == null && baseRebound == null)
        require(offsetMm in 0..8 && yawError in 0..45 && count in listOf(32,64,128,256))
        require(model == DiceSimulation.EXTENDED || (count <= 128 && path.duration <= 6.01 && frictionSpread == 0.0))
        require(frictionSpread in 0.0..min(friction,1-friction)+1e-12)
        require(widthMm > 2 * offsetMm + sqrt(2.0) * edgeMm)
        if (round) require(widthMm > sqrt(2.0) * (2 * offsetMm + edgeMm))
        require(hz == 720 || hz == 1440)
    }
}
