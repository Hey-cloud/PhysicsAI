package org.physicsai.core

import kotlin.math.*

/** Fourth-order Runge-Kutta. Integrate at 480 Hz and retain a 60 Hz trace. */
internal fun MechanicsSetup.oscillate(): MechanicsResult {
    val rod = kind == Mechanism.PENDULUM
    val m = get("mass")
    val length = if (rod) get("length") else 1.0
    val w2 = if (rod) get("gravity")/length else get("stiffness")/m
    val drag = if (rod) get("drag") else get("damping")/m
    var x = if (rod) Math.toRadians(get("angle")) else get("extension")
    var v = 0.0
    fun acc(q: Double, speed: Double) = -w2*(if (rod) sin(q) else q) - drag*speed
    fun energy() = m*length*length*(v*v/2 + w2*(if (rod) 1-cos(x) else x*x/2))
    val h = 1.0/480
    val frames = mutableListOf<MechanicsFrame>()
    val crossings = mutableListOf<Double>()
    val initial = energy()
    for (i in 0..7680) {
        if (i % 8 == 0) frames += MechanicsFrame(i*h,x,v,energy())
        if (i == 7680) break
        val a = acc(x,v)
        val v2 = v+h*a/2
        val b = acc(x+h*v/2,v2)
        val v3 = v+h*b/2
        val c = acc(x+h*v2/2,v3)
        val v4 = v+h*c
        val d = acc(x+h*v3,v4)
        val before = x
        x += h*(v+2*v2+2*v3+v4)/6
        v += h*(a+2*b+2*c+d)/6
        if (before > 0 && x <= 0 && energy() > initial * 1e-8)
            crossings += (i + before/(before-x))*h
    }
    val rows = mutableListOf(Reading(if (rod) "Small-angle period" else "Undamped period",2*PI/sqrt(w2),"s"))
    val finding = if (crossings.size >= 2) {
        val period = crossings[1]-crossings[0]
        rows += Reading("First full cycle",period,"s")
        rows += Reading("Cycle frequency",1/period,"Hz")
        "Timed between two downward zero crossings"
    } else if (!rod && drag*drag >= 4*w2) "No oscillation at this damping"
    else "No complete cycle resolved within 16 s"
    rows += Reading("Initial energy",initial,"J")
    rows += Reading("Energy after 16 s",energy(),"J")
    return MechanicsResult(this,finding,rows,frames)
}

/** Instantaneous, vertical, point-mass impacts. Ignore rebounds under 0.1 mm. */
internal fun MechanicsSetup.bounce(): MechanicsResult {
    val h = get("drop")
    val g = get("gravity")
    val mass = get("mass")
    val e = sqrt(get("rebound")/h)
    val first = sqrt(2*h/g)
    val impact = g*first
    val window = min(15.0,first*(1+10*e)+.4)
    var launchTime = first
    var up = impact*e
    val frames = timeSeries(window) { t ->
        var y: Double
        var v: Double
        if (t < first) {
            v = -g*t
            y = h - g*t*t/2
        } else {
            while (up*up >= .0002*g && t >= launchTime + 2*up/g) {
                launchTime += 2*up/g
                up *= e
            }
            val dt = t-launchTime
            if (up*up < .0002*g) {
                y = 0.0
                v = 0.0
            } else {
                y = max(.0, up*dt-g*dt*dt/2)
                v = up-g*dt
            }
        }
        MechanicsFrame(t,y,v,mass*(g*y+v*v/2))
    }
    return MechanicsResult(this,"Restitution from entered heights",listOf(
        Reading("Restitution",e,""),Reading("First impact",first,"s"),
        Reading("Impact speed",impact,"m/s"),
        Reading("First normal impulse",mass*impact*(1+e),"N·s"),
        Reading("Second rebound",h*e.pow(4),"m"),
        Reading("Energy lost per impact",100*(1-e*e),"%")),frames)
}
