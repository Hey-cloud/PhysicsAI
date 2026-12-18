package org.physicsai.core

import kotlinx.serialization.Serializable
import java.util.Random
import kotlin.math.*

@Serializable
data class DieSample(val time: Double, val counts: List<Int>, val xMm: Double?, val yMm: Double?, val zMm: Double?) {
    init {
        require(time.isFinite() && time>=0 && counts.size == 6 && counts.all { it in 0..256 })
        require(listOfNotNull(xMm,yMm,zMm).let { it.isEmpty() || it.size==3 && it.all(Double::isFinite) })
    }
}

/** Final settled counts are kept separate from the interim nearest-normal histogram. */
@Serializable
data class DiceForecast(
    val config: DiceConfig, val settled: List<Int>, val unstable: Int, val samples: List<DieSample>,
    val meanImpacts: Double, val meanPeakEnergyMj: Double,
    val containmentFailures: Int? = null, val generatedMs: Long? = null,
    val observation: DiceObservation? = null
) {
    init {
        require(settled.size == 6 && settled.all { it in 0..config.count })
        require(unstable in 0..config.count && settled.sum() + unstable <= config.count)
        require(containmentFailures == null || containmentFailures in 0..unstable)
        require(generatedMs == null || generatedMs > 0)
        require(observation == null || (config.path.source=="track" &&
            observation.calibration.metresPerPixel == config.path.scale &&
            abs((observation.lastNs-observation.firstNs)*1e-9-config.path.duration)<1e-8))
        require(samples.size in 2..172 && samples.first().time==0.0)
        require(samples.first().counts.sum()==config.count && samples.last().counts.sum()==config.count-unstable)
        require(samples.zipWithNext().all { (a,b) -> a.time<b.time && a.counts.sum()>=b.counts.sum() })
        require(meanImpacts.isFinite() && meanImpacts>=0 && meanPeakEnergyMj.isFinite() && meanPeakEnergyMj>=0)
    }
    val resolved get() = settled.sum()
    val unresolved get() = config.count-resolved
    val unsettled get() = unresolved-unstable
    val numericalFailures get() = containmentFailures?.let { unstable-it }
    /** Approximate, conditional on settling. Never expose a probability interval on abstention. */
    fun samplingInterval(face: Int) = if (withheld) null else Accuracy(settled[face-1],resolved).wilson()
    /** Extremes of the raw fraction across all starts if none or all missing cases end on this face. */
    fun missingRange(face: Int): ClosedFloatingPointRange<Double> {
        val n = config.count.toDouble()
        return settled[face-1]/n..(settled[face-1]+unresolved)/n
    }
    val withheld get() = resolved * 5 < config.count * 4
    /** Symmetric half-count regularization for small ensembles. No claim of calibration. */
    val probabilities get() = if (withheld) null else settled.map { (it+.5)/(resolved + 3.0) }
    val entropy get() = probabilities?.sumOf { -it * log2(it) }
    val leader get() = if (!withheld && settled.count { it == settled.max() } == 1)
        settled.indexOf(settled.max())+1 else null
}

object DiceSimulation {
    const val LEGACY = "cube-slide/1"
    const val MODEL = "cube-motion/2"
    const val EXTENDED = "cube-motion/3"

    fun run(c: DiceConfig, progress: (Float)->Unit = {}, check: () -> Unit = {}): DiceForecast {
        require(c.model in setOf(MODEL,LEGACY,EXTENDED))
        val rng = Random(c.seed.toLong())
        // Preserve the same starting-state draws across paired material sensitivity runs.
        val material = Random(c.seed.toLong() xor 0x724D98B3L)
        val cubes = List(c.count) {
            fun variation() = 2*rng.nextDouble()-1
            val draw = if (c.frictionSpread==0.0) c else c.copy(frictionSpread=0.0,
                friction=(c.friction+(2*material.nextDouble()-1)*c.frictionSpread).coerceIn(.0,1.0))
            Cube(draw, variation()*c.offsetMm*.001, variation()*c.offsetMm*.001,
                variation()*c.yawError*PI/180)
        }
        val active = BooleanArray(c.count) { true }
        val peaks = DoubleArray(c.count) { cubes[it].energy }
        val history = mutableListOf<DieSample>()
        val path = c.path.points
        var segment = 1
        val movingSteps = ceil(c.path.duration * c.hz).toInt()
        val final = movingSteps + 2 * c.hz
        val dt = 1.0/c.hz
        var lastX = 0.0; var lastY = 0.0
        var lastYaw = 0.0; var lastLift = 0.0
        for (step in 0..final) {
            if (step % 12 == 0) check()
            val t = min(step * dt, c.path.duration)
            while (segment < path.lastIndex && t > path[segment].time) segment++
            val a = path[segment-1]
            val b = path[segment]
            val f = (t-a.time)/(b.time-a.time)
            val x = a.x+(b.x-a.x)*f
            val y = a.y+(b.y-a.y)*f
            val yaw = a.yaw+(b.yaw-a.yaw)*f
            val lift = a.lift+(b.lift-a.lift)*f
            val co = cos(yaw); val si = sin(yaw)
            val rate = (yaw-lastYaw)/dt; val vz = (lift-lastLift)/dt
            val vx = (x-lastX)/dt; val vy = (y-lastY)/dt
            if (step > 0) for (i in cubes.indices) if (active[i]) {
                val cube = cubes[i]
                active[i] = cube.advance(dt, x, y, vx, vy, co, si, rate, lift, vz)
                if (active[i]) peaks[i] = max(peaks[i], cube.energy)
            }
            lastX = x; lastY = y
            lastYaw = yaw; lastLift = lift
            if (step % (c.hz/10) == 0 || step == final) {
                progress(step.toFloat()/final)
                val counts = IntArray(6)
                for (i in cubes.indices) if (active[i]) counts[cubes[i].upperFace-1]++
                val one = cubes[0]
                // A failed first trajectory must never be drawn as an observed position.
                if (active[0]) history += DieSample(step*dt, counts.toList(),
                    (co*(one.x-x)+si*(one.y-y))*1000, (co*(one.y-y)-si*(one.x-x))*1000, (one.z-lift)*1000)
                else history += DieSample(step*dt, counts.toList(), null, null, null)
            }
        }
        val settled = IntArray(6)
        for (i in cubes.indices) if (active[i] && cubes[i].settled) settled[cubes[i].upperFace-1]++
        return DiceForecast(c, settled.toList(), active.count { !it }, history,
            cubes.map { it.impacts }.average(), peaks.average()*1000,
            containmentFailures = if (c.model==LEGACY) null else cubes.count { it.containmentFailed })
    }
}
