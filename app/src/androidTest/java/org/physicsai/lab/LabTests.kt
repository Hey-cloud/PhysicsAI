package org.physicsai.lab

import android.content.ContentValues
import android.provider.MediaStore
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.platform.ViewRootForTest
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getAllSemanticsNodes
import androidx.compose.ui.semantics.getOrNull
import androidx.core.view.descendants
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.filters.SdkSuppress
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*
import org.physicsai.lab.data.Entry
import org.physicsai.lab.data.LabDatabase
import org.physicsai.lab.data.ProtectedFiles

class LabTests {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()

    private fun text(s: String) = ui.onNodeWithText(s)
    private fun awaitText(s: String) {
        if (s !in setOf("Reveal return","Play gap","Updated model weights","Association withheld",
                "Hidden motion replay","New experiment")) {
            ui.waitUntil(12000) { ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty() }
            return
        }
        // A worker loading a journal replay or finishing a particle run can replace the
        // entire panel mid-query. This includes creation and dismissal of the replay.
        // Traverse that changing tree only on the Android view's owning thread.
        val root = ui.activity.window.decorView as android.view.ViewGroup
        ui.waitUntil(12000) {
            ui.runOnUiThread {
                root.descendants.filterIsInstance<ViewRootForTest>().any { view ->
                    view.semanticsOwner.getAllSemanticsNodes(false).any { node ->
                        node.config.getOrNull(SemanticsProperties.Text)?.any { it.text == s } == true
                    }
                }
            }
        }
        ui.waitForIdle()
        text(s).assertExists()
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
        text("Export encrypted copy").performScrollTo().performClick()
        text("Encrypt").assertIsNotEnabled()
        text("Passphrase").performTextInput("Synthetic demo phrase")
        text("Repeat passphrase").performTextInput("Synthetic demo phrase")
        text("Encrypt").assertIsEnabled()
        ui.activityRule.scenario.recreate()
        awaitText("Synthetic note")
        text("Encrypt").assertDoesNotExist()
        text("Export encrypted copy").performScrollTo().performClick()
        text("Encrypt").assertIsNotEnabled()
        text("Cancel").performClick()
        text("Add to favorites").performScrollTo().performClick()
        awaitText("Remove from favorites")
        ui.activityRule.scenario.recreate()
        awaitText("Remove from favorites")
        text("Remove from favorites").assert(SemanticsMatcher.expectValue(SemanticsProperties.StateDescription,"Favorite"))
        text("Back to journal").performScrollTo().performClick()
        awaitText("Favorites only")
        text("Favorites only").performClick().assertIsSelected()
        awaitText(trial)
        text(trial).performClick()
        awaitText("Remove from favorites")
        text("Remove from favorites").performScrollTo().performClick()
        awaitText("Add to favorites")
        text("Delete entry").performScrollTo().performClick()
        text("Delete").performClick()
        awaitText("New experiment")
        ui.waitUntil(8000) { ui.onAllNodesWithText(trial).fetchSemanticsNodes().isEmpty() }
    }

