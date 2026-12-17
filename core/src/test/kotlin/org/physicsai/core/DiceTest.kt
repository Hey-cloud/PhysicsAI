package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class DiceTest {
    private val config = DiceConfig(CupPath.practice(), DiePose(), count = 32)
    private val still = config.copy(path = CupPath.practice(0))

    @Test fun restMaintainsAllSixPossibleTopFaces() {
        for (top in 1..6) {
            val others = (1..3).filter { it != top && it != 7-top }
            val pose = DiePose(top, others[0], others[1])
            val body = Cube(still.copy(pose=pose), .0, .0, .1)
            repeat(1440) { assertTrue(body.advance(1.0/720,0.0,0.0,0.0,0.0)) }
            assertEquals(top, body.upperFace)
            assertTrue(body.settled)
            assertEquals(.008, body.z, .0001)
            assertEquals(0, body.impacts)
            assertEquals((1..6).toSet(), listOf(-3,-2,-1,1,2,3).map { pose.face(it) }.toSet())
        }
        assertFails { DiePose(1,6,2) }
        assertFails { DiePose(3,3,1) }
    }

    @Test fun torqueFreeQuarterTurnsInFlightAndGravity() {
        for ((x,y,expected) in listOf(Triple(1.0,0.0,5),Triple(-1.0,0.0,2),
                Triple(0.0,1.0,4),Triple(0.0,-1.0,3))) {
            val body = Cube(still,0.0,0.0,0.0)
            body.z = .035
            body.wx = x*PI/.08
            body.wy = y*PI/.08
            val energy = body.energy
            repeat(40) { body.advance(.001,0.0,0.0,0.0,0.0) }
            assertEquals(expected, body.upperFace)
            assertEquals(.035-4.905*.04*.04,body.z,1e-9)
            assertEquals(energy,body.energy,1e-9)
            assertFalse(body.settled)
        }
    }

    @Test fun contactSweepIncludesBothSlidingAndTumbling() {
        var tumbles = 0
        for (mm in listOf(40,60,80,100)) for (mu in listOf(.15,.45,.75)) {
            val test = DiceSimulation.run(config.copy(path = CupPath.practice(mm, 4), friction = mu, yawError = 30))
            println("Sweep $mm $mu ${test.settled}, unstable ${test.unstable}")
            assertEquals(0, test.unstable)
            assertTrue(test.resolved >= 26)
            tumbles += test.settled.drop(1).sum()
        }
        assertTrue(tumbles > 0)
        assertTrue(tumbles < 12 * config.count)
    }

    @Test fun deterministicShakingWithBoundedContactsAndReplay() {
        val vigorous = config.copy(path = CupPath.practice(80, 4), friction = .15, yawError = 30)
        val t = DiceSimulation.run(vigorous)
        println("Practice results ${t.settled} unresolved ${config.count - t.resolved}, unstable ${t.unstable}, impulses ${t.meanImpacts}")
        assertTrue(t.meanImpacts > .0)
        assertTrue(t.resolved >= 26)
        assertTrue(t.settled.count { it > 0 } >= 2)
        assertTrue(t.samples.all { it.xMm == null || abs(it.xMm) <= config.widthMm/2 })
        assertEquals(1.0, t.probabilities!!.sum(), 1e-10)
        assertTrue(t.entropy!! in 0.0..log2(6.0))
        assertEquals(t, DiceSimulation.run(vigorous))
        val lock = DiceTrial(t,1234)
        val record = Record("Synthetic trial", "", 1234, dice = lock)
        assertEquals(record, Record.read(record.encode()))
        assertFails { record.copy(schema = 3) }
        assertFails { DiceSimulation.run(config) { error("cancelled") } }
    }

    @Test fun roundWallsConstrainAllCornersAndReturnAnInwardImpulse() {
        val c = still.copy(round = true, friction = 0.0, restitution = .6)
        val cube = Cube(c,0.0,0.0,.12)
        cube.vx = .6
        cube.vy = .4
        var closing = false
        repeat(1440) {
            assertTrue(cube.advance(1.0/720,0.0,0.0,0.0,0.0))
            assertTrue(cube.maxRadialExtent(0.0,0.0) <= c.widthMm*.0005 + 1e-8)
            if (cube.x*cube.vx + cube.y*cube.vy < 0) closing = true
        }
        assertTrue(closing)
        assertTrue(cube.impacts > 0)
        assertFails { c.copy(widthMm = 55, offsetMm = 8, edgeMm = 25) }
    }

    @Test fun roundCoverPreservesStationaryPoseAndMovesWithCenter() {
        val rest = DiceSimulation.run(still.copy(round = true))
        assertEquals(still.count,rest.settled.first())
        val c = config.copy(round = true,path = CupPath.practice(80,4),yawError = 30)
        val forecast = DiceSimulation.run(c)
        assertEquals(0,forecast.unstable)
        assertTrue(forecast.resolved >= 26)
        assertTrue(forecast.meanImpacts > 0)
        assertTrue(forecast.samples.all { hypot(it.xMm!!,it.yMm!!) < 40 })
        assertEquals(forecast, DiceSimulation.run(c))
    }

    @Test fun stepSensitivityHasAnExplicitStationaryControl() {
        val c = config.copy(path = CupPath.practice(80,4), friction = .15, yawError = 30, count = 128)
        val coarse = DiceSimulation.run(c)
        val fine = DiceSimulation.run(c.copy(hz = 1440))
        assertEquals(0,fine.unstable)
        val distance = coarse.probabilities!!.zip(fine.probabilities!!).sumOf { (a,b) -> abs(a-b) } / 2
        println("Step sensitivity 720 Hz ${coarse.settled}, 1440 Hz ${fine.settled}, total variation $distance")
        assertTrue(distance in 0.0..1.0)
        assertEquals(DiceSimulation.run(still).settled, DiceSimulation.run(still.copy(hz = 1440)).settled)
        assertFails { c.copy(hz = 100) }
    }

    @Test fun stationaryEnsembleAndMassScaling() {
        val a = DiceSimulation.run(still)
        assertEquals(32,a.settled.first())
        assertEquals(1, a.leader)
        val b = DiceSimulation.run(still.copy(massG = 10))
        assertEquals(a.settled,b.settled)
        assertEquals(2*a.meanPeakEnergyMj,b.meanPeakEnergyMj,1e-7)
        assertTrue(a.copy(settled = listOf(25,0,0,0,0,0)).withheld)
        assertNull(a.copy(settled = listOf(16,16,0,0,0,0)).leader)
    }

    @Test fun noPostRevealChangesAndCorrectScores() {
        val u = DiceTrial.score(DiceTrial.uniform,4)
        assertEquals(5.0/6,u.brier,1e-10)
        assertEquals(ln(6.0),u.logLoss,1e-10)
        val t = DiceSimulation.run(still)
        val locked = DiceTrial(t,1)
        assertNull(locked.score)
        assertFails { locked.reveal(0,5) }
        assertFails { locked.reveal(2,0) }
        val revealed = locked.reveal(1,3)
        assertFails { revealed.reveal(4,10) }
        assertEquals(locked.forecast,revealed.forecast)
        assertTrue(revealed.score!!.brier < u.brier)
        assertEquals(0, DiceStats.of(listOf(revealed)).measured)
        assertTrue(revealed.toCsv().trimEnd().lines().all { it.split(',').size == 11 })
        val insufficient = locked.copy(forecast = t.copy(settled = List(6){0})).reveal(3,4)
        assertNull(insufficient.score)
        assertNull(insufficient.forecast.probabilities)
    }

    @Test fun calibratedCupPathAndInvalidEvidence() {
        val s = List(41) { i -> Observation(25_000_000L*i,Point(30.0 + min(i,20),80.0),.98) }
        val track = Track(s,400,200,"Synthetic",Calibration(Point(0.0,0.0),Point(100.0,0.0),.1),
            "Stopped by user",SavedForecast(Motion.fit(s) as Estimate.Forecast))
        val path = CupPath.measured(track)
        assertEquals(.02,path.distance,1e-10)
        assertEquals(1.0,path.duration,1e-10)
        assertFails { CupPath.measured(track.copy(calibration = null)) }
        assertFails { CupPath.measured(track.copy(forecast = null)) }
        assertFails { CupPath.measured(track.copy(termination = "Lost")) }
        assertFails { config.copy(count = 999) }
        assertFails { config.copy(friction = Double.NaN) }
        val forecast = DiceSimulation.run(config.copy(path = path))
        val pending = DiceTrial(forecast, 1)
        val done = pending.reveal(1,2)
        val report = DiceStats.of(listOf(pending,done))
        assertEquals(1,report.pending)
        assertEquals(1,report.scored)
        assertEquals(done.score,report.mean)
    }
}
