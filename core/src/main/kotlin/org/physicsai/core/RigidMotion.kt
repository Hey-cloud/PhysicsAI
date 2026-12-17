package org.physicsai.core

import kotlin.math.*

val rollingBodies = listOf("Sphere", "Cylinder", "Hoop")

internal fun MechanicsSetup.roll(): MechanicsResult {
    val g = get("gravity")
    val r = get("radius")
    val m = get("mass")
    val length = get("length")
    val slope = Math.toRadians(get("slope"))
    val k = listOf(.4,.5,1.0)[get("shape").toInt()] // I / (m r²)
    val required = k*tan(slope)/(1+k)
    val rolling = get("friction") >= required
    val friction = if (rolling) required else .8*get("friction")
    val a = g*(sin(slope)-friction*cos(slope))
    val alpha = if (rolling) a/r else friction*g*cos(slope)/(k*r)
    val duration = sqrt(2*length/a)
    val frames = timeSeries(duration) { t ->
        val x = a*t*t/2
        val v = a*t
        val omega = alpha*t
        val energy = m*(g*max(.0,length-x)*sin(slope)+(v*v+k*r*r*omega*omega)/2)
        MechanicsFrame(t,x,v,energy,alpha*t*t/2,omega)
    }
    return MechanicsResult(this,if (rolling) "Rolling without slip" else "Sliding at the contact",listOf(
        Reading("Minimum static friction",required,""),Reading("Acceleration",a,"m/s²"),
        Reading("Angular acceleration",alpha,"rad/s²"),Reading("Arrival",duration,"s"),
        Reading("Final speed",a*duration,"m/s"),
        Reading("Final slip speed",max(.0,(a-r*alpha)*duration),"m/s")),frames)
}

internal fun MechanicsSetup.slide(): MechanicsResult {
    val g = get("gravity")
    val mass = get("mass")
    val a = get("reference").pow(2)/(2*get("distance"))
    val v = get("speed")
    val duration = v/a
    val frames = timeSeries(duration) { t ->
        val speed = max(.0,v-a*t)
        MechanicsFrame(t,t*(v-a*t/2),speed,mass*speed*speed/2)
    }
    return MechanicsResult(this,"Constant friction from one test slide",listOf(
        Reading("Kinetic friction",a/g,""),Reading("Braking magnitude",a,"m/s²"),
        Reading("Stopping distance",v*duration/2,"m"),Reading("Time to stop",duration,"s")),frames)
}

internal fun MechanicsSetup.spinDown(): MechanicsResult {
    val inertia = .5*get("mass")*get("radius").pow(2)
    val omega = get("spin")
    val alpha = get("torque")/inertia
    val stop = if (alpha > 0) omega/alpha else null
    val duration = min(12.0, stop ?: 12.0)
    val frames = timeSeries(duration) { t ->
        val w = max(0.0,omega-alpha*t)
        MechanicsFrame(t,t*(omega-.5*alpha*t),w,.5*inertia*w*w)
    }
    val rows = mutableListOf(Reading("Moment of inertia",inertia,"kg·m²"),
        Reading("Initial angular momentum",inertia*omega,"kg·m²/s"),
        Reading("Angular acceleration",-alpha,"rad/s²"))
    if (stop != null) {
        rows += Reading("Time to stop",stop,"s")
        rows += Reading("Turns before rest",omega*stop/(4*PI),"rev")
    }
    val finding = when {
        stop == null -> "No braking torque · spin stays constant"
        stop > duration -> "Showing the first 12 seconds"
        else -> "Spin stops within the trace"
    }
    return MechanicsResult(this,finding,rows,frames)
}

data class StackGeometry(val width: Double, val height: Double, val offset: Double, val ratio: Double) {
    val centerX = offset*ratio/(1+ratio)
    val centerY = height*(.5+1.5*ratio)/(1+ratio)
    val baseLimit = atan((width/2-centerX)/centerY)
    // The upper contact ends at the downhill edge of the overlap.
    val topLimit = atan((width/2-max(.0,offset))/(height/2))
    fun margin(angle: Double) = width/2 - centerX - centerY*tan(angle)
}

fun MechanicsSetup.geometry() = StackGeometry(get("width"),get("height"),
    get("offset")*get("width")/100,get("ratio"))

internal fun MechanicsSetup.tilt(): MechanicsResult {
    val stack = geometry()
    val slip = atan(get("friction"))
    val first = minOf(slip,stack.topLimit,stack.baseLimit)
    val target = Math.toRadians(get("tilt"))
    val limit = min(target,first)
    val events = listOf(slip to "sliding",stack.topLimit to "upper tipping",stack.baseLimit to "stack tipping")
        .filter { abs(it.first-first) < 1e-10 }.joinToString(" and ") { it.second }
    val finding = if (target + 1e-10 < first) "Below all modeled thresholds" else "First limit · $events"
    val frames = List(if (limit == .0) 1 else 301) {
        val angle = limit*it/300
        MechanicsFrame(angle,stack.margin(angle))
    }
    return MechanicsResult(this,finding,listOf(
        Reading("Sliding threshold",Math.toDegrees(slip),"°"),
        Reading("Upper tipping",Math.toDegrees(stack.topLimit),"°"),
        Reading("Whole stack tipping",Math.toDegrees(stack.baseLimit),"°"),
        Reading("Combined center height",stack.centerY,"m"),
        Reading("Downhill center offset",stack.centerX,"m")),frames)
}
