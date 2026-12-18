package org.physicsai.lab

import android.Manifest
import android.content.pm.PackageManager
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import androidx.test.rule.GrantPermissionRule
import kotlinx.coroutines.runBlocking
import org.physicsai.core.*
import org.physicsai.lab.data.Entry
import org.junit.*
import org.junit.Assume.assumeTrue

class CameraTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    @get:Rule val camera: GrantPermissionRule = GrantPermissionRule.grant(Manifest.permission.CAMERA)
    private val dao get() = ApplicationProvider.getApplicationContext<LabApp>().experiments
    private val title = "Synthetic overlay ${System.nanoTime()}"
    private var savedId: Long? = null

    @After fun removeFixture() {
        savedId?.let { id -> runBlocking { dao.delete(id) } }
    }

    @Test fun angledSurfaceKeepsTapsOutOfTracking() {
        assumeTrue(ui.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        fun tap(label: String) = ui.onNodeWithText(label).performScrollTo().performClick()
        savedId = runBlocking { dao.save(Entry.from(Record(title,"",1,scene=TwinScene(listOf(TwinBody()))))) }
        ui.onNodeWithText("Live").performClick()
        ui.waitUntil(20000) { ui.onAllNodesWithText("Angled surface view").fetchSemanticsNodes().isNotEmpty() }
        tap("Angled surface view")
        ui.onNodeWithText("Track center").assertDoesNotExist()
        ui.onNodeWithText("Mark four corners").assertIsNotEnabled()
        ui.onNodeWithText("Width across (mm)").performScrollTo().performTextInput("400")
        ui.onNodeWithText("Depth down (mm)").performScrollTo().performTextInput("200")
        tap("Mark four corners")
        fun point(x: Float,y: Float) {
            ui.onNodeWithTag("preview").performScrollTo().performTouchInput {
                click(androidx.compose.ui.geometry.Offset(x*width,y*height))
            }
        }
        point(.1f,.2f)
        tap("Undo last corner")
        point(.1f,.2f)
        point(.9f,.2f)
        point(.9f,.8f)
        point(.1f,.8f)
        point(.01f,.5f)
        ui.onNodeWithText("Choose a point inside the rectangle.").assertExists()
        point(.3f,.5f)
        point(.7f,.5f)
        ui.onNodeWithText("Estimated length").assertExists()
        ui.onNodeWithText("200.0 mm").assertExists()
        tap("Camera overlays")
        tap("Choose saved scene")
        ui.onNodeWithText(title,substring=true).performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("Scene objects").fetchSemanticsNodes().isNotEmpty() }
        tap("Mass center")
        ui.onNodeWithContentDescription("Show Mass center").performScrollTo().assertIsOn().performClick().assertIsOff()
        tap("Reset rectangle")
        ui.onNodeWithText("Scene objects").assertDoesNotExist()
        ui.onNodeWithText("Estimated length").assertDoesNotExist()
        tap("Exit surface view")
        ui.onNodeWithText("Track center").assertExists()
    }

    @Test fun cameraDeliversMappedFramesAndAcceptsReference() {
        assumeTrue(ui.activity.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY))
        val scene = TwinScene(listOf(TwinBody()))
        savedId = runBlocking { dao.save(Entry.from(Record(title,"",1,scene=scene))) }
        ui.onNodeWithText("Live").performClick()
        ui.waitUntil(20000) {
            ui.onAllNodesWithText("Track center").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Reference length (m)").performScrollTo().performTextInput("0.20")
        ui.onNodeWithText("Mark endpoints").performScrollTo().performClick()
        val preview = ui.onNodeWithTag("preview")
        preview.performScrollTo().performTouchInput { click(centerLeft + androidx.compose.ui.geometry.Offset(width * .2f, 0f)) }
        preview.performTouchInput { click(center) }
        ui.onNodeWithText("Remove scale").assertExists()
        ui.onNodeWithText("Camera overlays").performScrollTo().performClick()
        ui.onNodeWithText("Scale grid").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Show Scale grid").performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText("Lilac").performScrollTo().performClick().assertIsSelected()
        ui.onNodeWithText("Future positions").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Show Future positions").performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText("Choose saved scene").performScrollTo().assertIsDisplayed().performClick()
        ui.onNodeWithText(title,substring=true).assertIsDisplayed().performClick()
        ui.waitUntil(10000) { ui.onAllNodesWithText("Scene objects").fetchSemanticsNodes().isNotEmpty() }
        preview.performScrollTo().assertIsDisplayed()
        ui.onNodeWithText("Clear scene overlay").performScrollTo().performClick()
        ui.onNodeWithText("Scene objects").assertDoesNotExist()
        ui.onNodeWithText("Close overlay controls").performScrollTo().performClick()
        val pair = ui.onNodeWithContentDescription("Track two marks")
        pair.performScrollTo().performClick().assertIsOn()
        preview.performScrollTo().performTouchInput { click(center) }
        ui.onNodeWithText("Tap the second mark on the rim.").assertExists()
        ui.onNodeWithText("Reselect center").performScrollTo().performClick()
        pair.performScrollTo().performClick().assertIsOff()
        ui.onNodeWithText("Measure a length").performScrollTo().performClick()
        preview.performScrollTo().performTouchInput { click(center) }
        preview.performTouchInput { click(center + androidx.compose.ui.geometry.Offset(width * .2f, 0f)) }
        ui.onNodeWithText("Planar length").assertExists()
        ui.onNodeWithText("Save measurement").performScrollTo().performClick()
        ui.onNodeWithText("Cancel").performClick()
        ui.onNodeWithText("Back to tracking").performScrollTo().performClick()
        ui.onNodeWithContentDescription("Include local grayscale images").assertIsOff()
        ui.onNodeWithContentDescription("Search after loss").assertIsOff().performScrollTo().performClick().assertIsOn()
        ui.onNodeWithText("Track center").performScrollTo().performClick()
        ui.waitUntil(10000) {
            ui.onAllNodesWithText("Stop tracking").fetchSemanticsNodes().isNotEmpty() ||
                ui.onAllNodesWithText("Invalid camera timestamp", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                ui.onAllNodesWithText("Select a clearer pattern", substring = true).fetchSemanticsNodes().isNotEmpty() ||
                ui.onAllNodesWithText("Save track").fetchSemanticsNodes().isNotEmpty()
        }
        ui.onNodeWithText("Home").performClick()
        ui.onNodeWithText("PhysicsAI").assertExists()
    }
}
