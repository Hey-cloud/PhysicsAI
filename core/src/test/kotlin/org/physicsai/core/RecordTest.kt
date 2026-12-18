package org.physicsai.core

import kotlin.test.*

class RecordTest {
    @Test fun sensitiveFramesAreStorageOnly() {
        val pixels = ByteArray(128 * 128) { (it % 175).toByte() }
        val s = List(600) { i ->
            val ns = 25_000_000L * i
            val sensor = PhoneSample(ns, .13f, 1f, -4f, 3)
            Observation(ns, Point(42.0, 40.0), .97, sensor, sensor)
        }
        val frames = List(30) { GrayFrame.from(it * 20, 128, 128, pixels) }
        val track = Track(s, 400, 300, "Synthetic", null, "Stopped", null, phoneSync = true,
            gyroSync = true, frames = frames)
        val entry = Record("Synthetic images", "", 100L, track)
        val stored = entry.encodeForStorage()
        assertTrue(stored.length < 1_000_000)
        assertTrue("luma64" in stored)
        assertEquals(entry, Record.read(stored))
        val public = entry.encode()
        assertFalse("luma64" in public)
        assertEquals(track.copy(frames = emptyList()), Record.read(public).track)
        assertEquals(track.copy(frames = emptyList()).observationCsv(), track.observationCsv())
        assertFails { track.copy(frames = frames + frames.first()) }
        assertFails { GrayFrame.from(0, 129, 128, pixels) }
    }
    @Test fun csvKeepsTimePrecisionAndEmptyCells() {
        val start = 9_123_456_789_876_543L
        val samples = listOf(
            Observation(start, Point(4.5, 10.0), 1.0),
            Observation(start + 40_000_001, Point(5.5, 9.0), .93,
                PhoneSample(start + 39_000_001, 1f, -2f, 9.81f, 3))
        )
        val track = Track(samples, 200, 100, "Synthetic", null, "Stopped", null, phoneSync = true)
        val lines = track.observationCsv().trimEnd().lines()
        assertEquals(3, lines.size)
        assertTrue(lines.all { it.split(',').size == 11 })
        assertEquals("1,0,4.5,10.0,1.0,,,,,,", lines[1])
        assertEquals("2,40000001,5.5,9.0,0.93,,-1000000,1.0,-2.0,9.81,3", lines[2])
        assertFails { track.copy(phoneSync = false) }
    }

    @Test fun roundTripRecords() {
        val samples = List(8) { Observation(5_000_000_000L + it * 50_000_000L, Point(it.toDouble(), 45.0), .97) }
        val forecast = SavedForecast(assertIs<Estimate.Forecast>(Motion.fit(samples)))
        val track = Track(samples, 400, 300, "Rear", Calibration(Point(0.0, 0.0), Point(100.0, 0.0), .10),
            "Stopped", forecast)
        val entry = Record("Synthetic trial", "Test with \"quotes\"\nand π", 1000L)
        for (value in listOf(entry, entry.copy(track = track), entry.copy(shot = Shot(Launch(5.0, 45.0, 0.0, 9.81))))) {
            assertEquals(value, Record.read(value.encode()))
        }
    }
    @Test fun rejectsUnknownSchemaOrBlankTitle() {
        assertFails { Record("   ", "", 10L) }
        assertFails { Record.read("""{"title":"Trial","createdMs":5,"notes":"","schema":10}""") }
    }
}
