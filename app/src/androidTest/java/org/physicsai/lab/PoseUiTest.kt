package org.physicsai.lab

import android.Manifest
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.physicsai.core.*

class PoseUiTest {
    @get:Rule val ui=createAndroidComposeRule<MainActivity>()
    @get:Rule val camera: GrantPermissionRule=GrantPermissionRule.grant(Manifest.permission.CAMERA)
    private fun tap(label: String)=ui.onNodeWithText(label).performScrollTo().performClick()
    private fun await(text: String) {
        ui.waitUntil(20000) { ui.onAllNodesWithText(text,substring=true).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun rearWizardRequiresRealBoardAndCanExit() {
        ui.onNodeWithText("Live").performClick()
        await("Calibrate and track in 3D")
        tap("Calibrate and track in 3D")
        await("Show the complete checkerboard.")
        ui.onNodeWithText("Capture board view",substring=true).performScrollTo().assertIsEnabled().performClick()
        await("Show all 9")
        ui.onNodeWithText("Calculate calibration").assertDoesNotExist()
        tap("Back to planar tracking")
        await("Track center")
    }

    @Test fun landscapeKeepsPreviewBelowHeadingAndBesideCapture() {
        ui.onNodeWithText("Live").performClick()
        await("Calibrate and track in 3D")
        tap("Calibrate and track in 3D")
        await("Show the complete checkerboard.")
        val original=ui.activity.requestedOrientation
        try {
            ui.runOnUiThread { ui.activity.requestedOrientation=ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE }
            ui.waitUntil(20000) {
                ui.activity.resources.configuration.orientation==Configuration.ORIENTATION_LANDSCAPE
            }
            await("Show the complete checkerboard.")
            val heading=ui.onNodeWithText("3D cup tracking",substring=true).getUnclippedBoundsInRoot()
            val preview=ui.onNodeWithContentDescription("Rear camera and detected marker outlines").getUnclippedBoundsInRoot()
            val capture=ui.onNodeWithText("Capture board view",substring=true).getUnclippedBoundsInRoot()
            Assert.assertTrue(preview.top>=heading.bottom)
            Assert.assertTrue(capture.left>=preview.right || capture.top>=preview.bottom)
            ui.onNodeWithText("Capture board view",substring=true).performScrollTo().assertIsDisplayed()
        } finally {
            ui.runOnUiThread { ui.activity.requestedOrientation=original }
        }
    }

    @Test fun saveReviewAndInspectMissingFrameInJournal() {
        val dao=ApplicationProvider.getApplicationContext<LabApp>().experiments
        val title="Synthetic lid ${System.nanoTime()}"
        val p=Pose3(Vec3(.0,.0,400.0),Attitude.IDENTITY)
        val corners=listOf(Point(360.0,260.0),Point(440.0,260.0),Point(440.0,340.0),Point(360.0,340.0))
        val first=PoseHit(p,corners,.1,.6,80.0)
        val end=first.copy(pose=p.copy(position=Vec3(100.0,.0,400.0)),pixels=corners.map { it.copy(x=it.x+200) })
        val frames=listOf(PoseFrame(0,first),PoseFrame(40_000_000,loss=PoseLoss.MISSING),PoseFrame(80_000_000,end))
        val study=CameraStudy(syntheticProfile,CupCapture(Fiducial.LID,false,1,frames,"Synthetic stopped"))
        try {
            ui.runOnIdle { ViewModelProvider(ui.activity)[LabModel::class.java].finishCup(study) }
            ui.onNodeWithText("Live").performClick()
            await("Review 3D motion")
            tap("Use this frame as start")
            tap("Next")
            ui.onNodeWithText("No pose or motion rates for this frame.").assertExists()
            tap("Next")
            ui.onNodeWithText("Measured distance in mm").performScrollTo().performTextInput("102")
            ui.onNodeWithText("-2.0 mm").assertExists()
            tap("Save 3D track")
            ui.onNodeWithText("Experiment title").performTextReplacement(title)
            ui.onNodeWithText("Save").performClick()
            await("Track center")
            ui.onAllNodesWithText("Journal").filterToOne(hasClickAction()).performClick()
            await(title)
            ui.onNodeWithText(title).performClick()
            await("3D motion timeline")
            ui.onNodeWithText("Export 3D motion CSV").performScrollTo().assertIsDisplayed()
            tap("View intrinsics")
            ui.onNodeWithText("fx, fy").assertExists()
            runBlocking {
                val row=dao.history().first().single { it.title==title }
                Assert.assertEquals(study,Record.read(requireNotNull(dao.payload(row.id))).cameraStudy)
            }
        } finally {
            runBlocking { dao.history().first().filter { it.title==title }.forEach { dao.delete(it.id) } }
        }
    }
}
