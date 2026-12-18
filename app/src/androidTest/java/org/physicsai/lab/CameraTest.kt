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
