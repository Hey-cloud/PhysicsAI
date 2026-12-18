package org.physicsai.lab

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.Assert.*
import org.physicsai.core.*

class TwinTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun text(s:String) = ui.onNodeWithText(s)
    private fun tap(s:String) = text(s).performScrollTo().performClick()
    private fun waitFor(s:String) = ui.waitUntil(15000) { ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }

    @Test fun editDuplicateDropAndLoadTemplate() = runBlocking<Unit> {
        val dao = ApplicationProvider.getApplicationContext<LabApp>().experiments
        val title = "Synthetic twin ${System.nanoTime()}"
        try {
            text("Lab").performClick()
            text("Twins").assertIsDisplayed().performClick()
            tap("Open tray")
            text("Inside capacity").assertExists()
            tap("Manual mass")
            tap("Duplicate object")
            text("2 · Open tray").assertIsSelected()
            tap("Sphere")
            tap("Group objects")
            tap("Link to 1")
            tap("1 · Open tray")
            text("Shift X (mm)").performScrollTo().performTextReplacement("400")
            text("Apply group move").assertIsNotEnabled()
            text("Shift X (mm)").performTextReplacement("20")
            tap("90°")
            tap("Apply group move")
            tap("Close group tools")
            tap("2 · Sphere")
            ui.onNodeWithContentDescription("Base above floor in mm")
                .performSemanticsAction(SemanticsActions.SetProgress) { it(400f) }
            tap("Top view")
            tap("Play drop")
            waitFor("Replay drop")
            tap("Reset drop")
            ui.activityRule.scenario.recreate()
            waitFor("Digital twins")
            text("2 · Sphere").assertIsSelected()
            tap("Save scene")
            text("Experiment title").performTextReplacement(title)
            text("Save").performClick()
            waitFor("Choose saved scene")
            ui.waitUntil(12000) { ui.onAllNodesWithText("Experiment title").fetchSemanticsNodes().isEmpty() }
            val id=dao.history().first().single { it.title==title }.id
            val scene=requireNotNull(Record.read(dao.payload(id)!!).scene)
            assertEquals(2,scene.bodies.size)
            assertEquals(400,scene.bodies.last().lift)
            assertEquals(0,scene.bodies.last().parent)
            assertEquals(20,scene.bodies.last().x)
            assertEquals(180,scene.bodies.last().y)
            assertNotNull(scene.bodies.first().grams)
            tap("Remove selected object")
            text("Remove").performClick()
            text("2 · Sphere").assertDoesNotExist()
            tap("Choose saved scene")
            ui.onNodeWithText(title,substring=true).performClick()
            waitFor("Load scene")
            text("Load scene").performClick()
            waitFor("2 · Sphere")
            text("Journal").performClick()
            waitFor(title)
            text(title).performClick()
            waitFor("Angled view")
            ui.onAllNodesWithText("Width × depth × height").assertCountEquals(2)
            tap("Research assistant")
            waitFor("Experiment summary")
            ui.onNodeWithText("Manual mass entries · 2",substring=true).assertExists()
            tap("What is uncertain?")
            waitFor("Uncertainty")
            ui.onNodeWithText("Intersections",substring=true).assertExists()
            text("Close assistant").performClick()
        } finally {
            dao.history().first().filter { it.title==title }.forEach { dao.delete(it.id) }
        }
    }

    @Test fun preciseValuesRequireValidUnitsAndCommitTogether() {
        text("Lab").performClick()
        text("Twins").performClick()
        text("ORTHOGRAPHIC   /   OBJECT 1 OF 1").assertExists()
        tap("Cube")
        tap("Enter exact values")
        text("Width (mm)").performTextReplacement("19")
        text("Apply values").assertIsNotEnabled()
        text("Width (mm)").performTextReplacement("51")
        text("Mass (g)").performScrollTo().performTextReplacement("20001")
        text("Apply values").assertIsNotEnabled()
        text("Mass (g)").performTextReplacement("17")
        text("Apply values").assertIsEnabled().performClick()
        text("0.01700 kg").assertExists()
        text("132.7 cm³").assertExists()
        tap("Enter exact values")
        text("Mass (g)").performScrollTo().performTextReplacement("82")
        text("Cancel").performClick()
        text("0.01700 kg").assertExists()
    }
}
