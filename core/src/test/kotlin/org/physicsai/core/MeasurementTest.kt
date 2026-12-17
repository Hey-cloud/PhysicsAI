package org.physicsai.core

import kotlin.test.*

class MeasurementTest {
    private val origin = 9_121_900_000_000_001L
    private fun track(points: List<Observation>, scale: Calibration? = null) =
        Track(points, 500, 300, "Synthetic", scale, "Stopped", null)
    private fun observations(count: Int = 18, function: (Double) -> Point) =
        List(count) { Observation(origin + it * 50_000_000L, function(it * .05), .97) }

    @Test fun planarRulerAndBounds() {
        val ref = Calibration(Point(0.0, 0.0), Point(100.0, 0.0), .5, 2.0, .01)
        val result = Ruler(ref, Point(40.0, 40.0), Point(40.0, 10.0), "Synthetic", 100, 80)
        assertEquals(.15, result.length, 1e-10)
        assertEquals(90.0, result.bearing)
        assertEquals(.49 * 26 / 104, result.bounds!!.start, 1e-10)
        assertEquals(.51 * 34 / 96, result.bounds!!.endInclusive, 1e-10)
        assertFails { ref.copy(lengthToleranceM = .5) }
        assertFails { ref.copy(tapRadiusPx = 50.0) }
        assertFails { result.copy(end = result.start) }
        assertFails { result.copy(end = Point(-1.0, 0.0)) }
        val r = Record("Reference", "", 42L, ruler = result)
        assertEquals(r, Record.read(r.encode()))
    }

    @Test fun segmentSeparatesPathAndDisplacement() {
        val data = observations(11) { Point(100 * kotlin.math.abs(it - .25), 10.0) }
        val ref = Calibration(Point(0.0, 0.0), Point(100.0, 0.0), 1.0)
        val m = assertNotNull(Measurement.interval(track(data, ref), 10, 0))
        assertEquals("m", m.units)
        assertEquals(.5, m.path, 1e-9)
        assertEquals(0.0, m.displacement, 1e-9)
        assertEquals(1.0, m.averageSpeed, 1e-9)
        assertEquals("px", Measurement.interval(track(data), 0, 5)?.units)
        assertNull(Measurement.interval(track(data), 1, 1))
        assertNull(Measurement.interval(track(data.take(2) + data.last()), 0, 2))
    }

    @Test fun reconstructsParabolaAtIrregularTimes() {
        val points = List(15) {
            val ns = it * 35_000_000L + (it % 3) * 2_000_000L
            val t = ns / 1e9
            Observation(origin + ns, Point(2 + 9*t, 10 + t + 50*t*t), .9)
        }
        val fit = assertNotNull(Measurement.local(points, 7))
        assertEquals(9.0, fit.vx, 1e-8)
        assertEquals(25.7, fit.vy, 1e-8)
        assertEquals(100.0, fit.ay, 1e-8)
        assertEquals(0.0, fit.ax, 1e-8)
        assertEquals(0.0, fit.rmsPx, 1e-8)
        assertNull(Measurement.local(points, 0))
        assertNull(Measurement.local(points.reversed(), 7))
        assertNull(Measurement.local(points.mapIndexed { i,p -> if (i==7) p.copy(correlation=.3) else p }, 7))
    }

    @Test fun rejectsAbruptMotion() {
        val s = observations { Point(if (it > .3) 100.0 else 0.0, 10.0) }
        assertNull(Measurement.local(s, 6))
        assertNull(Measurement.local(s.take(6), 3))
    }

    @Test fun walkForwardDoesNotLeakOutcomes() {
        val points = observations(10) { Point(it * 40, 100.0) }
        val exact = Measurement.check(points)
        assertEquals(1, exact.comparisons)
        assertEquals(0.0, exact.meanErrorPx!!, 1e-9)
        val changed = points.dropLast(1) + points.last().copy(position = Point(18.0, 120.0))
        assertEquals(20.0, Measurement.check(changed).meanErrorPx!!, 1e-9)
        assertNull(Measurement.check(points.take(7)).meanErrorPx)
    }

    @Test fun legacyPayloadAndOptionalGyro() {
        val v1 = Record.read("""{"schema":1,"title":"Old","notes":"","createdMs":1,"track":{"samples":[{"ns":5,"position":{"x":10,"y":10},"correlation":1}],"widthPx":100,"heightPx":100,"camera":"Rear","calibration":null,"termination":"Stop","forecast":null}}""")
        val old = requireNotNull(v1.track)
        assertFalse(old.gyroSync)
        val gyro = PhoneSample(6, .1f, -.2f, .3f, 2)
        val modified = old.copy(samples = listOf(old.samples.first().copy(gyro = gyro)), gyroSync = true)
        assertTrue(modified.observationCsv().contains(",1,0.1,-0.2,0.3,2"))
        assertFails { modified.copy(gyroSync = false) }
    }
}
