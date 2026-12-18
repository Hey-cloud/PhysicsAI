package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class LearningTest {
    private val example = TrainingPool.example()
    private fun fit() = LearningStudy.fit(example,Cohort.ALL)

    @Test fun exportSyntheticStudyForIndependentReproduction() {
        val study = fit()
        val report = Evaluation(study)
        val folder = java.io.File("build/reports/example").apply { mkdirs() }
        val file = folder.resolve("study.json")
        file.writeText(Record("Synthetic example","",1L,study=study).encode())
        val restored = Record.read(file.readText()).study!!
        assertEquals(study,restored)
        val csv = folder.resolve("study.csv")
        csv.bufferedWriter().use { restored.writeLearningCsv(it) }
        val test = csv.readLines().drop(1).map { it.split(',') }.filter { it[2]=="test" }
        val expected = report.models.getValue(Predictor.FIT)
        assertEquals(36,test.size)
        assertEquals(expected.brier,test.map { it[22].toDouble() }.average(),1e-12)
        assertEquals(expected.logLoss,test.map { it[23].toDouble() }.average(),1e-12)
    }

    @Test fun testLabelsDoNotChangeFitOrModelSelection() {
        val fitted = fit()
        assertEquals(108,fitted.train.size)
        assertEquals(36,fitted.validation.size)
        assertEquals(36,fitted.test.size)
        val reversed = example.rows.mapIndexed { i,row ->
            if (i >= fitted.testStart) row.copy(actual=7-row.actual) else row
        }
        val second = LearningStudy.fit(example.copy(rows = reversed),Cohort.ALL)
        assertEquals(fitted.model,second.model)
        assertEquals(fitted.versionId,second.versionId)
        assertEquals(fitted.validationLosses,second.validationLosses)
        assertEquals(fitted.reference,second.reference)
        assertNotEquals(Evaluation(fitted).models,Evaluation(second).models)
    }

    @Test fun changeValidationOnlyAffectsSelectionNotCandidateWeights() {
        val s = fit()
        val contaminated = example.rows.mapIndexed { i,q ->
            if (i in s.trainEnd until s.testStart) q.copy(actual = 1) else q
        }
        val changed = LearningStudy.fit(example.copy(rows = contaminated),Cohort.ALL)
        val expected = DiceFit.train(s.train,changed.model.penalty) {}
        assertEquals(expected,changed.model)
        assertNotEquals(s.validationLosses,changed.validationLosses)
    }

    @Test fun learnsFromTrainingRowsAndCanBeCancelled() {
        val training = example.rows.take(60).map { it.copy(actual=4) }
        val m = DiceFit.train(training,.01) {}
        val base = training.map { it.inputs.probabilities[3] }.average()
        assertTrue(training.map { m.predict(it.inputs)[3] }.average() > base+.35)
        assertFails { LearningStudy.fit(example,Cohort.ALL) { error("stop") } }
        assertFails { LearningStudy.fit(example.copy(rows=training.take(29)),Cohort.ALL) }
        assertFails { m.copy(weights = listOf(Double.NaN)) }
        assertFails { m.copy(version = "unknown") }
    }

    @Test fun exampleStaysSeparatedAndReproducible() {
        assertEquals(example,TrainingPool.example())
        assertFails { example.copy(synthetic=false) }
        val s = LearningStudy.fit(example,Cohort.ROUND)
        assertTrue(s.rows.all { it.inputs.round })
        assertEquals(90,s.filtered)
        assertTrue(s.outside(s.test.first().inputs.copy(round=false)))
        assertTrue(s.outside(s.test.first().inputs.copy(peakSpeed=1.99)))
        val record = Record("Synthetic","",1,study=s)
        assertEquals("Example study",record.category)
        assertFails { record.copy(schema=5) }
        val decoded = Record.read(record.encode())
        assertEquals(record,decoded)
        assertEquals(Evaluation(s).models,Evaluation(decoded.study!!).models)
        val csv = buildString { s.writeLearningCsv(this) }.trimEnd().lines()
        assertEquals(91,csv.size)
        assertEquals(s.test.size,csv.count { ",test," in it })
        assertTrue(csv.all { it.split(',').size == 24 })
        assertTrue(csv.drop(1).all { ",example," in it })
    }

    @Test fun tiesCalibrationConfusionAndWilson() {
        val tied = PredictionScore(DiceTrial.uniform,1)
        val perfect = PredictionScore(listOf(.8,.08,.05,.04,.02,.01),1)
        val wrong = perfect.copy(face=5)
        val r = ModelReport(listOf(tied,perfect,wrong))
        assertEquals(Accuracy(1,2),r.topOne)
        assertEquals(Accuracy(1,2),r.topThree)
        assertEquals(.3,r.calibrationError!!,1e-9)
        assertEquals(2,r.bins.last().count)
        assertEquals(1,r.matrix[0][6])
        assertEquals(1,r.matrix[4][0])
        assertEquals(3,r.matrix.sumOf { it.sum() })
        assertEquals(.09453,r.topOne.wilson()!!.start,1e-4)
        assertEquals(.90547,r.topOne.wilson()!!.endInclusive,1e-4)
        assertNull(ModelReport(listOf(tied)).topOne.wilson())
        assertEquals(ln(6.0),tied.score.logLoss,1e-10)
    }

    @Test fun auditCountsOnlyChronologicalUniqueMeasuredPairs() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),count=32)
        val practice = DiceSimulation.run(c)
        fun trial(start: Long,locked:Long=start+3000,revealed: Long?=locked+50,withheld:Boolean=false): DiceTrial {
            val p = c.path.copy(source="track",scale=.001,meanMatch=.98,sourceStartMs=start)
            val f = practice.copy(config=c.copy(path=p),settled=if (withheld) List(6){0} else practice.settled)
            val lock = DiceTrial(f,locked)
            return if (revealed == null) lock else lock.reveal(1,revealed)
        }
        val rows = listOf(1L to DiceTrial(practice,1),2L to trial(1000),
            3L to trial(1000),4L to trial(2000),5L to trial(5000,revealed=null),
            6L to trial(9000,withheld=true),7L to trial(13000,locked=13100),
            8L to trial(17000,revealed=20000),9L to trial(21000))
        val pool = TrainingPool.prepare(rows.reversed(),1)
        assertFalse(pool.synthetic)
        assertEquals(2,pool.rows.size)
        assertEquals(AuditCounts(1,1,1,3,1,1),pool.audit)
        assertFails { TrialFeatures.from(practice) }
    }

    @Test fun compareOnlyEligibleFutureTrialsAndPreserveTheOriginal() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),count=32)
        val practice = DiceSimulation.run(c)
        val path = c.path.copy(source="track",scale=.001,meanMatch=.98,sourceStartMs=10000)
        val future = practice.copy(config=c.copy(path=path))
        val rows = List(30) { LabeledTrial(TrialFeatures.from(future),it%6+1) }
        val study = LearningStudy.fit(TrainingPool(rows,AuditCounts(),false),Cohort.ALL)
        val saved = Record("Saved","",5000L,study=study)
        val comparison = saved.proposeComparison(future)
        val locked = DiceTrial(future,13000L,comparison=comparison)
        assertTrue(lockedScores(listOf(1L to locked)).isEmpty())
        val revealed = locked.reveal(4,14000L)
        assertEquals(future,revealed.forecast)
        assertEquals(comparison,revealed.comparison)
        val record = Record("Lock","",13000L,dice=revealed)
        assertEquals(record,Record.read(record.encode()))
        assertFails { record.copy(schema=5) }
        assertTrue(revealed.toCsv().trimEnd().lines().all { it.split(',').size==15 })
        val report = lockedScores(listOf(1L to revealed)).single()
        assertEquals(revealed.score!!.brier,report.original)
        assertEquals(DiceTrial.score(comparison.p,4).brier,report.fitted)
        assertFails { saved.copy(study=fit()).proposeComparison(future) }
        assertFails { saved.proposeComparison(practice) }
        assertFails { saved.copy(createdMs=10000L).proposeComparison(future) }
        assertFails { saved.proposeComparison(future.copy(config=future.config.copy(round=true))) }
        assertFails { saved.proposeComparison(future.copy(settled=List(6) { 0 })) }
        assertFails { locked.copy(lockedMs=10100L) }
        assertFails { comparison.copy(modelId="0000000000000000") }
        assertFails { comparison.copy(fit=study.model.copy(weights=List(12){0.0})) }
        assertFails { locked.copy(comparison=comparison.copy(p=comparison.p.reversed())) }
    }

    @Test fun unseenCasesNeverAffectTrainingFrequencies() {
        val s = fit()
        assertEquals(1.0,s.reference.sum(),1e-10)
        val scores = Evaluation(s)
        assertEquals(6,scores.trainLabels.size)
        assertEquals(s.test.size,scores.testLabels.sum())
        assertTrue(scores.labelShift in .0..1.0)
        scores.models.values.forEach {
            assertEquals(s.test.size,it.predictions.size)
            assertTrue(it.logLoss.isFinite())
            assertTrue(it.brier in .0..2.0)
            assertTrue(it.predictions.all { p -> abs(p.p.sum()-1)<1e-9 })
        }
    }
}
