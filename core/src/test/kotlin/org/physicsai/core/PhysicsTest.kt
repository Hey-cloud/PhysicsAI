package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class PhysicsTest {
    private fun track(count: Int = 11, fn: (Double) -> Point) =
        List(count) { Observation(9_000_000_000_000_000L + 50_000_000L * it, fn(it * .05), .9) }

    @Test fun steadyVelocityAtLargeTimeOffset() {
        val result = assertIs<Estimate.Forecast>(Motion.fit(track { Point(5 + 20 * it, 40 - 10 * it) }))
        assertEquals(20.0, result.vx, 1e-9)
        assertEquals(-10.0, result.vy, 1e-9)
        assertEquals(20.0, result.at.x, 1e-9)
        assertEquals(32.5, result.at.y, 1e-9)
        assertEquals(0.0, result.rmsPx, 1e-9)
    }

    @Test fun stationaryAndWindowed() {
        val result = assertIs<Estimate.Forecast>(Motion.fit(track(60) { Point(3.0, 4.0) }))
        assertEquals(0.0, result.speed)
        assertEquals(13, result.count)
    }

    @Test fun noiseHasNonzeroResidual() {
        val fit = assertIs<Estimate.Forecast>(Motion.fit(track { Point(4 * it, cos(60 * it)) }))
        assertTrue(fit.rmsPx in 0.01..1.1)
    }

    @Test fun abstainsWhenMotionChanges() {
        assertIs<Estimate.Withheld>(Motion.fit(track { Point(1800 * it * it, 0.0) }))
    }

    @Test fun rejectsInvalidAndMissingEvidence() {
        val ok = track { Point(it, 1.0) }
        for (bad in listOf(emptyList(), ok.take(4), ok.reversed(), ok + ok.last(),
            ok.take(4) + ok.takeLast(3), ok + ok.last().copy(ns = ok.last().ns + 1, correlation = 0.6),
            track { Point(Double.NaN, 1.0) }, track { Point(Double.MAX_VALUE, 0.0) })) {
            assertIs<Estimate.Withheld>(Motion.fit(bad))
        }
    }

    @Test fun referenceScale() {
        val origin = Point(1.0, 2.0)
        assertEquals(0.01, Calibration(origin, Point(31.0, 42.0), .5).metresPerPixel, 1e-10)
        assertFailsWith<IllegalArgumentException> { Calibration(origin, origin, 1.0) }
        assertFailsWith<IllegalArgumentException> { Calibration(origin, Point(31.0, 42.0), Double.NaN) }
    }

    @Test fun freeFall() {
        val p = Launch(0.0, 0.0, 20.0, 10.0)
        assertEquals(2.0, p.flight)
        assertEquals(Point(0.0, 15.0), p.at(1.0))
        assertEquals(0.0, p.range)
    }

    @Test fun projectileAt45Degrees() {
        val p = Launch(10.0, 45.0, 0.0, 10.0)
        assertEquals(10.0, p.range, 1e-10)
        assertEquals(2.5, p.peak, 1e-10)
        assertEquals(0.0, p.at(p.flight).y)
        assertEquals(p.peak, p.at(p.flight / 2).y, 1e-10)
    }

    @Test fun projectileConservesEnergy() {
        for (angle in 0..90 step 5) {
            val p = Launch(53.0, angle.toDouble(), 1.1, 9.81)
            repeat(100) {
                val t = p.flight * (it / 100.0)
                val e = (p.vx * p.vx + (p.vy - t * p.gravity).pow(2)) / 2 + p.gravity * p.at(t).y
                assertEquals(p.speed * p.speed / 2 + p.gravity * p.height, e, 1e-8)
            }
        }
    }

    @Test fun launchLimits() {
        assertFailsWith<IllegalArgumentException> { Launch(1.0, 20.0, 0.0, 0.0) }
        assertFailsWith<IllegalArgumentException> { Launch(Double.NaN, 20.0, 0.0, 9.81) }
        val p = Launch(0.0, 90.0, 0.0, 9.81)
        assertEquals(Point(0.0, 0.0), p.at(0.0))
        assertFailsWith<IllegalArgumentException> { p.at(0.01) }
    }
}
