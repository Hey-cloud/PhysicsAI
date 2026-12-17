package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.abs
import kotlin.math.sqrt

@Serializable
data class PhoneSample(val ns: Long, val x: Float, val y: Float, val z: Float, val accuracy: Int) {
    val magnitude get() = sqrt(x.toDouble() * x + y.toDouble() * y + z.toDouble() * z)
    val valid get() = ns >= 0 && x.isFinite() && y.isFinite() && z.isFinite() && accuracy in 1..3
}

/** Bounded nearest-neighbour association. Camera and accelerometer must share the boot clock. */
class SensorSync {
    private val samples = ArrayDeque<PhoneSample>()

    @Synchronized fun add(sample: PhoneSample) {
        if (!sample.valid || sample.ns <= (samples.lastOrNull()?.ns ?: -1L)) return
        if (samples.size >= 64) samples.removeFirst()
        samples.addLast(sample)
    }

    @Synchronized fun nearest(frameNs: Long, sameClock: Boolean): PhoneSample? {
        if (!sameClock || frameNs < 0) return null
        return samples.minByOrNull { abs(it.ns - frameNs) }
            ?.takeIf { abs(it.ns - frameNs) <= MAX_SKEW_NS }
    }

    @Synchronized fun clear() = samples.clear()
    companion object { const val MAX_SKEW_NS = 25_000_000L }
}