    @Test fun sandboxControlsRespondOffline() {
        text("Open sandbox").performScrollTo().performClick()
        text("Projectile lab").assertExists()
        ui.onNodeWithContentDescription("Speed in m/s").assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.StateDescription))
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

    @Test fun sequentialReturnsAndRotationBounds() {
        text("Lab").performClick()
        text("Hidden").performClick()
        text("Straight").performScrollTo().performClick()
        awaitText("Reveal return")
        text("Reveal return").performScrollTo().performClick()
        awaitText("Reveal next point")
        text("Reveal next point").performScrollTo().performClick()
        awaitText("Return 2 · +0.800 s")
        text("Return to first point").performScrollTo().performClick()
        text("Estimate hidden angle").performScrollTo().performClick()
        text("Extra turns 0").assertExists()
        text("Close angle tool").performScrollTo().performClick()
    }

    @Test fun syntheticOcclusionRevealsAndReplaysOrRejects() {
        text("Lab").performClick()
        text("Hidden").performClick()
        awaitText("Reveal return")
        text("Updated model weights").assertDoesNotExist()
        text("Inspect possible paths").performScrollTo().performClick()
        text("Play gap").performScrollTo().performClick()
        text("End of gap").performScrollTo().performClick()
        text("Reveal return").performScrollTo().performClick()
        awaitText("Updated model weights")
        text("Hide return").performScrollTo().performClick()
        text("Updated model weights").assertDoesNotExist()
        text("Unexpected").performScrollTo().performClick()
        awaitText("Reveal return")
        text("Reveal return").performScrollTo().performClick()
        awaitText("Association withheld")
        text("Straight").performScrollTo().performClick()
        awaitText("Reveal return")
        text("Reveal return").performScrollTo().performClick()
        awaitText("Updated model weights")
        text("Hidden").assertIsSelected()
        ui.waitForIdle()
        ui.activityRule.scenario.recreate()
        awaitText("Updated model weights")
        text("Hidden").assertIsSelected()
        val name = "Synthetic gap ${System.nanoTime()}"
        text("Save analysis").performScrollTo().performClick()
        text("Hidden motion study").performTextReplacement(name)
        text("Save").performClick()
        ui.waitUntil(8000) { ui.onAllNodesWithText("Save").fetchSemanticsNodes().isEmpty() }
        text("Journal").performClick()
        awaitText(name)
        text(name).performClick()
        awaitText("Hidden motion replay")
        awaitText("Updated model weights")
        text("Delete entry").performScrollTo().performClick()
        awaitText("Delete")
        text("Delete").performClick()
        awaitText("New experiment")
    }

    @Test fun sixDiskEditingWithPushAndTorque() {
        text("Lab").performClick()
        text("Collisions").performClick()
        awaitText("Next impact")
        text("Relay").performScrollTo().performClick()
        text("Add disk").performScrollTo().performClick()
        text("Add disk").assertIsNotEnabled()
        text("Place disk F").assertExists()
        fun adjust(name: String, x: Float) {
            ui.onNodeWithContentDescription(name).performScrollTo()
                .performSemanticsAction(androidx.compose.ui.semantics.SemanticsActions.SetProgress) { it(x) }
        }
        adjust("Force x in N", 2f)
        adjust("Torque in N·m", .1f)
        text("0.10 N·m").assertExists()
        ui.activityRule.scenario.recreate()
        awaitText("Place disk F")
        text("2.00 N").assertExists()
        text("Show velocity arrows").performScrollTo().performClick()
        text("Hide velocity arrows").assertExists()
        text("Inspect all disks").performScrollTo().performClick()
        text("F · spin").assertExists()
        text("Remove last").performScrollTo().performClick()
        text("Place disk E").assertExists()
        text("Stack").performScrollTo().performClick()
        awaitText("9.81 m/s²")
        text("Place disk A").assertExists()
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
        val images = listOf(0, 13).map { GrayFrame.from(it, 6, 4, ByteArray(24) { px -> (8*px).toByte() }) }
        val track = Track(points, 300, 200, "Synthetic", null, "Interrupted", null, frames = images)
        ui.runOnUiThread {
            androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java].finishTrack(track, true)
        }
        text("Journal").performClick()
        val name = "Motion trial · 20 samples"
        awaitText(name)
        ui.onAllNodesWithText(name).onFirst().performClick()
        awaitText("Recorded path")
        text("View camera frames (2)").performScrollTo().performClick()
        text("Earlier frame").performScrollTo().performClick()
        text("1 / 20").assertExists()
        text("Later frame").performClick()
        text("14 / 20").assertExists()
        text("Export positions CSV").assertExists()
        text("Delete entry").performScrollTo().performClick()
        awaitText("Delete")
        text("Delete").performClick()
        awaitText("New experiment")
    }

    @Test fun privateJournalExportRedactsImagesAndWritesAllCsvTypes() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LabApp>()
        val model = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java] }
        val file = java.io.File.createTempFile("physicsai-test", ".tmp", app.cacheDir)
        val uri = android.net.Uri.fromFile(file)
        val snapshots = listOf(GrayFrame.from(0, 4, 3, ByteArray(12) { it.toByte() }))
        val track = Track(listOf(Observation(42L, Point(33.0, 55.0), 1.0)),
            100, 100, "Synthetic", null, "Stopped", null, frames = snapshots)
        val entry = Record("Synthetic private image", "", 0, track)
        val db = app.experiments
        val id = db.save(Entry.from(entry))
        try {
            assertEquals(snapshots, model.read(id)?.track?.frames)
            model.export(id, uri).join()
            assertEquals(entry.encode(), file.readText())
            assertFalse(file.readText().contains("luma64"))
            model.export(id, uri, csv = true).join()
            assertEquals(track.observationCsv(), file.readText())
            val trial = DiskLab.simulate(Arena.bounce())
            val simulated = db.save(Entry.from(Record("Synthetic collision", "", 1, collision = SavedTrial(trial))))
            try {
                model.export(simulated, uri, csv = true).join()
                assertEquals(buildString { trial.writeCsv(this) }, file.readText())
            } finally { db.delete(simulated) }
            val input = GapExperiments.synthetic(GapExperiments.Example.TURN, 600).input
            val prior = Occlusion.predict(input) as GapResult.Prediction
            val analysis = db.save(Entry.from(Record("Synthetic analysis", "", 2, gap = prior.study(null, null))))
            try {
                model.export(analysis, uri, csv = true).join()
                assertEquals(buildString { prior.writeGapCsv(this) }, file.readText())
            } finally { db.delete(analysis) }
        } finally {
            db.delete(id)
            file.delete()
        }
    }

    @Test
    @SdkSuppress(minSdkVersion = 29)
    fun exportedTrackRoundTripsViaDownloadsWithoutCameraImages() = runBlocking {
        val app = ApplicationProvider.getApplicationContext<LabApp>()
        val model = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java] }
        val pixels = GrayFrame.from(0, 2, 2, byteArrayOf(1, 2, 3, 4))
        val track = Track(listOf(Observation(1L, Point(5.0, 6.0), 1.0)), 40, 40,
            "Synthetic", null, "Stopped", null, frames = listOf(pixels))
        val record = Record("Synthetic export", "30° · 0.25 m", 0, track)
        val id = app.experiments.save(Entry.from(record))
        val resolver = app.contentResolver
        try {
            for (csv in listOf(false, true)) {
                val ext = if (csv) "csv" else "json"
                val values = ContentValues().apply {
                    put(MediaStore.MediaColumns.DISPLAY_NAME, "physicsai-test-${System.nanoTime()}.$ext")
                    put(MediaStore.MediaColumns.MIME_TYPE, if (csv) "text/csv" else "application/json")
                    // Keep the fixture private to this app and remove it after reading.
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
                val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values))
                try {
                    model.export(id, uri, csv = csv).join()
                    val result = checkNotNull(resolver.openInputStream(uri)).bufferedReader().use { it.readText() }
                    if (csv) assertEquals(track.observationCsv(), result)
                    else assertEquals(record.copy(track = track.copy(frames = emptyList())), Record.read(result))
                    assertFalse(result.contains("luma64"))
                } finally {
                    assertEquals(1, resolver.delete(uri, null, null))
                }
            }
        } finally {
            app.experiments.delete(id)
        }
    }

    @Test @SdkSuppress(minSdkVersion = 29)
    fun protectedDocumentIsPortableAndRedacted() = runBlocking {
        val resolver = ApplicationProvider.getApplicationContext<LabApp>().contentResolver
        val files = ProtectedFiles(resolver)
        val uri = checkNotNull(resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME,"test-${System.nanoTime()}.paix")
            put(MediaStore.MediaColumns.MIME_TYPE,"application/octet-stream")
            put(MediaStore.MediaColumns.IS_PENDING,1)
        }))
        fun phrase() = "Synthetic é sample".toCharArray()
        try {
            // Independent Node crypto vector, with a non-ASCII synthetic passphrase.
            files.write(uri,java.util.Base64.getDecoder().decode(
                "UEFJWAEAAQIDBAUGBwgJCgsMDQ4PEBESExQVFhcYGRobIxwP7NaVDOO625GiWlh8FD3Hi8S4Fshzb3zTbHxZS1v4Ogxae1I8jAOZ+DCY0q4vtP8EnMrQs46cv0HUqlMRz0YVyEjjCXNDufRQzUHU"))
            assertEquals("Fixture",files.unlock(uri,phrase()).title)
            val track = Track(listOf(Observation(7,Point(12.0,25.0),.95)),100,100,"Synthetic",null,
                "Stopped",null,frames=listOf(GrayFrame.from(0,2,1,byteArrayOf(4,9))))
            val record = Record("Synthetic","Sample",1,track)
            files.write(uri,files.encrypt(record,phrase()))
            val wrong = "Synthetic wrong phrase".toCharArray()
            assertTrue(runCatching { files.unlock(uri,wrong) }.isFailure)
            assertTrue(wrong.all { it.code==0 })
            val result = files.unlock(uri,phrase())
            assertEquals(record.encode(),result.json)
            assertTrue(Record.read(result.json).track!!.frames.isEmpty())
        } finally {
            assertEquals(1,resolver.delete(uri,null,null))
        }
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
        text("Explore hidden motion").performScrollTo().performClick()
        awaitText("Play gap")
        text("Reveal return").assertDoesNotExist()
        ui.onNodeWithContentDescription("Sample timeline").performScrollTo()
            .performTouchInput { click(percentOffset(.35f,.5f)) }
        ui.waitForIdle()
        awaitText("Reveal return")
        text("Reveal return").performScrollTo().performClick()
        awaitText("Withheld track sample")
        text("Close hidden motion").performScrollTo().performClick()
        awaitText("Forecast check")
        text("Compare horizons").performScrollTo().performClick()
        awaitText("Matched time windows")
        ui.onAllNodesWithText("Motion closer").assertCountEquals(3)
        text("Discard and restart").performScrollTo().performClick()
        text("Keep track").performClick()
        text("Discard and restart").performClick()
        text("Discard").performClick()
        text("Save track").assertDoesNotExist()
    }

    @Test fun startupFindsOnlyLatestCheckpointAndDiscardCannotResurrectIt() = runBlocking {
        val app=ApplicationProvider.getApplicationContext<LabApp>()
        val model=ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java] }
        model.checkingRecovery.first { !it }
        val samples=List(9) { Observation(it*40_000_000L,Point(it+10.0,12.0),.99) }
        val t=Track(samples,100,100,"Synthetic",null,"Interrupted",null)
        val dao=app.experiments
        val store=androidx.lifecycle.ViewModelStore()
        try {
            assertNull(dao.draft())
            model.checkpoint(t.copy(samples=samples.take(3)))
            model.checkpoint(t).join()
            val restored=ui.runOnIdle {
                androidx.lifecycle.ViewModelProvider(store,
                    androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory(app))[LabModel::class.java]
            }
            restored.checkingRecovery.first { !it }
            val draft=requireNotNull(restored.pendingTrack.value)
            assertEquals(t.samples,draft.samples)
            assertNull(draft.forecast)
            assertTrue(restored.hasDraft.value)
            restored.checkpoint(t)
            restored.clearTrack(draft)
            kotlinx.coroutines.withTimeout(5000) { restored.pendingTrack.first { it==null } }
            assertNull(dao.draft())
        } finally {
            ui.runOnIdle { store.clear() }
            dao.clearDraft()
        }
    }
}
