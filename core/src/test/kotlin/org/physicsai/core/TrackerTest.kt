package org.physicsai.core

import java.nio.ByteBuffer
import kotlin.random.Random
import kotlin.test.*

class TrackerTest {
    // Synthetic textured targets on a flat field, with camera-style row padding.
    private fun frame(vararg centers: Int, offset: Int = 0): Luma {
        val buffer = ByteBuffer.allocate(104 * 64 + 7)
        buffer.position(7)
        for (x in centers) {
            val random = Random(132)
            for (j in 24..40) for (i in x - 8..x + 8)
                buffer.put(7 + j * 104 + i, (random.nextInt(20, 205) + offset).toByte())
        }
        return Luma(96, 64, 104, buffer)
    }

    @Test fun tracksAcrossPaddedFramesWithBrightnessChange() {
        val tracker = Tracker()
        assertNotNull(tracker.select(frame(28), 28, 32))
        val track = (1..9).map {
            val m = assertNotNull(tracker.next(frame(28 + it * 4, offset = 15)))
            assertEquals(28 + 4 * it, m.x)
            assertEquals(32, m.y)
            Observation(it * 40_000_000L, Point(m.x.toDouble(), m.y.toDouble()), m.score)
        }
        assertEquals(100.0, assertIs<Estimate.Forecast>(Motion.fit(track)).vx, 1e-8)
    }

    @Test fun refusesBlankAndEdges() {
        val t = Tracker()
        assertNull(t.select(frame(), 45, 32))
        assertNull(t.select(frame(28), 1, 1))
        assertNull(t.next(frame(28)))
    }

    @Test fun occlusionInvalidatesUntilReselected() {
        val t = Tracker()
        t.select(frame(42), 42, 32)
        assertNull(t.next(frame()))
        assertNull(t.next(frame(42)))
        assertNotNull(t.select(frame(42), 42, 32))
        assertNull(t.next(frame(75)))
    }

    @Test fun ambiguousMatchAbstains() {
        val t = Tracker()
        t.select(frame(42), 42, 32)
        assertNull(t.next(frame(30, 54)))
    }

    @Test fun invalidPlaneRejected() {
        assertFailsWith<IllegalArgumentException> { Luma(20, 5, 24, ByteBuffer.allocate(96)) }
    }

    @Test fun guidedSearchUsesElapsedTimeButNeverInventsPoints() {
        val guided=GuidedTracker()
        val standard=Tracker()
        for (tracker in listOf<PointTracker>(standard,guided)) {
            assertNotNull(tracker.start(frame(20),20,32,0))
            assertEquals(32,tracker.follow(frame(32),40_000_000L)!!.x)
        }
        assertNull(standard.follow(frame(67),120_000_000L))
        assertEquals(67,guided.follow(frame(67,offset=10),120_000_000L)!!.x)
        assertNull(guided.follow(frame(),160_000_000L))
        assertNull(guided.follow(frame(67),200_000_000L))
        guided.clear()
        assertNull(guided.candidate(frame(67),listOf(Point(67.0,32.0))))
    }

    @Test fun rejectCompetingPeaksStaleTimingAndInconsistentReverseMatch() {
        val g=GuidedTracker()
        g.start(frame(20),20,32,0)
        g.follow(frame(32),40_000_000L)
        assertNull(g.follow(frame(24,55),80_000_000L))
        for (ns in listOf(0L,Motion.GAP_NS+1)) {
            g.start(frame(40),40,32,0)
            assertNull(g.follow(frame(42),ns))
        }
        // The new image alone gives one clear forward match. The previous image
        // contains a second equally good reverse match within the search radius.
        val bytes=ByteBuffer.allocate(96*64)
        val rng=Random(4)
        val tile=ByteArray(16*17).also { rng.nextBytes(it) }
        for (y in 24..40) for (x in 24..56) bytes.put(y*96+x,tile[(y-24)*16+x%16])
        val old=Luma(96,64,96,bytes)
        val only=ByteBuffer.allocate(96*64)
        for (y in 24..40) for (x in 24..40) only.put(y*96+x,bytes.get(y*96+x))
        val single=Luma(96,64,96,only)
        val regular=Tracker()
        regular.select(old,32,32)
        assertNotNull(regular.next(single))
        assertNotNull(g.start(old,32,32,1))
        assertNull(g.follow(single,40_000_001L))
    }

    @Test fun imageQualityRetainsStatisticsOnly() {
        val m=Match(42,32,1.0)
        val ref=PatchQuality.read(frame(42),m)
        assertNull(ref.warning(ref))
        assertTrue(ref.gradientRms>0)
        val dark=PatchQuality.read(frame(),m)
        assertEquals(1.0,dark.extremeFraction)
        assertNotNull(dark.warning(ref))
        val flat=PatchQuality.read(Luma(96,64,96,ByteBuffer.wrap(ByteArray(96*64){100})),m)
        assertEquals(.0,flat.gradientRms)
        assertTrue(flat.warning(ref)!!.contains("blur"))
    }
}
