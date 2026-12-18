package org.physicsai.lab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import org.junit.Rule
import org.junit.Test

class ResearchTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun text(s:String) = ui.onNodeWithText(s)
    private fun tap(s:String) = text(s).performScrollTo().performClick()
    private fun waitFor(s:String) = ui.waitUntil(15000) { ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }

    @Test fun askAboutScenarioAndClearWhenClosed() {
        tap("Research assistant")
        waitFor("Experiment summary")
        text("Ask").assertIsNotEnabled()
        text("Ask a short question").performScrollTo().performTextInput("speed 20 m/s")
        tap("Ask")
        waitFor("What-if simulation")
        ui.onNodeWithText("20.000 m/s",substring=true).assertExists()
        tap("Compare predictions")
        waitFor("Comparison")
        ui.onNodeWithText("Original range",substring=true).assertExists()
        tap("Reset scenario")
        waitFor("Experiment summary")
        text("Earlier questions").assertDoesNotExist()
        text("Ask a short question").performScrollTo().performTextInput("what time is it")
        tap("Ask")
        waitFor("I can’t match that question")
        text("Close assistant").performClick()
        tap("Research assistant")
        waitFor("Experiment summary")
        text("I can’t match that question").assertDoesNotExist()
        text("Close assistant").performClick()
    }

    @Test fun tasksOpenTheRightToolsAndKeepTheFullLabAccessible() {
        tap("Predict")
        text("Dice").assertIsSelected()
        text("Home").performClick()
        tap("Analyze")
        waitFor("Load recorded trials")
        tap("Back to journal")
        text("New experiment").assertExists()
        text("Home").performClick()
        tap("Library")
        text("New experiment").assertExists()
        text("Home").performClick()
        tap("Experiment")
        text("Experiment title").assertExists()
        text("Cancel").performClick()
        tap("Open sandbox")
        text("Projectile").assertIsSelected()
        text("Home").performClick()
        tap("Observe with camera")
        waitFor("Motion tracker")
    }
}
