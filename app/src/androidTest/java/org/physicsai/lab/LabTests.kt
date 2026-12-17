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
}
