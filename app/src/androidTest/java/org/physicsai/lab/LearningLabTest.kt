package org.physicsai.lab

import android.net.Uri
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*
import org.physicsai.lab.data.*

class LearningLabTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<LabApp>()
    private fun text(s: String) = ui.onNodeWithText(s)
    private fun tap(s: String) = text(s).performScrollTo().performClick()
    private fun waitFor(s: String) = ui.waitUntil(25000) {
        ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()
    }
    private fun open() {
        text("Journal").performClick()
        text("Learning lab").performClick()
        waitFor("Load recorded trials")
    }

    @Test fun noImplicitTrainingAndExampleIsSeparate() {
        open()
        text("Train and evaluate").assertDoesNotExist()
        tap("Load recorded trials")
        waitFor("Eligibility check")
        text("Synthetic example").assertDoesNotExist()
        text("Held-out comparison").assertDoesNotExist()
        tap("Choose another dataset")
        tap("Try synthetic example")
        waitFor("Synthetic example")
        text("Eligibility check").assertDoesNotExist()
        tap("Closed")
        text("90").assertExists()
        tap("Train and evaluate")
        waitFor("Held-out comparison")
        tap("Calibration and errors")
        waitFor("Confusion matrix")
        text("Face bias check").assertExists()
        tap("Show test trends")
        text("Earlier to later").assertExists()
        text("Mean calibration gap").assertExists()
        ui.activityRule.scenario.recreate()
        waitFor("Held-out comparison")
        ui.onNode(hasText("Uniform") and hasClickAction()).performScrollTo().performClick().assertIsSelected()
        waitFor("No unique lead for a confidence check.")
        tap("Compare groups")
        text("Training faces").assertExists()
        tap("Review dataset")
        text("Closed").assertIsSelected()
        text("Held-out comparison").assertDoesNotExist()
    }

    @Test fun saveAndReplayDerivedStudyAndExportCsv() = runBlocking<Unit> {
        val name = "Synthetic saved report ${System.nanoTime()}"
        val dao = app.experiments
        val file = File.createTempFile("study",".csv",app.cacheDir)
        try {
            open()
            tap("Try synthetic example")
            waitFor("Train and evaluate")
            tap("Train and evaluate")
            waitFor("Held-out comparison")
            tap("Save study")
            text("Experiment title").performTextReplacement(name)
            text("Save").performClick()
            waitFor(name)
            text(name).performClick()
            waitFor("Export study CSV")
            waitFor("Held-out comparison")
            text("Synthetic example").assertExists()
            val id = dao.history().first().single { it.title==name }.id
            val study = requireNotNull(Record.read(dao.payload(id)!!).study)
            assertTrue(study.synthetic)
            val model = ui.runOnIdle { ViewModelProvider(ui.activity)[LabModel::class.java] }
            model.export(id,Uri.fromFile(file),true).join()
            assertEquals(buildString { study.writeLearningCsv(this) },file.readText())
            assertEquals(181,file.readLines().size)
        } finally {
            dao.history().first().filter { it.title == name }.forEach { dao.delete(it.id) }
            file.delete()
        }
    }

    @Test
    @androidx.test.filters.SdkSuppress(minSdkVersion = 29)
    fun verifyBeforeImportAndKeepTheCopySeparate() = runBlocking<Unit> {
        val resolver = app.contentResolver
        val media = android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.MediaColumns.DISPLAY_NAME,"study-${System.nanoTime()}.json")
            put(android.provider.MediaStore.MediaColumns.MIME_TYPE,"application/json")
            put(android.provider.MediaStore.MediaColumns.IS_PENDING,1)
        }
        val uri = requireNotNull(resolver.insert(media,values))
        val title = "Imported fixture ${System.nanoTime()}"
        try {
            val sample = LearningStudy.fit(TrainingPool.example(),Cohort.ALL)
            val record = Record("Do not copy","Private notes",1L,study=sample)
            resolver.openOutputStream(uri)!!.bufferedWriter().use { it.write(record.encode()) }
            open()
            text("Import study JSON").assertExists()
            ui.runOnIdle { ViewModelProvider(ui.activity)[LearningSession::class.java].openFile(resolver,uri) }
            waitFor("Refit and verify")
            text("Save study").assertDoesNotExist()
            tap("Refit and verify")
            waitFor("Held-out comparison")
            text("Imported study · fit reproduced").assertExists()
            tap("Save study")
            text("Experiment title").performTextReplacement(title)
            text("Save").performClick()
            waitFor(title)
            val id = app.experiments.history().first().single { it.title==title }.id
            val saved = Record.read(app.experiments.payload(id)!!)
            assertEquals("Imported example",saved.category)
            assertEquals("",saved.notes)
            assertEquals(sample,saved.study)
        } finally {
            resolver.delete(uri,null,null)
            app.experiments.history().first().filter { it.title==title }.forEach { app.experiments.delete(it.id) }
        }
    }

    @Test fun recordedFixturesProduceAnIndependentSavedSnapshot() = runBlocking<Unit> {
        val dao = app.experiments
        val ids = mutableListOf<Long>()
        val raw = DiceConfig(CupPath.practice(0),DiePose(),count=32)
        val forecast = DiceSimulation.run(raw)
        try {
            repeat(31) { i ->
                val time = 10_000L*(i+1)
                val p = raw.path.copy(source="track",scale=.001,meanMatch=.99,sourceStartMs=time)
                val input = forecast.copy(config=raw.copy(path=p))
                val pending = DiceTrial(input,time+3000)
                val trial = if (i==30) pending else pending.reveal(i%6+1,time+4000)
                ids += dao.save(Entry.from(Record("Test fixture","Private note",trial.lockedMs,dice=trial)))
            }
            val model = ui.runOnIdle { ViewModelProvider(ui.activity)[LabModel::class.java] }
            val pool = model.trainingPool()
            assertEquals(1,pool.audit.pending)
            val study = LearningStudy.fit(pool,Cohort.ALL)
            assertFalse(study.synthetic)
            assertEquals(6,study.test.size)
            val record = Record("Test fixture","",500000,study=study)
            assertFalse(record.encode().contains("Private note"))
            assertFalse(record.encode().contains("sourceStartMs"))
            assertFalse(record.encode().contains("CupPoint"))
            val id = dao.save(Entry.from(record))
            ids += id
            dao.delete(ids.first())
            assertEquals(study,Record.read(dao.payload(id)!!).study)
            val pts = List(81) { Observation(it*25_000_000L,Point(50.0,50.0),.99) }
            val source = Track(pts,200,200,"Synthetic",Calibration(Point(0.0,0.0),Point(100.0,0.0),.1),
                "Stopped by user",SavedForecast(Motion.fit(pts) as Estimate.Forecast),captureStartMs=600000L)
            val tid = dao.save(Entry.from(Record("Test source","",605000,source)))
            ids += tid
            val original = forecast.copy(config=raw.copy(path=CupPath.measured(source)))
            val extra = record.proposeComparison(original)
            val paired = Record("Paired","",610000,dice=DiceTrial(original,610000,comparison=extra))
            assertTrue(runCatching { dao.lockDice(paired,tid) }.isFailure)
            assertTrue(runCatching { dao.lockDice(paired,tid,tid) }.isFailure)
            val pairedId = dao.lockDice(paired,tid,id)
            ids += pairedId
            assertEquals(extra,dao.revealDice(pairedId,4,620000).comparison)
        } finally { ids.forEach { dao.delete(it) } }
    }
}
