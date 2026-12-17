package org.physicsai.core

import kotlin.math.*

/** A synthetic experiment or a retrospective cut in a real track. Return coordinates stay outside input. */
data class GapExperiment(val input: GapInput, val heldOut: Observation?, val followUps: List<Observation> = emptyList())

object GapExperiments {
    enum class Example { STRAIGHT, TURN, SLOWING, UNEXPECTED }

    fun synthetic(example: Example, millis: Int): GapExperiment {
        require(millis in 100..1500)
        val visible = List(13) { i -> Observation(50_000_000L * i, Point(64.0 + 12 * i, 180.0), 1.0) }
        fun at(ms: Int): Observation {
            val t = ms / 1000.0
            val returnPoint = when (example) {
                Example.STRAIGHT -> Point(208 + 240 * t, 180.0)
                Example.TURN -> {
                    val arc = 1.7 * min(t, .8)
                    val run = 59.5 * (1 - exp(-4 * max(0.0, t - .8)))
                    Point(208 + 140 * sin(arc) + cos(arc) * run, 180 + 140 * (cos(arc) - 1) - sin(arc) * run)
                }
                Example.SLOWING -> Point(208 + 85 * (1 - exp(-2.8 * t)), 180.0)
                Example.UNEXPECTED -> Point(12.0, 340.0)
            }
            return Observation(visible.last().ns + ms * 1_000_000L, returnPoint, 1.0)
        }
        val input = GapInput(visible, 640, 360, millis * 1_000_000L, EvidenceSource.SYNTHETIC)
        val later = (1..4).map { at(millis + it * 200) }.takeWhile { input.contains(it.position) }
        return GapExperiment(input, at(millis), later)
    }

    fun recorded(track: Track, index: Int, millis: Int): GapExperiment {
        require(index in track.samples.indices && millis in 100..1500)
        val t = track.samples[index].ns
        val prefix = track.samples.take(index + 1).takeLastWhile { t - it.ns <= Motion.WINDOW_NS }
            .map { it.copy(phone = null, gyro = null) }
        val search = track.returnCandidate.takeIf { index == track.samples.lastIndex }
        val desired = millis * 1_000_000L
        val later = search ?: track.samples.drop(index + 1)
            .minByOrNull { abs(it.ns - t - desired) }
            ?.takeIf { it.ns - t in 1L..1_500_000_000L && abs(it.ns - t - desired) <= 50_000_000L }
        val source = if (search == null) EvidenceSource.TRACK else EvidenceSource.SEARCH
        val gap = later?.let { it.ns - t } ?: desired
        val follow = mutableListOf<Observation>()
        if (later != null && search == null) {
            var previous = later.ns
            for (sample in track.samples) {
                if (sample.ns - previous < 200_000_000L) continue
                if (sample.ns - previous > 400_000_000L) break
                follow += sample.copy(phone = null, gyro = null)
                previous = sample.ns
                if (follow.size == 8) break
            }
        }
        return GapExperiment(GapInput(prefix, track.widthPx, track.heightPx, gap, source),
            later?.copy(phone = null, gyro = null), follow)
    }
}
