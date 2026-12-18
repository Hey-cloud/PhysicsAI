package org.physicsai.core

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt

data class HorizonResult(val milliseconds: Int, val averageDelayMs: Double, val maePx: Double,
                         val rmsePx: Double, val stationaryPx: Double, val wins: Int)

data class HorizonStudy(val candidates: Int, val matched: Int, val results: List<HorizonResult>) {
    companion object {
        private val delays = listOf(100,250,500)

        /** Rolling origins, one independent fit per prefix. Use the same origins for every delay and
         * both methods. Future timestamps select the nearest reference, never the model coefficients. */
        fun compare(track: Track): HorizonStudy {
            val samples = track.samples
            val sums = delays.map { ErrorTotals() }
            var candidates = 0
            var matched = 0
            var left = 0
            for (i in 4 until samples.lastIndex) {
                val current = samples[i]
                val t = current.ns
                if (samples.last().ns-t < 485_000_000L) break
                while (t-samples[left].ns > Motion.WINDOW_NS) left++
                if (i-left<4 || t-samples[left].ns < 160_000_000L) continue
                candidates++
                val fit = Motion.fit(samples.subList(left,i+1)) as? Estimate.Forecast ?: continue
                val targets = IntArray(delays.size)
                var cursor = i+1
                var valid = true
                for ((index,ms) in delays.withIndex()) {
                    val delay = ms*1_000_000L
                    while (cursor < samples.lastIndex && samples[cursor].ns-t < delay) cursor++
                    fun skew(j: Int) = abs(samples[j].ns-t-delay)
                    val j = if (cursor>i+1 && skew(cursor-1)<skew(cursor)) cursor-1 else cursor
                    if (skew(j)>15_000_000L) { valid=false; break }
                    targets[index]=j
                }
                if (!valid || (i+1..targets.last()).any { samples[it].ns-samples[it-1].ns > Motion.GAP_NS }) continue
                matched++
                for ((k,j) in targets.withIndex()) {
                    val actual = samples[j]
                    val elapsed = (actual.ns-t)*1e-9
                    val delta = elapsed-Motion.HORIZON
                    val predicted = Point(fit.at.x+delta*fit.vx,fit.at.y+delta*fit.vy)
                    val err = predicted.distance(actual.position)
                    val baseline = current.position.distance(actual.position)
                    with(sums[k]) {
                        seconds += elapsed
                        distance += err
                        squared += err*err
                        hold += baseline
                        if (err+1e-8<baseline) wins++
                    }
                }
            }
            val results = if (matched==0) emptyList() else sums.mapIndexed { i,s ->
                HorizonResult(delays[i],s.seconds*1000/matched,s.distance/matched,
                    sqrt(max(0.0,s.squared/matched)),s.hold/matched,s.wins)
            }
            return HorizonStudy(candidates,matched,results)
        }
    }
    private class ErrorTotals {
        var seconds=0.0
        var distance=0.0
        var squared=0.0
        var hold=0.0
        var wins=0
    }
}
