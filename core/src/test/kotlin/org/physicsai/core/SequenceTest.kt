package org.physicsai.core

import kotlin.test.*

class SequenceTest {
    private val experiment = GapExperiments.synthetic(GapExperiments.Example.STRAIGHT, 300)
    private val prior = Occlusion.predict(experiment.input) as GapResult.Prediction
    private val points = listOf(experiment.heldOut!!) + experiment.followUps

    @Test fun previousUpdatesRemainIndependentAndReplay() {
        val steps = Occlusion.sequence(prior, points)
        assertEquals(5, steps.size)
        assertEquals(steps.take(2), Occlusion.sequence(prior, points.take(2)))
        assertEquals(1.1, steps.last().forecast.seconds, 1e-8)
        assertTrue(steps.last().update.weights!!.first() > .95)
        val study = prior.study(points.first(), steps.first().update).copy(followUps = points.drop(1))
        val record = Record("Synthetic sequence","",1,gap = study)
        assertEquals(record, Record.read(record.encode()))
        assertFails { record.copy(schema = 3) }
        assertFails { study.copy(followUps = points) }
    }
    @Test fun rejectOutliersAndStopWithoutReusingTime() {
        val steps = Occlusion.sequence(prior, listOf(points[0],points[1].copy(position = Point(5.0, 25.0)),points[2]))
        assertEquals(2, steps.size)
        assertNotNull(steps.last().update.issue)
        assertTrue(steps.last().update.posterior.isEmpty())
        assertFails { Occlusion.sequence(prior,listOf(points[0],points[0])) }
        assertFails { Occlusion.sequence(prior, points) { error("cancel") } }
    }
    @Test fun rotationWrapsAndKeepsExtraTurns() {
        val a = RotationBounds.possible(350.0,10.0,.5,.5,0.0,90.0,0.0).single()
        assertEquals(30.0, a.center, 1e-10)
        assertEquals(0.0, a.radius)
        val alternatives = RotationBounds.possible(0.0,0.0,1.0,.25,0.0,360.0,0.0)
        assertEquals(listOf(270.0,0.0,90.0), alternatives.map { it.center })
        assertTrue(RotationBounds.possible(10.0,150.0,.25,.1,1.0,60.0,0.0).isEmpty())
        assertFails { RotationBounds.possible(1.0,2.0,0.0,.1,0.0,5.0,10.0) }
    }
    @Test fun accelerationAndReadingBoundsEncloseTrueHeading() {
        // Angular speed starts at 20 degrees/s with acceleration 40 degrees/s².
        val arc = RotationBounds.possible(1.0,14.0,.5,.5,1.0,100.0,40.0).single()
        assertTrue(40.0 in (arc.center - arc.radius)..(arc.center + arc.radius))
        assertTrue(RotationBounds.possible(0.0,0.0,1.0,1.0,10.0,360.0,720.0).any { it.radius == 180.0 })
    }
}
