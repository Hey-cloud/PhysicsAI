package org.physicsai.core

import kotlin.test.*

class ExchangeTest {
    private val pool = TrainingPool.example()
    private val source = LearningStudy.fit(pool,Cohort.ALL)

    @Test fun flatStudyImportsExcludeFreeTextAndRejectAlteredFits() {
        val old = Record("Old","\"untrusted { notes}",1,schema=6,study=source)
        fun load(record: Record) = StudyExchange.verify(StudyExchange.read(record.encode().byteInputStream()))
        assertEquals(source,load(old))
        val current = Record("Imported","",2,study=load(old),importedStudy=true)
        assertEquals("Imported example",current.category)
        assertEquals(source,load(current))
        assertFails { current.copy(schema=6) }
        assertFails { load(old.copy(study=source.copy(model=source.model.copy(weights=List(12){0.0})))) }
        assertFails { load(Record("Note","",1)) }
        assertFails { StudyExchange.verify(source) { error("cancelled") } }
        assertFails { AuditCounts(chronology=Int.MAX_VALUE) }
    }

    @Test fun inputLimitsBeforeDeserialization() {
        for (s in listOf("{", " ".repeat(StudyExchange.LIMIT+1), "[".repeat(70)+"]".repeat(70),
            """{"schema":10,"study":{}}""", """{"schema":7,"study":{"rows":[]}}""")) {
            assertFails { StudyExchange.read(s.byteInputStream()) }
        }
        assertFails { StudyExchange.read(byteArrayOf(-1).inputStream()) }
    }

    @Test fun stratificationDoesNotChangeFitOrRevealPrivateMeasurements() {
        val rows = pool.rows.map { it.copy(inputs = it.inputs.copy(sourceModel=DiceSimulation.MODEL)) }
        val earlier = LearningStudy.fit(TrainingPool(rows,AuditCounts(),false),Cohort.ALL)
        val metadata = rows.mapIndexed { i,r ->
            r.copy(conditions=if(i%2==0) CaptureConditions(Lighting.DIM,.94,20.0)
                else CaptureConditions(Lighting.EVEN,.98,30.0))
        }
        val study = LearningStudy.fit(TrainingPool(metadata,AuditCounts(),false),Cohort.ALL)
        assertEquals(earlier.model,study.model)
        assertEquals(earlier.versionId,study.versionId)
        val report = Evaluation(study)
        assertEquals(18,report.slices.single { it.name == "Light · Dim" }.count)
        assertEquals(18,report.slices.single { it.name == "Sampling ≥ 25 Hz" }.count)
        assertEquals(18,report.slices.single { it.name == "Similarity < 0.95" }.count)
        assertEquals(36,report.trends.sumOf { it.last-it.first+1 })
        assertEquals(0.0,report.faceGaps(Predictor.FIT).sum(),1e-10)
        assertTrue(buildString { study.writeLearningCsv(this) }.trim().lines().all { it.split(',').size==27 })
        assertFails { pool.rows.first().copy(conditions=metadata.first().conditions) }
        assertFails { CaptureConditions(Lighting.DIM,.3,30.0) }
    }
}
