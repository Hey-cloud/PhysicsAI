package org.physicsai.core

import kotlin.test.*

class RecordTest {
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
        assertFails { Record.read("""{"title":"Trial","createdMs":5,"notes":"","schema":2}""") }
    }
}
