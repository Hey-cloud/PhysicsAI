package org.physicsai.lab

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.*
import org.junit.Assert.*
import org.physicsai.core.*
import org.physicsai.lab.data.*

class DiceLabTest {
    @get:Rule val ui = createAndroidComposeRule<MainActivity>()
    private val app get() = ApplicationProvider.getApplicationContext<LabApp>()
    private fun text(s: String) = ui.onNodeWithText(s)
    private fun tap(s: String) = text(s).performScrollTo().performClick()
    private fun waitFor(s: String) = ui.waitUntil(30000) {
        ui.onAllNodesWithText(s).fetchSemanticsNodes().isNotEmpty()
    }
    private fun syntheticTrack(): Track {
        val points = List(31) { i -> Observation(i * 30_000_000L, Point(35.0 + minOf(i,15),50.0),.98) }
        return Track(points, 200, 200, "Synthetic", Calibration(Point(0.0,0.0),Point(100.0,0.0),.1),
            "Stopped by user",SavedForecast(Motion.fit(points) as Estimate.Forecast),captureStartMs=System.currentTimeMillis())
    }

    @Test fun lockBeforeRevealAndPracticeExclusion() {
        val dao = app.experiments
        val before = runBlocking { dao.diceIds() }
        try {
            text("Lab").performClick()
            text("Dice").assertIsDisplayed().performClick()
            text("Record outcome").assertDoesNotExist()
            tap("Closed cup")
            text("Vertical lift").assertExists()
            tap("Separate base settings")
            tap("Vary friction · experimental")
            tap("256")
            text("Base rebound").assertExists()
            ui.onNodeWithContentDescription("Top face 5").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            ui.onNodeWithContentDescription("Front face 2").assertIsNotEnabled()
            tap("Round")
            text("Inside diameter").assertExists()
            tap("32")
            tap("Simulate hidden die")
            waitFor("Lock practice")
            tap("Evidence and uncertainty")
            text("Sampling uncertainty").assertExists()
            tap("Hide forecast details")
            text("Record outcome").assertDoesNotExist()
            tap("Lock practice")
            waitFor("Locked practice")
            val id = runBlocking { (dao.diceIds() - before.toSet()).single() }
            val lock = runBlocking { Record.read(dao.payload(id)!!).dice!! }
            assertNull(lock.result)
            assertEquals(5,lock.forecast.config.pose.top)
            assertTrue(lock.forecast.config.round)
            assertTrue(lock.forecast.config.closed)
            assertNotNull(lock.forecast.config.baseFriction)
            assertEquals(DiceSimulation.EXTENDED,lock.forecast.config.model)
            assertTrue(lock.forecast.config.frictionSpread>0.0)
            assertNotNull(lock.forecast.generatedMs)
            // The temporary lock confirmation can cover controls scrolled to the bottom edge.
            ui.waitUntil(15000) { ui.onAllNodesWithText("Locked in Journal").fetchSemanticsNodes().isEmpty() }
            tap("Ensemble size")
            text("Ensemble size").assertIsSelected()
            tap("Compare simulation")
            waitFor("Replay settled")
            assertEquals(lock,runBlocking { Record.read(dao.payload(id)!!).dice!! })
            ui.activityRule.scenario.recreate()
            waitFor("Locked practice")
            text("Record outcome").assertIsNotEnabled()
            ui.onNodeWithContentDescription("Revealed face 3").performScrollTo().assertIsDisplayed().performClick().assertIsSelected()
            tap("Record outcome")
            waitFor("Confirm face")
            text("Cancel").performClick()
            assertNull(runBlocking { Record.read(dao.payload(id)!!).dice!!.result })
            tap("Record outcome")
            waitFor("Confirm face")
            text("Confirm face").performClick()
            waitFor("Recorded face · 3")
            text("Record outcome").assertDoesNotExist()
            val after = runBlocking { Record.read(dao.payload(id)!!).dice!! }
            assertEquals(lock.forecast,after.forecast)
            assertEquals(0,DiceStats.of(listOf(after)).scored)
            val title = runBlocking { Record.read(dao.payload(id)!!).title }
            text("Journal").performClick()
            waitFor(title)
            text(title).performClick()
            waitFor("Recorded face · 3")
            text("Export dice CSV").assertExists()
            text("Round · diameter / height").assertExists()
            text("Moving bottom").assertExists()
        } finally {
            runBlocking { (dao.diceIds() - before.toSet()).forEach { dao.delete(it) } }
        }
    }

