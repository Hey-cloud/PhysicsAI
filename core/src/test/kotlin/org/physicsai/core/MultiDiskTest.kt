package org.physicsai.core

import kotlin.math.hypot
import kotlin.test.*

class MultiDiskTest {
    @Test fun relayConservesMomentumAndTransfersSpeedBetweenFiveDisks() {
        for (hz in listOf(60, 120, 240)) {
            val c = Arena.relay().copy(hz = hz, seconds = 1)
            val t = DiskLab.simulate(c)
            assertEquals(listOf("A+B","B+C","C+D","D+E"), t.impacts.map { it.disk })
            assertEquals(4.0, t.frames.last()[4].vx, 1e-8)
            for (f in t.frames) {
                assertEquals(8.0, f.energy(c), 1e-8)
                assertEquals(4.0, f.px(c), 1e-8)
                assertEquals(0.0, f.py(c), 1e-8)
            }
        }
    }

    @Test fun offCenterEffectsFollowForceAndTorqueAndEndAtHalfSecond() {
        val c = Arena(Disk(3.0, 3.0, 0.0, mass = 2.0, forceX = 4.0, forceY = -2.0, torque = .1),
            Disk(8.0, 3.0, 0.0), seconds = 1)
        for (hz in listOf(60,120,240)) {
            val t = DiskLab.simulate(c.copy(hz = hz))
            assertTrue(t.impacts.isEmpty())
            val after = t.frames[hz / 2].a
            assertEquals(3.25, after.x, 1e-9)
            assertEquals(1.0, after.vx, 1e-9)
            assertEquals(-.5, after.vy, 1e-9)
            assertEquals(.2, after.spin, 1e-9)
            val end = t.frames.last().a
            assertEquals(3.75, end.x, 1e-9)
            assertEquals(2.625, end.y, 1e-9)
            assertEquals(.15, end.angle, 1e-9)
            assertEquals(.2, end.spin, 1e-9)
        }
    }

    @Test fun restingColumnAndTopplingStayBounded() {
        val tower = Arena.stack()
        val resting = tower.copy(extra = tower.extra.take(1), seconds = 2)
        val final = DiskLab.simulate(resting).frames.last()
        for (i in 0..2) {
            assertEquals(.5 + i, final[i].y, 1e-5)
            assertEquals(0.0, final[i].speed, 1e-4)
        }
        val t = DiskLab.simulate(tower)
        assertTrue(t.impacts.any { it.disk == "A+D" })
        assertTrue(t.frames.last()[2].y < 1.5)
        val disks = tower.disks
        for (f in t.frames) {
            assertTrue(f.energy(tower) <= t.frames.first().energy(tower) * 1.01)
            for (i in disks.indices) {
                val d = disks[i]
                assertTrue(f[i].x in d.radius-1e-8..Arena.WIDTH-d.radius+1e-8)
                assertTrue(f[i].y in d.radius-1e-8..Arena.HEIGHT-d.radius+1e-8)
                for (j in 0 until i) assertTrue(hypot(f[i].x-f[j].x, f[i].y-f[j].y) >= d.radius+disks[j].radius-.001)
            }
        }
    }

    @Test fun sixBodyEditsReplayAndCsv() {
        val full = assertNotNull(Arena.relay().addDisk())
        assertNull(full.addDisk())
        assertNull(full.edit(1) { it.copy(x = full.a.x) })
        assertNull(full.edit(0) { it.copy(y = 0.0) })
        val scene = assertNotNull(full.edit(5) { it.copy(forceX = 1.0, torque = -.1) })
        val t = DiskLab.simulate(scene)
        val saved = Record("Six disks", "", 0L, collision = SavedTrial(t))
        assertEquals(t, DiskLab.simulate(Record.read(saved.encode()).collision!!.config))
        val csv = buildString { t.writeCsv(this) }.trimEnd().lines()
        assertTrue(csv.all { it.split(',').size == 41 })
        assertTrue("f_spin_rad_s" in csv[0])
        assertFails { scene.copy(passes = 0) }
        assertFails { scene.copy(minSteps = 1) }
        assertFails { scene.copy(model = Arena.LEGACY) }
        assertFails { scene.a.copy(torque = Double.NaN) }
    }

    @Test fun legacyCollisionPayloadRetainsItsTwoDiskReplay() {
        val json = """{"schema":2,"title":"Earlier","createdMs":1,"notes":"","collision":{"config":{"model":"disk-impulse/1"},"impacts":6,"firstDiskContactSec":1.1125,"initialEnergyJ":5.625,"endEnergyJ":5.625}}"""
        val saved = Record.read(json).collision!!
        val old = DiskLab.simulate(saved.config)
        assertEquals(6, old.impacts.size)
        assertEquals(saved.firstDiskContactSec!!, old.impacts.first().seconds, 1e-10)
        assertEquals(saved.endEnergyJ, old.frames.last().energy(saved.config), 1e-10)
        assertEquals(DiskLab.simulate(Arena()).frames, old.frames)
        assertNull(saved.config.addDisk())
    }
}
