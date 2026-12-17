package org.physicsai.core

import kotlin.math.*

/** Retrospective calculations only. Do not extrapolate through unknown motion. */
object TrackAnalysis {
    const val MODEL = "planar-interval/2"

    private fun interval(track: Track, a: Int, b: Int, count: Int): List<Observation> {
        val lo = min(a,b)
        val hi = max(a,b)
        require(lo in track.samples.indices && hi in track.samples.indices && hi-lo+1 >= count) {
            "Select an interval with at least $count samples."
        }
        val s = track.samples.subList(lo,hi+1)
        require(s.zipWithNext().all { (p,q) -> q.ns-p.ns in 1..100_000_000L }) {
            "The interval contains a gap over 100 ms."
        }
        return s
    }

    data class Flight(val vx: Double,val vy: Double,val rmsPx: Double,val span: Double) {
        val speed get() = hypot(vx,vy)
        val degrees get() = Math.toDegrees(atan2(vy,vx))
        val rise get() = max(0.0,vy).pow(2)/19.62
        val returnTime get() = if (vy > 0) 2*vy/9.81 else null
    }

    /** Side view in the vertical plane. Regress x and gravity-corrected y against actual timestamps. */
    fun flight(track: Track,a: Int,b: Int): Flight {
        val scale = requireNotNull(track.calibration) { "A side-on distance calibration is required." }.metresPerPixel
        val s = interval(track,a,b,8)
        val t = s.map { (it.ns-s.first().ns)*1e-9 }
        val g = 9.81
        val sagPx = g*t.last().pow(2)/(8*scale)
        require(t.last() >= .2 && sagPx >= 8) { "Select a longer flight with visible curvature." }
        val x = s.map { it.position.x }
        val y = s.indices.map { -s[it].position.y + .5*g*t[it]*t[it]/scale }
        val mt = t.average()
        val mx = x.average()
        val my = y.average()
        val denom = t.sumOf { (it-mt).pow(2) }
        val vx = s.indices.sumOf { (x[it]-mx)*(t[it]-mt) } / denom
        val vy = s.indices.sumOf { (y[it]-my)*(t[it]-mt) } / denom
        val rms = sqrt(s.indices.sumOf {
            (x[it]-mx-vx*(t[it]-mt)).pow(2) + (y[it]-my-vy*(t[it]-mt)).pow(2)
        }/s.size)
        require(rms.isFinite() && rms <= min(4.0,.16*sagPx)) {
            "The selected path does not fit free flight. Exclude contact or check the camera scale."
        }
        return Flight(vx*scale,vy*scale,rms,t.last())
    }

    data class Cycles(val period: Double,val periods: Int,val spread: Double,val decay: Double?) {
        val frequency get() = 1/period
    }

    /** Prominence-gated alternating extrema. Differentiate oscillation from a few noisy reversals. */
    fun cycles(track: Track,a: Int,b: Int,horizontal: Boolean): Cycles {
        val s = interval(track,a,b,25)
        val y = s.map { if (horizontal) it.position.x else it.position.y }
        val smooth = y.windowed(3) { it.average() }
        val range = smooth.max() - smooth.min()
        require(range >= 16) { "Too little motion on the selected axis." }
        val prominence = max(4.0,range*.10)
        data class Peak(val time: Double,val value: Double)
        val peaks = mutableListOf<Peak>()
        var direction = 0
        var extremum = 0
        for (i in 1..smooth.lastIndex) {
            if (direction == 0) {
                val change = smooth[i]-smooth[0]
                if (abs(change) < prominence) continue
                direction = if (change > 0) 1 else -1
                extremum = i
            } else if ((smooth[i]-smooth[extremum])*direction > 0) extremum = i
            else if ((smooth[extremum]-smooth[i])*direction >= prominence) {
                peaks += Peak((s[extremum+1].ns-s[0].ns)*1e-9,smooth[extremum])
                direction = -direction
                extremum = i
            }
        }
        require(peaks.size >= 5) { "Record at least three complete swings on this axis." }
        val periods = peaks.windowed(3) { it.last().time-it.first().time }
        val mean = periods.average()
        val spread = periods.maxOf { abs(it-mean) }
        val slowest = s.zipWithNext().maxOf { (p,q) -> (q.ns-p.ns)*1e-9 }
        require(spread <= .15*mean && mean >= 8*slowest) {
            "Cycle timing is irregular or too fast for the sampled frames."
        }
        val amplitudes = peaks.zipWithNext { p,q -> (p.time+q.time)/2 to ln(abs(q.value-p.value)) }
        val mt = amplitudes.map { it.first }.average()
        val my = amplitudes.map { it.second }.average()
        val rate = -amplitudes.sumOf { (it.first-mt)*(it.second-my) } /
            amplitudes.sumOf { (it.first-mt).pow(2) }
        val residual = amplitudes.maxOf { abs(it.second-my+rate*(it.first-mt)) }
        val decay = rate.takeIf { residual < .1 && it*(amplitudes.last().first-amplitudes.first().first) >= .12 }
        return Cycles(mean,(peaks.size-1)/2,spread,decay)
    }

    data class Turn(val net: Double,val travel: Double,val span: Double) {
        val speed get() = net/span
    }

