package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class DiskLabTest {
    private fun close(expected: Double, actual: Double, eps: Double = 1e-8) =
        assertEquals(expected, actual, eps)

    private fun headOn(e: Double, massA: Double = 1.0, massB: Double = 1.0) = Arena(
        Disk(3.0, 3.0, 2.0, mass = massA), Disk(6.0, 3.0, -1.0, mass = massB),
        restitution = e, seconds = 1)

    @Test fun equalMassElasticDisksExchangeVelocity() {
        val trial = DiskLab.simulate(headOn(1.0))
        val impact = trial.impacts.single()
        assertEquals(Contact.DISKS, impact.contact)
        close(2.0 / 3, impact.seconds, 1.0 / 480 + 1e-8)
        close(3.0, impact.normalImpulse)
        close(-1.0, trial.frames.last().a.vx)
        close(2.0, trial.frames.last().b.vx)
        close(2.5, trial.frames.last().energy(trial.config))
    }

    @Test fun inelasticUnequalMassAndRestitution() {
        for (e in listOf(0.0, .25, .75, 1.0)) {
            val t = DiskLab.simulate(headOn(e, 2.0, 1.0))
            val end = t.frames.last()
            close(3.0, end.px(t.config))
            close(3 * e, end.b.vx - end.a.vx)
            close(3 * (1 - e * e), t.frames.first().energy(t.config) - end.energy(t.config))
        }
    }

    @Test fun slowerElasticDisksAlsoConserveEnergy() {
        val c = Arena(Disk(3.0, 2.0, .05), Disk(4.05, 2.0, -.05), seconds = 1)
        val end = DiskLab.simulate(c).frames.last()
        close(-.05, end.a.vx)
        close(.05, end.b.vx)
    }

    @Test fun glancingCollisionConservesTwoComponentMomentum() {
        val c = headOn(1.0).copy(b = Disk(6.0, 3.6, -1.0))
        val t = DiskLab.simulate(c)
        assertTrue(t.frames.last().b.vy > 0)
        for (frame in t.frames) {
            close(1.0, frame.px(c))
            close(0.0, frame.py(c))
            close(2.5, frame.energy(c))
        }
    }

    @Test fun exactFreeFallBeforeContactAndAccurateFirstImpact() {
        val c = Arena(Disk(2.0, 4.5, 0.0), Disk(8.0, 5.5, 0.0),
            gravity = 10.0, restitution = .5, seconds = 1)
        val t = DiskLab.simulate(c)
        val f = t.frames[60].a
        close(3.25, f.y)
        close(-5.0, f.vy)
        val floor = t.impacts.first()
        assertEquals(Contact.FLOOR, floor.contact)
        close(sqrt(.8), floor.seconds, 1.0 / 480)
        close(1.5 * sqrt(80.0), floor.normalImpulse, .032)
    }

    @Test fun firstImpactTimingConvergesForFiftyDropHeights() {
        // Disk B rests on the opposite side. The first impact is always A's first floor contact.
        var priorMean = Double.POSITIVE_INFINITY
        for (hz in listOf(60, 120, 240)) {
            val errors = (1..50).map { step ->
                val height = step / 10.0
                val c = Arena(Disk(2.0, height + .5, 0.0), Disk(8.0, .5, 0.0),
                    gravity = 10.0, restitution = .5, seconds = 2, hz = hz)
                val hit = DiskLab.simulate(c).impacts.first()
                assertEquals("A", hit.disk)
                assertEquals(Contact.FLOOR, hit.contact)
                val exact = sqrt(2 * height / c.gravity)
                val delay = hit.seconds - exact
                val maxStep = 1.0 / (4 * hz)
                assertTrue(delay in -1e-10..(maxStep + 1e-10))
                val exactImpulse = c.a.mass * (1 + c.restitution) * c.gravity * exact
                close(exactImpulse, hit.normalImpulse, 15.0 * maxStep + 1e-8)
                abs(delay)
            }
            println("Drop timing at $hz Hz, mean error ${errors.average() * 1e3} ms, max ${errors.max() * 1e3} ms")
            assertTrue(errors.average() < priorMean)
            priorMean = errors.average()
        }
    }

    @Test fun smoothCornerReversesBothComponentsAtOneInstant() {
        for (hz in listOf(60, 120, 240)) {
            val c = Arena(Disk(1.5, 1.5, -2.0, -2.0), Disk(7.0, 3.0, 0.0),
                hz = hz, seconds = 1)
            val t = DiskLab.simulate(c)
            assertEquals(2, t.impacts.size)
            assertEquals(setOf(Contact.LEFT, Contact.FLOOR), t.impacts.map { it.contact }.toSet())
            close(t.impacts.first().seconds, t.impacts.last().seconds)
            t.impacts.forEach { close(4.0, it.normalImpulse) }
            val end = t.frames.last()
            close(2.0, end.a.vx)
            close(2.0, end.a.vy)
            close(4.0, end.energy(c))
        }
    }

    @Test fun spinningDiskTransfersTangentialMomentumWithinFrictionLimit() {
        // Approaching axially, initial slip is 3 m/s. Sticking needs 3 / (2 + 4) = 0.5 N s.
        for (mu in listOf(0.0, .05, .5)) {
            val c = Arena(Disk(3.0, 3.0, 1.0, spin = 6.0), Disk(5.0, 3.0, -1.0),
                friction = mu, seconds = 1)
            val t = DiskLab.simulate(c)
            close(2.0, t.impacts.single().normalImpulse)
            val impulse = minOf(.5, mu * 2.0)
            val end = t.frames.last()
            close(-impulse, end.a.vy)
            close(impulse, end.b.vy)
            close(6 - 4 * impulse, end.a.spin)
            close(-4 * impulse, end.b.spin)
            close(0.0, end.py(c))
            assertTrue(end.energy(c) <= t.frames.first().energy(c) + 1e-10)
        }
    }

    @Test fun rollingContactAndFriction() {
        val c = Arena(Disk(1.0, .5, 3.0), Disk(9.0, .5, 0.0), gravity = 10.0,
            friction = .5, restitution = 0.0, seconds = 1)
        val t = DiskLab.simulate(c)
        val a = t.frames.last().a
        close(2.0, a.vx)
        close(-4.0, a.spin)
        close(0.0, a.vx + c.a.radius * a.spin)
        close(.5, a.y)
        assertTrue(t.impacts.isEmpty())
        val smooth = DiskLab.simulate(c.copy(friction = 0.0)).frames.last()
        close(3.0, smooth.a.vx)
        close(0.0, smooth.a.spin)
    }

    @Test fun restingBodyRemainsBoundedOverLongRun() {
        val c = Arena.bounce().copy(a = Disk(2.0, 4.0, 0.0), b = Disk(7.0, 1.0, 0.0), seconds = 12)
        val a = DiskLab.simulate(c).frames.last().a
        close(c.a.radius, a.y)
        close(0.0, a.vy)
    }

    @Test fun repeatabilityRoundTripAndCancellation() {
        val c = Arena.seeded(18)
        val t = DiskLab.simulate(c)
        assertEquals(t, DiskLab.simulate(Arena.seeded(18)))
        assertNotEquals(c, Arena.seeded(19))
        val r = Record("Synthetic trial", "", 3L, collision = SavedTrial(t))
        assertEquals(r, Record.read(r.encode()))
        assertEquals(t, DiskLab.simulate(Record.read(r.encode()).collision!!.config))
        assertFailsWith<IllegalStateException> { DiskLab.simulate(c) { error("cancelled") } }
    }

    @Test fun boundedStressAndStepSizes() {
        for (hz in listOf(60,120,240)) for (seed in 0..14) {
            val c = Arena.seeded(seed).copy(hz = hz)
            val t = DiskLab.simulate(c)
            assertEquals(c.seconds * hz + 1, t.frames.size)
            val initial = t.frames.first().energy(c)
            for (f in t.frames) {
                assertTrue(f.energy(c) in 0.0..initial * 1.015)
                for ((state, disk) in listOf(f.a to c.a, f.b to c.b)) {
                    assertTrue(state.x in disk.radius-1e-8..Arena.WIDTH-disk.radius+1e-8)
                    assertTrue(state.y in disk.radius-1e-8..Arena.HEIGHT-disk.radius+1e-8)
                }
                assertTrue(hypot(f.a.x - f.b.x, f.a.y - f.b.y) >= c.a.radius + c.b.radius - .002)
            }
        }
    }

    @Test fun invalidGeometryAndInputsRejected() {
        assertFails { Arena(a = Disk(8.0, 3.0, 0.0)) }
        assertFails { Arena(hz = 1) }
        assertFails { Arena(restitution = 2.0) }
        assertFails { Disk(2.0, 3.0, Double.NaN) }
        assertFails { Disk(.1, 2.0, 1.0) }
        assertFails { Disk(1.0, 2.0, 1.0, mass = 0.0) }
        assertFails { DiskLab.simulate(Arena(model = "unknown")) }
    }

    @Test fun exportIncludesFullStateAtExactStepBoundaries() {
        val c = headOn(1.0)
        val t = DiskLab.simulate(Arena.restore(c.snapshot()))
        val lines = buildString { t.writeCsv(this) }.trimEnd().lines()
        assertEquals(122, lines.size)
        assertTrue(lines.all { it.split(',').size == 17 })
        assertEquals("1.0", lines.last().split(',')[1])
        assertEquals(1, lines.drop(1).sumOf { it.split(',')[15].toInt() })
        close(-1.0, lines.last().split(',')[4].toDouble())
    }
}
