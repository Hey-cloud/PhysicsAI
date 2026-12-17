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
}
