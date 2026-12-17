package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class CupMotionTest {
    private val points = List(31) { Observation(it*30_000_000L, Point(100.0,100.0), .99) }
    private fun measured(angle: (Int) -> Double): Track {
        val marks = points.mapIndexed { i, p ->
            p.copy(position = Point(100 + 50*cos(angle(i)),100 - 50*sin(angle(i))))
        }
        return Track(points,200,200,"Synthetic",Calibration(Point(.0,.0), Point(100.0,.0),.05),
            "Stopped by user",SavedForecast(Motion.fit(points) as Estimate.Forecast), marks = marks)
    }

    @Test fun unwrapCrossingAndKeepPairedEvidence() {
        val track = measured { 3.05 + min(it,20) * .04 }
        val path = CupPath.measured(track)
        assertEquals(.8, path.points.last().yaw,1e-10)
        assertEquals(.8, path.turn,1e-10)
        assertEquals(.99, path.markMatch!!,1e-10)
        val r = Record("Synthetic rotation","",1,track)
        assertEquals(r,Record.read(r.encode()))
        assertFails { r.copy(schema = 4) }
        assertTrue(track.observationCsv().trimEnd().lines().all { it.split(',').size == 14 })
        assertEquals(0.0,CupPath.measured(track.copy(marks = emptyList())).turn)
    }

    @Test fun rejectDriftLossAliasingAndMotionAtEnd() {
        val t = measured { .0 }
        assertFails { t.copy(marks = t.marks.drop(1)) }
        assertFails { t.copy(marks = t.marks.reversed()) }
        assertFails { CupPath.measured(t.copy(camera = "Front")) }
        assertFails { CupPath.measured(measured { it * .03 }) }
        assertFails { CupPath.measured(measured { if (it == 1) .6 else .0 }) }
        val drift = t.marks.mapIndexed { i,m -> if (i == 3) m.copy(position = Point(170.0,100.0)) else m }
        assertFails { CupPath.measured(t.copy(marks = drift)) }
    }

    @Test fun translatingAndTurningBottomTransfersFrictionOnlyWhenAttached() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),baseFriction = .6)
        fun body(config: DiceConfig) = Cube(config, .0, .0, .0).apply {
            repeat(50) { advance(1.0/1440,.0,.0,.04,.0) }
        }
        assertTrue(body(c.copy(closed = true)).vx > .03)
        assertTrue(abs(body(c).vx) < .001)
        assertEquals(.0,body(c.copy(closed = true,baseFriction = .0)).vx,1e-8)
        val rotating = Cube(c.copy(closed = true,round = true), .0,.0,.0)
        repeat(60) { rotating.advance(1.0/1440,.0,.0,.0,.0,rate = 1.2) }
        assertTrue(rotating.wz > .8)
    }

    @Test fun rotatedSquareUsesWorldNormalsAndContainsCorners() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),friction = .0)
        val co = sqrt(.5)
        val cube = Cube(c, .032*co, .032*co, PI/4)
        cube.vx = co
        cube.vy = co
        assertTrue(cube.advance(1.0/1440,.0,.0,.0,.0,co,co))
        assertEquals(.032, co*(cube.x+cube.y),1e-9)
        assertTrue(cube.vx < 0 && cube.vy < 0)
        assertEquals(cube.vx,cube.vy,1e-9)
    }

    @Test fun verticalPracticeRequiresClosedVesselAndReproduces() {
        val p = CupPath.practice(40,4,2,45,55)
        assertTrue(p.maxLift > .05 && p.turn > .1)
        assertFails { DiceConfig(p,DiePose()) }
        val config = DiceConfig(p,DiePose(),count = 32,closed = true)
        val trial = DiceSimulation.run(config)
        assertTrue(trial.meanImpacts > 0)
        assertEquals(0,trial.unstable)
        assertTrue(trial.samples.all { it.zMm!! in 7.999..52.001 })
        assertEquals(trial,DiceSimulation.run(config))
        assertFails { config.copy(model = DiceSimulation.LEGACY) }
        assertFails { config.copy(baseFriction = -1.0) }
        assertFails { config.copy(baseRebound = Double.NaN) }
        assertFails { p.copy(source = "track",scale = .001, meanMatch = .95,markMatch = .93) }
    }

    @Test fun legacySavedLocksRemainReadable() {
        val old = DiceConfig(CupPath.practice(0),DiePose(),count = 32,model = DiceSimulation.LEGACY)
        val lock = DiceTrial(DiceSimulation.run(old),1)
        val r = Record("Old","",1,schema = 4,dice = lock)
        val before = r.encode().replace(",\"yaw\":0.0,\"lift\":0.0","")
            .replace(",\"closed\":false,\"baseFriction\":null,\"baseRebound\":null","")
            .replace(",\"markMatch\":null","")
        assertEquals(r,Record.read(before))
        assertEquals(1,Record.read(before).dice!!.reveal(1,2).result)
    }
}
