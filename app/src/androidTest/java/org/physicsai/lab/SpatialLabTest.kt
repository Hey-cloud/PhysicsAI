package org.physicsai.lab

import android.Manifest
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.rule.GrantPermissionRule
import java.io.File
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*
import org.physicsai.lab.data.Entry
import org.physicsai.lab.device.CaptureLog

class SpatialLabTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val camera: GrantPermissionRule=GrantPermissionRule.grant(Manifest.permission.CAMERA)
    private val app get()=ApplicationProvider.getApplicationContext<LabApp>()
    private val dao get()=app.experiments
    private val title="Synthetic closed cup ${System.nanoTime()}"
    private fun tap(label: String)=ui.onNodeWithText(label).performScrollTo().performClick()
    private fun await(text: String) {
        ui.waitUntil(35000) { ui.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty() }
    }

    private fun record(n: Int=41): Record {
        val hit=PoseHit(Pose3(Vec3(.0,.0,400.0),Attitude.IDENTITY),listOf(
            Point(360.0,260.0),Point(440.0,260.0),Point(440.0,340.0),Point(360.0,340.0)),.1,.5,80.0)
        val frames=List(n) { PoseFrame(1_000_000_000L+it*30_000_000L,hit) }
        val run=CupCapture(Fiducial.LID,false,1234,frames,"Stopped by user",durationLimitSec=60)
        return Record(title,"",System.currentTimeMillis(),schema=11,cameraStudy=CameraStudy(syntheticProfile,run))
    }

    private fun wizard() {
        repeat(3) { tap("Next step") }
        tap("Closed container, fixed camera, level start and known initial faces")
    }

    @Test fun launchFromHomeAndConfirmEquipment() {
        tap("3D dice experiment")
        await("Measure inside")
        wizard()
        tap("Scan initial top")
        await("Count visible pips")
        tap("Count visible pips")
        ui.onNodeWithText("Return to manual entry").assertIsDisplayed().performClick()
        tap("Continue to camera")
        await("Show the complete checkerboard.")
    }

    @Test fun journalSimulatesLocksAndRevealsOnce() {
        val original=record()
        val id=runBlocking { dao.save(Entry.from(original)) }
        try {
            ui.onNodeWithText("Journal").performClick()
            await(title)
            ui.onNodeWithText(title).performClick()
            await("Predict with 3D motion")
            tap("Predict with 3D motion")
            wizard()
            tap("Use this setup")
            tap("Simulate measured motion")
            await("Simulation preview")
            ui.onNodeWithText("Lock 3D prediction").assertIsNotEnabled()
            ui.onNodeWithText("Reveal now.",substring=true).assertDoesNotExist()
            ui.onNodeWithText("Scan revealed top").assertDoesNotExist()
            tap("Compare integration rates")
            await("Numerical sensitivity")
            tap("I have not seen the outcome")
            tap("Lock 3D prediction")
            await("Reveal now.")
            ui.onNodeWithText("Scan revealed top").assertExists()
            tap("1")
            tap("Confirm outcome · 1")
            await("Brier score")
            runBlocking {
                val saved=Record.read(requireNotNull(dao.payload(id)))
                assertEquals("3D dice",saved.category)
                val locked=requireNotNull(saved.cameraStudy?.trial)
                assertEquals(1,locked.result)
                assertTrue(runCatching { dao.revealSpatial(id,2,System.currentTimeMillis()) }.isFailure)
                assertTrue(runCatching { dao.lockSpatial(id,original.cameraStudy!!,locked.forecast,System.currentTimeMillis()) }.isFailure)
                val duplicate=dao.save(Entry.from(original))
                try {
                    assertTrue(runCatching { dao.lockSpatial(duplicate,original.cameraStudy!!,locked.forecast,System.currentTimeMillis()) }.isFailure)
                } finally { dao.delete(duplicate) }
                assertEquals(saved,Record.read(requireNotNull(dao.payload(id))))
            }
        } finally { runBlocking { dao.delete(id) } }
    }

    @Test fun equipmentRoundTripAndRemoval() {
        val profile=SpatialSetup(CupRig(round=false,offsetXmm=-14.25,yawDeg=30.0),DiePose(5,4,1),draws=64)
        runBlocking {
            try {
                app.appearance.storeRig(title,profile)
                assertEquals(profile,app.appearance.rigs.first()[title])
            } finally { app.appearance.storeRig(title,null) }
            assertFalse(title in app.appearance.rigs.first())
        }
    }

    @Test fun longRecordingAndInterruptedFileRoundTrip() {
        val original=record(2001)
        val run=original.cameraStudy!!.capture!!
        val file=File(app.cacheDir,"synthetic-interruption.log")
        val log=CaptureLog(file)
        try {
            log.begin(syntheticProfile,Fiducial.LID,false,run.startMs,null,null,60)
            run.frames.forEach { log.append(it) }
            log.close()
            file.appendText("{")
            val recovered=requireNotNull(log.restore())
            assertEquals(run.frames,recovered.capture!!.frames)
            assertTrue(runCatching { SpatialPath.measured(recovered,CupRig()) }.isFailure)
            assertEquals(60.0,SpatialPath.measured(original.cameraStudy!!,CupRig()).duration,1e-8)
            val id=runBlocking { dao.save(Entry.from(original)) }
            try { assertEquals(original,Record.read(runBlocking { requireNotNull(dao.payload(id)) })) }
            finally { runBlocking { dao.delete(id) } }
        } finally { log.close(); log.clear(run.startMs) }
    }
}
