package org.physicsai.core

import kotlin.test.*

class SensorSyncTest {
    private val sample = PhoneSample(1_000_000_000, 0f, 0f, 9.81f, 3)

    @Test fun boundedNearestAvailableSample() {
        val sync = SensorSync()
        sync.add(sample)
        val next = sample.copy(ns = sample.ns + 20_000_000L)
        sync.add(next)
        assertEquals(sample, sync.nearest(sample.ns + 10_000_000, true))
        assertEquals(next, sync.nearest(sample.ns + 12_000_000, true))
        assertEquals(next, sync.nearest(next.ns + SensorSync.MAX_SKEW_NS, true))
        assertNull(sync.nearest(next.ns + SensorSync.MAX_SKEW_NS + 1, true))
        assertEquals(9.81, next.magnitude, .00001)
    }

    @Test fun neverAssociateUnknownClocksInvalidOrStaleData() {
        val sync = SensorSync()
        sync.add(sample.copy(accuracy = 0))
        sync.add(sample.copy(x = Float.NaN))
        sync.add(sample.copy(y = Float.POSITIVE_INFINITY))
        assertNull(sync.nearest(sample.ns, true))
        sync.add(sample)
        assertNull(sync.nearest(sample.ns, false))
        assertNull(sync.nearest(-1, true))
        sync.add(sample.copy(ns = sample.ns - 5L))
        assertEquals(sample, sync.nearest(sample.ns - 5L, true))
        sync.clear()
        assertNull(sync.nearest(sample.ns, true))
    }
}
