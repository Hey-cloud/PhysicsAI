package org.physicsai.core

import kotlin.math.*

/** Bounding arcs for a directed planar marker, in degrees. Extra full turns remain distinct. */
data class HeadingArc(val turns: Int, val center: Double, val radius: Double)

object RotationBounds {
    fun possible(first: Double, last: Double, separation: Double, gap: Double,
                 readingError: Double, speedLimit: Double, accelerationLimit: Double): List<HeadingArc> {
        require(first in 0.0..360.0 && last in 0.0..360.0 && separation in .05..2.0 && gap in .0..1.5)
        require(readingError in 0.0..30.0 && speedLimit in 0.0..1440.0 && accelerationLimit in 0.0..1440.0)
        val delta = (last - first + 540.0) % 360 - 180.0
        val maxTurns = ceil((speedLimit * separation + 2 * readingError + 180) / 360).toInt()
        val drift = accelerationLimit * (separation + gap) * gap / 2
        return (-maxTurns..maxTurns).mapNotNull { k ->
            val displacement = delta + 360 * k
            val low = max(-speedLimit, (displacement - 2 * readingError) / separation)
            val high = min(speedLimit, (displacement + 2 * readingError) / separation)
            if (low > high) null else {
                val start = last - readingError + max(-speedLimit * gap, low * gap - drift)
                val stop = last + readingError + min(speedLimit * gap, high * gap + drift)
                HeadingArc(k, ((start + stop) / 2 % 360 + 360) % 360, min(180.0, (stop - start) / 2))
            }
        }
    }
}
