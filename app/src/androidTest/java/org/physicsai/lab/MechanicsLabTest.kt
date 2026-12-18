package org.physicsai.lab

import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.lifecycle.ViewModelProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*

class MechanicsLabTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private fun text(s: String) = ui.onNodeWithText(s)
    private fun tap(s: String) = text(s).performScrollTo().performClick()
    private fun waitFor(s: String) = ui.waitUntil(12000) {
        ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()
    }
    private fun adjust(s: String,n: Float) {
        ui.onNodeWithContentDescription(s).performSemanticsAction(SemanticsActions.SetProgress) { it(n) }
    }
    private fun start() {
        text("Lab").performClick()
        text("Mechanics").assertIsDisplayed().performClick()
        waitFor("First full cycle")
    }

    @Test fun inspectEveryMechanismAndRejectInvalidRebound() {
        start()
        tap("End")
        text("Replay").assertExists()
        tap("Start")
        tap("Spring")
        waitFor("Undamped period")
        tap("Bounce")
        waitFor("Restitution")
        adjust("First rebound height in m",3f)
        text("Save mechanics trial").assertIsNotEnabled()
        text("Restitution").assertDoesNotExist()
        tap("Reset bounce")
        waitFor("First normal impulse")
        tap("Slide")
        waitFor("Stopping distance")
        tap("Rotor")
        waitFor("Turns before rest")
        adjust("Braking torque in N·m",0f)
        waitFor("No braking torque · spin stays constant")
        tap("Stack")
        waitFor("Upper tipping")
        adjust("Static friction",0f)
        waitFor("Tilt  0.0°")
        waitFor("First limit · sliding")
        waitFor("No tilt interval to play.")
        text("Replay").assertDoesNotExist()
        tap("Top")
        waitFor("Precession rate")
        tap("Tank")
        waitFor("Time to drain")
        tap("End")
        text("Outflow  0.000 L/s").assertExists()
    }

    @Test fun trackToolsInspectSelectedEvidence() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<LabApp>()
        val dao = app.experiments
        val name = "Synthetic cycle ${System.nanoTime()}"
        val samples = List(201) { i ->
            Observation(25_000_000L*i,Point(200+50*kotlin.math.cos(i*0.05*Math.PI),100.0),.98)
        }
        val marks = samples.mapIndexed { i,p ->
            p.copy(position = Point(p.position.x+60*kotlin.math.cos(i*.02),100-60*kotlin.math.sin(i*.02)))
        }
        val t = Track(samples,400,300,"Synthetic",null,"Stopped by user",null,marks = marks)
        val id = dao.save(org.physicsai.lab.data.Entry.from(Record(name,"",System.currentTimeMillis(),t)))
        try {
            text("Journal").performClick()
            waitFor(name)
            text(name).performClick()
            waitFor("Analyze motion")
            tap("Analyze motion")
            waitFor("A side-on distance calibration is required.")
            tap("Cycles X")
            waitFor("Estimated period")
            text("1.000 Hz").assertExists()
            tap("Spectrum X")
            waitFor("Peak 1")
            tap("Turn")
            waitFor("Mean angular velocity")
            text("0.800 rad/s").assertExists()
            tap("Wheel")
            waitFor("Calibrate at the wheel face first.")
            tap("Liquid level")
            waitFor("Calibrate the plane of the float first.")
            tap("Turn")
            waitFor("Mean angular velocity")
            tap("Mark sample")
            waitFor("Select an interval with at least 3 samples.")
            text("Mean angular velocity").assertDoesNotExist()
        } finally { dao.delete(id) }
    }

    @Test fun rampRetainsInputsAndExportsReplay() = runBlocking<Unit> {
        val app = ApplicationProvider.getApplicationContext<LabApp>()
        val dao = app.experiments
        val name = "Synthetic ramp ${System.nanoTime()}"
        val file = File.createTempFile("ramp",".csv",app.cacheDir)
        try {
            start()
            tap("Ramp")
            waitFor("Minimum static friction")
            tap("Hoop")
            adjust("Static friction",0f)
            waitFor("Sliding at the contact")
            ui.activityRule.scenario.recreate()
            waitFor("Sliding at the contact")
            text("Hoop").assertIsSelected()
            tap("Save mechanics trial")
            text("Experiment title").performTextReplacement(name)
            text("Save").performClick()
            ui.waitUntil(12000) { ui.onAllNodesWithText("Experiment title").fetchSemanticsNodes().isEmpty() }
            assertTrue(dao.history().first().any { it.title == name })
            text("Journal").performClick()
            waitFor("New experiment")
            waitFor(name)
            text(name).performClick()
            waitFor("Ramp replay")
            waitFor("Final slip speed")
            tap("Research assistant")
            waitFor("Experiment summary")
            text("Ask a short question").performScrollTo().performTextInput("length 5 m")
            tap("Ask")
            waitFor("Mechanics what-if")
            ui.onNodeWithText("4.0 m → 5.0 m",substring=true).assertExists()
            tap("Sweep shape")
            waitFor("Parameter sweep")
            ui.onNode(hasText("Arrival") and hasClickAction()).performScrollTo().performClick()
            adjust("Inspect simulation",2f)
            ui.onNodeWithText("Hoop →",substring=true).assertExists()
            tap("Reset scenario")
            text("Close assistant").performClick()
            text("Export mechanics CSV").assertExists()
            text("End").performScrollTo().performClick()
            text("Replay").assertExists()
            val id = dao.history().first().single { it.title == name }.id
            val setup = requireNotNull(Record.read(dao.payload(id)!!).mechanics)
            assertEquals(2.0,setup["shape"],.0)
            assertEquals(4.0,setup["length"],.0)
            val model = ui.runOnIdle { ViewModelProvider(ui.activity)[LabModel::class.java] }
            model.export(id,android.net.Uri.fromFile(file),true).join()
            assertEquals(buildString { setup.simulate().writeCsv(this) },file.readText())
        } finally {
            dao.history().first().filter { it.title == name }.forEach { dao.delete(it.id) }
            file.delete()
        }
    }
}