    @Test fun selectedCupRecordingRequiresAcknowledgementAndExportsScores() = runBlocking {
        val dao = app.experiments
        val name = "Synthetic cup ${System.nanoTime()}"
        val track = syntheticTrack()
        val source = dao.save(Entry.from(Record(name,"",System.currentTimeMillis(),track)))
        val path = CupPath.measured(track)
        val x = TrialFeatures(DiceTrial.uniform,1,false,false,path.duration,path.maxSpeed,DiceSimulation.MODEL)
        val rows = List(30) { LabeledTrial(x,it%6+1) }
        val study = LearningStudy.fit(TrainingPool(rows,AuditCounts(),false),Cohort.ALL)
        val savedModel = dao.save(Entry.from(Record("Earlier study","",track.captureStartMs!!-10000,study=study)))
        val before = dao.diceIds()
        val file = java.io.File.createTempFile("dice",".csv",app.cacheDir)
        try {
            text("Lab").performClick()
            text("Dice").assertIsDisplayed().performClick()
            tap("Cup track")
            ui.onNodeWithContentDescription("Top face 4").performScrollTo().performClick()
            tap("Open Live to record")
            text("Lab").performClick()
            waitFor("Choose saved track")
            ui.onNodeWithContentDescription("Top face 4").assertIsSelected()
            waitFor("Choose saved track")
            tap("Choose saved track")
            ui.onNodeWithText(name,substring = true).performScrollTo().performClick()
            waitFor("Mean patch similarity")
            tap("32")
            tap("Simulate hidden die")
            waitFor("Lock forecast")
            text("Lock forecast").assertIsNotEnabled()
            fun chooseStudy() {
                tap("Choose model version")
                ui.onNodeWithText("Earlier study",substring=true).assertIsDisplayed().performClick()
                text("Use original only").assertExists()
                waitFor("Experimental correction")
            }
            chooseStudy()
            tap("Use original only")
            text("Experimental correction").assertDoesNotExist()
            chooseStudy()
            tap("Even")
            ui.onNodeWithContentDescription("Confirm covered trial").performScrollTo().performClick()
            tap("Lock forecast")
            waitFor("Locked cup forecast")
            val id = (dao.diceIds() - before.toSet()).single()
            val saved = Record.read(dao.payload(id)!!)
            assertTrue(saved.dice!!.measured)
            assertEquals(DiceObservation.from(track),saved.dice!!.forecast.observation)
            assertEquals(study.versionId, saved.dice!!.comparison!!.modelId)
            assertEquals(Lighting.EVEN,saved.dice!!.light)
            dao.delete(savedModel)
            assertEquals(0,DiceStats.of(listOf(requireNotNull(saved.dice))).scored)
            val trial = dao.revealDice(id,4,System.currentTimeMillis())
            assertEquals(saved.dice!!.comparison,trial.comparison)
            val model = ui.runOnIdle { androidx.lifecycle.ViewModelProvider(ui.activity)[LabModel::class.java] }
            model.export(id,android.net.Uri.fromFile(file),true).join()
            assertEquals(trial.toCsv(),file.readText())
            assertEquals(1,DiceStats.of(listOf(trial)).scored)
        } finally {
            (dao.diceIds() - before.toSet()).forEach { dao.delete(it) }
            dao.delete(source)
            dao.delete(savedModel)
            file.delete()
        }
    }

    @Test fun recordedScoresCompareOnlyAfterPriorOutcome() = runBlocking<Unit> {
        val dao = app.experiments
        val fixture = DiceSimulation.run(DiceConfig(CupPath.measured(syntheticTrack()),DiePose(),count = 32))
        val ids = mutableListOf<Long>()
        try {
            for (i in 1L..2L) {
                val time = i * 1000L
                val dice = DiceTrial(fixture,time).reveal(1,time+100)
                ids += dao.save(Entry.from(Record("Synthetic comparison $i","",time,dice = dice)))
            }
            text("Lab").performClick()
            text("Dice").assertIsDisplayed().performClick()
            waitFor("Recorded-track scores")
            tap("Recorded-track scores")
            text("History Brier").performScrollTo().assertIsDisplayed()
            text("History log loss").assertExists()
            text("Starting face hits").performScrollTo().assertIsDisplayed()
        } finally {
            ids.forEach { dao.delete(it) }
        }
    }

    @Test fun concurrentOutcomeAndRepeatLockCannotReplaceForecast() = runBlocking {
        val db = Room.inMemoryDatabaseBuilder(app,LabDatabase::class.java).build()
        try {
            val dao = db.experiments()
            val track = syntheticTrack()
            val source = dao.save(Entry.from(Record("Synthetic measurement","",1L,track)))
            val forecast = DiceSimulation.run(DiceConfig(CupPath.measured(track),DiePose(),count = 32))
            val record = Record("Synthetic lock","",2L,dice = DiceTrial(forecast,2L))
            val id = dao.lockDice(record,source)
            assertTrue(runCatching { dao.lockDice(record,source) }.isFailure)
            val outcomes = listOf(1,2).map { face ->
                async(Dispatchers.IO) { runCatching { dao.revealDice(id,face,3L) }.isSuccess }
            }.awaitAll()
            assertEquals(1,outcomes.count { it })
            val final = requireNotNull(Record.read(dao.payload(id)!!).dice)
            assertEquals(forecast,final.forecast)
            assertNotNull(final.result)
            assertTrue(runCatching { dao.revealDice(id,5,4L) }.isFailure)
            assertEquals(1,dao.recentDice().first().size)
        } finally { db.close() }
    }
}
