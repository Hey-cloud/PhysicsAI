package org.physicsai.core

import kotlin.test.*
import kotlin.math.*

class MechanicsQuestionsTest {
    private fun brief(kind: Mechanism) = Record("synthetic","private",1,mechanics=MechanicsSetup(kind)).researchBrief()

    @Test fun allControlsRunTheirOwnSolverWithoutChangingSource() {
        for (kind in Mechanism.entries) {
            val b = brief(kind)
            for (dial in kind.dials) {
                val sweep = assertNotNull(OfflineResearch.answer(b,"sweep ${dial.id}").sweep)
                assertTrue(sweep.points.size in 2..11)
                assertTrue(sweep.points.zipWithNext().all { it.first.input < it.second.input })
                val p = sweep.points.last()
                val reply = OfflineResearch.answer(b,"set ${dial.id} to ${p.input} ${dial.unit}")
                val setup = assertNotNull(reply.mechanics,"$kind / $dial / $reply")
                assertEquals(p.input,setup[dial.id])
                assertEquals(setup.simulate().readings,p.readings)
            }
            assertEquals(MechanicsSetup(kind),b.mechanics)
        }
    }

    @Test fun periodMatchesAnalyticLawAndNoInventedStops() {
        val sweep = OfflineResearch.answer(brief(Mechanism.PENDULUM),"sweep length").sweep!!
        val periods = sweep.values("Small-angle period" to "s")
        for ((i,p) in sweep.points.withIndex()) assertEquals(2*PI*sqrt(p.input/9.81),periods[i]!!,1e-10)
        val braking = OfflineResearch.answer(brief(Mechanism.ROTOR),"sweep torque").sweep!!
        assertNull(braking.values("Time to stop" to "s").first())
        assertTrue(braking.values("Time to stop" to "s").last()!! > 0)
    }

    @Test fun conversationChainsOnlyValidChanges() {
        val b=brief(Mechanism.BOUNCE)
        val step=OfflineResearch.answer(b,"what if drop is 4 m?").mechanics!!
        val next=OfflineResearch.answer(b,"rebound 3 m",mechanics=step).mechanics!!
        assertEquals(4.0,next["drop"])
        assertEquals(3.0,next["rebound"])
        val comparison=OfflineResearch.answer(b,"Compare predictions",mechanics=next)
        assertContains(comparison.text,"2.0 m → 4.0 m")
        assertContains(comparison.text,"1.28 m → 3.0 m")
        val sweep=OfflineResearch.answer(b,"sweep drop",mechanics=next).sweep!!
        assertEquals(3.0,sweep.points.first().input)
        assertTrue(sweep.points.first().readings.any { it.name=="Restitution" && it.value==1.0 })
        for (q in listOf("drop 1 m","rebound 3 m","drop 4","drop 4 M","drop 4.001 m",
            "drop 4 m mass 3 kg","drop 200 cm","drop 0 m","height 4 m","rebound -1 m"))
            assertNull(OfflineResearch.answer(b,q).mechanics,q)
    }
}
