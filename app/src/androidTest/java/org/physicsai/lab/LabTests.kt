package org.physicsai.lab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*
import org.physicsai.lab.data.Entry
import org.physicsai.lab.data.LabDatabase

class LabTests {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun text(s: String) = ui.onNodeWithText(s)
    private fun awaitText(s: String) = ui.waitUntil(12000) {
        ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()
    }

    @Test fun fieldNoteSurvivesRecreationAndCanBeDeleted() {
        val trial = "Synthetic test ${System.nanoTime()}"
        text("Journal").performClick()
        text("New experiment").performClick()
        text("Save").assertIsNotEnabled()
        text("Experiment title").performTextInput(trial)
        text("Hypothesis or notes").performTextInput("Synthetic note")
        text("Save").performClick()
        awaitText(trial)
        ui.activityRule.scenario.recreate()
        awaitText(trial)
        text(trial).performClick()
        awaitText("Synthetic note")
        text("Delete entry").performScrollTo().performClick()
        text("Delete").performClick()
        awaitText("New experiment")
        ui.waitUntil(8000) { ui.onAllNodesWithText(trial).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun sandboxControlsRespondOffline() {
        text("Open sandbox").performScrollTo().performClick()
        text("Projectile lab").assertExists()
        val range = ui.onNodeWithText("Range  ", substring = true)
        val original = range.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text]
        ui.onNodeWithContentDescription("Speed in m/s").performScrollTo()
            .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(18f) }
        assertNotEquals(original, range.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text])
        text("Reset parameters").performScrollTo().performClick()
        assertEquals(original, range.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text])
        text("Save simulation").performScrollTo().performClick()
        text("Cancel").performClick()
    }

    @Test fun capabilitiesAndTheme() {
        text("Setup").performClick()
        text("Device capabilities").assertExists()
        text("Dark").performClick()
        ui.waitUntil(8000) {
            ui.onAllNodes(hasText("Dark") and isSelected()).fetchSemanticsNodes().isNotEmpty()
        }
        text("System").performClick()
    }

    @Test fun simulationSaveAndReplay() {
        val trial = "Synthetic launch ${System.nanoTime()}"
        text("Lab").performClick()
        text("Save simulation").performScrollTo().performClick()
        text("Projectile trial").performTextReplacement(trial)
        text("Save").performClick()
        ui.waitUntil(8000) { ui.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty() }
        text("Journal").performClick()
        awaitText(trial)
        text(trial).performClick()
        awaitText("Simulation replay")
        // Drive frame time deterministically, independent of emulator rendering speed.
        text("Play").performScrollTo()
        ui.mainClock.autoAdvance = false
        try {
            text("Play").performClick()
            ui.mainClock.advanceTimeBy(160)
            text("Pause").assertExists()
            ui.mainClock.advanceTimeBy(2500)
            text("Replay").assertExists()
        } finally {
            ui.mainClock.autoAdvance = true
        }
        text("Delete entry").performScrollTo().performClick()
        awaitText("Delete")
        text("Delete").performClick()
        awaitText("New experiment")
    }

    @Test fun observationRoundTripInRoom() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), LabDatabase::class.java).build()
        try {
            val dao = db.experiments()
            val track = Track(List(10) { Observation(it * 40_000_000L, Point(10.0, 11.0), .95) },
                600, 400, "Synthetic", null, "Tracking lost", null)
            val r = Record("Synthetic tracking test", "", 1000L, track = track)
            val id = dao.save(Entry.from(r))
            assertEquals(id, dao.history().first().single().id)
            assertEquals(r, Record.read(requireNotNull(dao.payload(id))))
            dao.delete(id)
            assertTrue(dao.history().first().isEmpty())
        } finally { db.close() }
    }

    @Test fun diskImpactComparisonSaveAndReplay() {
        text("Lab").performClick()
        text("Collisions").performClick()
        awaitText("Next impact")
        text("Next impact").performScrollTo().performClick()
        ui.onNodeWithText("A + B at", substring = true).assertExists()
        text("Reset").performScrollTo().performClick()
        text("Step").performScrollTo().performClick()
        text("0.008 / 6 s").assertExists()
        text("Pin reference").performScrollTo().performClick()
        text("Pinned comparison").assertExists()
        text("Drop").performScrollTo().performClick()
        awaitText("9.81 m/s²")
        text("Generate from seed").performScrollTo().performClick()
        ui.onNodeWithText("Active seed 42", substring = true).assertExists()
        ui.activityRule.scenario.recreate()
        awaitText("Next impact")
        ui.onNodeWithText("Active seed 42", substring = true).assertExists()
        val title = "Synthetic disk ${System.nanoTime()}"
        text("Save trial").performScrollTo().performClick()
        text("Collision trial").performTextReplacement(title)
        text("Save").performClick()
        ui.waitUntil(8000) { ui.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty() }
        text("Journal").performClick()
        awaitText(title)
        text(title).performClick()
        awaitText("Collision replay")
        awaitText("Step")
        text("Step").performScrollTo().performClick()
        text("0.008 / 6 s").assertExists()
        text("Delete entry").performScrollTo().performClick()
        awaitText("Delete")
        text("Delete").performClick()
        awaitText("New experiment")
    }

    @Test fun saveOnStopCreatesReviewableTrack() {
        val points = List(20) { Observation(40_000_000L * it, Point(it * 2.0, 50.0), .99) }
        val track = Track(points, 300, 200, "Synthetic", null, "Interrupted", null)
        ui.runOnUiThread {
            androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java].finishTrack(track, true)
        }
        text("Journal").performClick()
        val name = "Motion trial · 20 samples"
        awaitText(name)
        ui.onAllNodesWithText(name).onFirst().performClick()
        awaitText("Recorded path")
        text("Export positions CSV").assertExists()
        text("Delete entry").performScrollTo().performClick()
        awaitText("Delete")
        text("Delete").performClick()
        awaitText("New experiment")
    }

    @Test fun interruptedTrackSurvivesRecreationUntilConfirmedDiscard() {
        val s = List(21) { Observation(50_000_000L * it, Point(it * 4.0, 10.0), .95) }
        val track = Track(s, 200, 200, "Synthetic", null, "Interrupted", null)
        ui.runOnUiThread {
            androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java].finishTrack(track, false)
        }
        text("Live").performClick()
        awaitText("Save track")
        ui.activityRule.scenario.recreate()
        awaitText("Save track")
        ui.onAllNodesWithText("80.000 px/s").onFirst().assertExists()
        text("Previous").performScrollTo().performClick()
        text("Mark sample").performScrollTo().performClick()
        text("Next").performScrollTo().performClick()
        text("0.050 s").assertExists()
        awaitText("Forecast check")
        text("Discard and restart").performScrollTo().performClick()
        text("Keep track").performClick()
        text("Discard and restart").performClick()
        text("Discard").performClick()
        text("Save track").assertDoesNotExist()
    }
}