    data class Level(val change: Double,val seconds: Double,val areaCm2: Double) {
        val litres get() = change * areaCm2 * .1
        val netRate get() = litres / seconds
    }

    data class Peak(val hz: Double,val amplitudePx: Double)
    data class Spectrum(val resolution: Double,val peaks: List<Peak>)

    /** Hann-windowed amplitude scan. Reject large departures from uniform sampling. */
    fun spectrum(track: Track,a: Int,b: Int,horizontal: Boolean): Spectrum {
        val s = interval(track,a,b,32)
        val n = s.size
        val t = s.map { (it.ns-s.first().ns)*1e-9 }
        val dt = t.last()/(n-1)
        require(t.zipWithNext().all { (p,q) -> abs(q-p-dt) <= .10*dt }) {
            "Uneven frame timing. Select a steadier interval for the spectrum."
        }
        val resolution = 1/(dt*n)
        val y = s.map { if (horizontal) it.position.x else it.position.y }
        val mean = y.average()
        val mt = t.average()
        val slope = t.indices.sumOf { (t[it]-mt)*(y[it]-mean) }/t.sumOf { (it-mt).pow(2) }
        val w = t.map { .5-.5*cos(2*PI*it/t.last()) }
        val window = w.sum()
        val signal = t.indices.map { (y[it]-mean-slope*(t[it]-mt))*w[it] }
        val amplitudes = DoubleArray(n/4+2) { k ->
            var re = .0
            var im = .0
            val omega = 2*PI*k*resolution
            for (i in t.indices) {
                re += signal[i]*cos(omega*t[i])
                im += signal[i]*sin(omega*t[i])
            }
            2*hypot(re,im)/window
        }
        val candidates = (2..n/4).filter { k ->
            amplitudes[k] >= 4 && amplitudes[k] > amplitudes[k-1] && amplitudes[k] >= amplitudes[k+1]
        }.sortedByDescending { amplitudes[it] }.take(3)
        require(candidates.isNotEmpty()) { "No clear peak with at least two cycles and 4 px amplitude." }
        return Spectrum(resolution,candidates.map { Peak(it*resolution,amplitudes[it]) })
    }

    /** Track a float in a straight vertical guide, not the apparent edge of a tilted surface. */
    fun level(track: Track,a: Int,b: Int,areaCm2: Double): Level {
        val s = interval(track,a,b,8)
        val scale = requireNotNull(track.calibration) { "Calibrate the plane of the float first." }
        require(areaCm2 in 10.0..5000.0)
        val seconds = (s.last().ns-s.first().ns)*1e-9
        val dy = s.first().position.y-s.last().position.y
        require(seconds >= .25 && abs(dy) >= 10) { "Use at least 0.25 s and a level change of 10 pixels." }
        val spanX = s.maxOf { it.position.x } - s.minOf { it.position.x }
        require(spanX <= max(4.0,abs(dy)*.1)) { "The marker drifted sideways. Use a fixed, level camera." }
        return Level(dy*scale.metresPerPixel,seconds,areaCm2)
    }

    enum class ContactMode { ROLLING, SLIPPING, UNCERTAIN }
    data class Wheel(val distance: Double,val rimTravel: Double,val radius: Double,
                     val mismatch: Double,val mode: ContactMode)

    /** A right-moving wheel turns clockwise. Check four subintervals to avoid cancellation. */
    fun wheel(track: Track,a: Int,b: Int): Wheel {
        val s = interval(track,a,b,13)
        val scale = requireNotNull(track.calibration) { "Calibrate at the wheel face first." }.metresPerPixel
        require(track.marks.isNotEmpty()) { "Track both axle and rim." }
        val marks = track.marks.subList(min(a,b),max(a,b)+1)
        val theta = relativeTurns(s,marks,track.camera)
        val r = s.indices.map { s[it].position.distance(marks[it].position) }.average()
        val travel = s.last().position.x-s.first().position.x
        require(abs(travel) >= max(60.0,r*1.5)) { "Track at least 1.5 radii and 60 pixels of travel." }
        require(s.maxOf { it.position.y }-s.minOf { it.position.y } <= max(4.0,abs(travel)*.04)) {
            "Choose a level, side-on path."
        }
        var residual = .0
        for (i in 0..3) {
            val j = s.lastIndex*i/4
            val k = s.lastIndex*(i+1)/4
            val dx = s[k].position.x-s[j].position.x
            require(dx*sign(travel) >= -2) { "Use travel in one direction." }
            residual += abs(dx + r*(theta[k]-theta[j]))
        }
        val relative = residual/abs(travel)
        val mode = when {
            relative <= .10 -> ContactMode.ROLLING
            relative >= .25 -> ContactMode.SLIPPING
            else -> ContactMode.UNCERTAIN
        }
        return Wheel(travel*scale,-r*theta.last()*scale,r*scale,relative,mode)
    }

    fun turn(track: Track,a: Int,b: Int): Turn {
        val s = interval(track,a,b,3)
        require(track.marks.isNotEmpty()) { "Use a paired lid recording." }
        val marks = track.marks.subList(min(a,b),max(a,b)+1)
        val angles = relativeTurns(s,marks,track.camera)
        return Turn(angles.last(),angles.asList().zipWithNext().sumOf { (p,q) -> abs(q-p) },
            (s.last().ns-s.first().ns)*1e-9)
    }
}
