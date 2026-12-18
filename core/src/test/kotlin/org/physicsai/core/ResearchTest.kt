package org.physicsai.core

import kotlin.test.*

class ResearchTest {
    private val flight = Launch(8.0,30.0,1.0,9.81)
    private fun entry() = Record("private title","private comments",1)
    private val brief = entry().copy(shot=Shot(flight)).researchBrief()

    @Test fun retrieverCoversTheControlsAndAbstains() {
        for (topic in Question.entries) assertEquals(topic,LocalQuestions.infer(topic.prompt))
        assertEquals(Question.METHOD,LocalQuestions.infer("Can you explain the formula?"))
        assertEquals(Question.LIMITS,LocalQuestions.infer("How reliable is this?"))
        assertEquals(Question.COMPARE,LocalQuestions.infer("Which model is better?"))
        assertNull(LocalQuestions.infer("How old is the moon?"))
        assertNull(LocalQuestions.infer(""))
        assertNull(LocalQuestions.infer("formula uncertainty"))
        assertTrue(OfflineResearch.answer(brief,"Weather tomorrow").heading.contains("can’t"))
    }

    @Test fun sequentialChangesRerunSolverAndKeepSource() {
        val first=OfflineResearch.answer(brief,"What if speed is 20 m/s?")
        val second=OfflineResearch.answer(brief,"Angle 45 degrees",first.scenario)
        assertEquals(flight.copy(speed=20.0,degrees=45.0),second.scenario)
        assertTrue(second.text.contains(requireNotNull(second.scenario).range.show()))
        assertEquals(flight,brief.launch)
        assertTrue(OfflineResearch.answer(brief,"Compare forecasts",second.scenario).text.contains(flight.range.show()))
        for (q in listOf("height 3 miles","speed -1 m/s","angle 91 degrees","gravity 0 m/s²",
            "angle 34 degrees height 7 m","height 2")) assertNull(OfflineResearch.answer(brief,q).scenario)
        assertEquals(1.62,OfflineResearch.answer(brief,"gravity 1.62 m/s²").scenario!!.gravity)
    }

    @Test fun studyResponsesUseHeldOutScoresOnlyAndOmitPrivateFields() {
        val s=LearningStudy.fit(TrainingPool.example(),Cohort.ALL)
        val b=entry().copy(study=s,importedStudy=true).researchBrief()
        assertTrue(b.source.contains("Synthetic"))
        assertTrue(b.source.contains("unverified"))
        val response=OfflineResearch.answer(b,"Compare predictions")
        assertTrue(response.text.contains(Evaluation(s).models.getValue(Predictor.FIT).brier.show(4)))
        assertFalse(b.toString().contains("private"))
        assertNull(OfflineResearch.answer(b,"speed 20 m/s").scenario)
    }

    @Test fun measurementTrackAndTwinUseStructuredInputs() {
        val ruler=Ruler(Calibration(Point(.0,.0),Point(100.0,.0),.1),Point(.0,.0),Point(80.0,.0),"Rear",200,200)
        assertTrue(entry().copy(ruler=ruler).researchBrief().result.contains("0.0800 m"))
        val samples=List(7) { Observation(it*40_000_000L,Point(it*10.0,1.0),.99) }
        val track=Track(samples,200,200,"Mock",null,"Stopped",null)
        val r=entry().copy(track=track).researchBrief()
        assertTrue(r.result.contains("60.000 px"))
        assertTrue(r.assumptions.contains("No distance scale"))
        val t=entry().copy(scene=TwinScene(listOf(TwinBody(grams=200)))).researchBrief()
        assertTrue(t.result.contains("0.20000 kg"))
        assertFalse(entry().researchBrief().result.contains("private"))
        Mechanism.entries.forEach { assertTrue(entry().copy(mechanics=MechanicsSetup(it)).researchBrief().method.isNotEmpty()) }
    }
}
