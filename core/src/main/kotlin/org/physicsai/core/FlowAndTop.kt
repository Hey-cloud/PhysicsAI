package org.physicsai.core

import kotlin.math.*

data class FlowReading(val litres: Double, val outflow: Double, val jet: Double, val range: Double)

fun MechanicsSetup.flow(head: Double): FlowReading {
    require(kind == Mechanism.TANK && head >= 0 && head <= get("head")+1e-9)
    val jet = sqrt(2*get("gravity")*head)
    val hole = PI*(get("hole")/2000).pow(2)
    return FlowReading(head*get("area")*.1,1000*get("coefficient")*hole*jet,
        jet,jet*sqrt(2*get("drop")/get("gravity")))
}

/** Continuity A dh/dt = -Cd a sqrt(2gh). Time is measured up to the outlet level. */
internal fun MechanicsSetup.drain(): MechanicsResult {
    val start = get("head")
    val initial = flow(start)
    val duration = 2*initial.litres/initial.outflow
    val frames = timeSeries(duration) { t ->
        val fraction = (1-t/duration).coerceIn(0.0,1.0)
        MechanicsFrame(t,start*fraction*fraction,-2*start*fraction/duration)
    }
    return MechanicsResult(this,"Drain to the outlet level",listOf(
        Reading("Initial volume above outlet",initial.litres,"L"),
        Reading("Initial discharge",initial.outflow,"L/s"),
        Reading("Time to drain",duration,"s"),
        Reading("Time to half volume",duration*(1-sqrt(.5)),"s"),
        Reading("Initial jet range",initial.range,"m")),frames)
}

/** Steady precession, slow branch. The rationalized root avoids subtracting close numbers. */
internal fun MechanicsSetup.precess(): MechanicsResult {
    val r = get("radius")*.01
    val l = get("stem")*.01
    val m = get("mass")
    val tilt = Math.toRadians(get("tilt"))
    val i3 = m*r*r/2
    val transverse = m*l*l + i3/2
    val mgl = m*get("gravity")*l
    val critical = 2*sqrt(mgl*transverse*cos(tilt))
    val momentum = critical*get("multiple")
    val spin = momentum/i3
    val rate = 2*mgl/(momentum+sqrt(max(.0,momentum*momentum-critical*critical)))
    val period = 2*PI/rate
    val energy = (transverse*(rate*sin(tilt)).pow(2)+i3*spin*spin)/2 + mgl*cos(tilt)
    return MechanicsResult(this,"Steady precession · slow branch",listOf(
        Reading("Minimum axial spin",critical/i3,"rad/s"),
        Reading("Axial spin",spin,"rad/s"),
        Reading("Axial angular momentum",momentum,"kg·m²/s"),
        Reading("Precession rate",rate,"rad/s"),
        Reading("Time per turn",period,"s")),
        timeSeries(2*period) { t -> MechanicsFrame(t,rate*t,rate,energy,spin = spin) })
}
