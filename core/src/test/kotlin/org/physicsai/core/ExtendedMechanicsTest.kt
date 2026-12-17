package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class ExtendedMechanicsTest {
    private fun setup(kind: Mechanism,vararg edits: Pair<String,Double>) =
        MechanicsSetup(kind,kind.defaults()+edits)

    @Test fun drainingTankConservesVolumeAndJetRange() {
        val s = setup(Mechanism.TANK)
        val r = s.simulate()
        val first = s.flow(.8)
        assertEquals(32.0,first.litres,1e-10)
        assertEquals(2*sqrt(.8*.6),first.range,1e-10)
        assertEquals(.2,r.frames[300].position,1e-10)
        assertEquals(0.0,r.frames.last().position)
        val total = r.frames.zipWithNext().sumOf { (a,b) ->
            (s.flow(a.position).outflow + s.flow(b.position).outflow)*(b.at-a.at)*.5
        }
        assertEquals(first.litres,total,1e-8)
        val small = setup(Mechanism.TANK,"hole" to 5.0).simulate()
        assertEquals(4*r.frames.last().at,small.frames.last().at,1e-8)
    }

    @Test fun topSatisfiesTorqueBalanceEvenAtCriticalSpin() {
        val times = mutableListOf<Double>()
        for (factor in listOf(1.0,2.0,5.0)) {
            val s = setup(Mechanism.TOP,"multiple" to factor)
            val r = s.simulate()
            val f = r.frames.first()
            val w = f.speed!!
            val i = .1*.1+.04*.04/4
            assertEquals(.0,i*cos(Math.toRadians(25.0))*w*w - .04*.04*.5*f.spin!!*w + .981,1e-10)
            assertEquals(4*PI,r.frames.last().position,1e-10)
            assertEquals(f.energy,r.frames.last().energy)
            times += r.frames.last().at
        }
        assertTrue(times.zipWithNext().all { (a,b) -> b > a })
        assertFails { setup(Mechanism.TOP,"multiple" to .9) }
    }

    private fun track(center: (Int) -> Point): Track {
        val points = List(41) { Observation(it*25_000_000L,center(it),.98) }
        return Track(points,800,600,"Synthetic",Calibration(Point(.0,.0),Point(100.0,.0),.1),
            "Stopped by user", null)
    }

    @Test fun floatFlowPreservesSignAndRejectsDrift() {
        val t = track { Point(10.0,50.0+it) }
        val q = TrackAnalysis.level(t,40,0,500.0)
        assertEquals(-.04,q.change,1e-9)
        assertEquals(-2.0,q.netRate,1e-9)
        assertFails { TrackAnalysis.level(t.copy(calibration=null),0,40,100.0) }
        assertFails { TrackAnalysis.level(t,0,8,100.0) }
        val bad = track { Point(10.0+it,50.0+it) }
        assertFails { TrackAnalysis.level(bad,0,40,100.0) }
    }

    @Test fun wheelDistinguishesSlipUncertaintyAndRollingInEitherDirection() {
        fun motion(sign: Int,fraction: Double): TrackAnalysis.Wheel {
            val t = track { Point(300.0+it*4*sign,100.0) }
            val marks = t.samples.mapIndexed { i,p ->
                val angle = i*sign*.08*fraction
                p.copy(position=Point(p.position.x+50*cos(angle),100+50*sin(angle)))
            }
            return TrackAnalysis.wheel(t.copy(marks=marks),40,0)
        }
        for (d in listOf(-1,1)) {
            val q = motion(d,1.0)
            assertEquals(TrackAnalysis.ContactMode.ROLLING,q.mode)
            assertEquals(q.distance,q.rimTravel,1e-9)
            assertEquals(TrackAnalysis.ContactMode.UNCERTAIN,motion(d,.85).mode)
            assertEquals(TrackAnalysis.ContactMode.SLIPPING,motion(d,.4).mode)
        }
        assertFails { TrackAnalysis.wheel(track { Point(10.0+it,50.0) },0,40) }
    }

    @Test fun dropReturnsToStartingLevelOnlyForUpwardFlight() {
        val f = TrackAnalysis.Flight(3.0,4.905,.0,.25)
        assertEquals(1.0,f.returnTime!!)
        assertEquals(1.22625,f.rise,1e-9)
        assertNull(f.copy(vy = -2.0).returnTime)
    }

    @Test fun separatedTonesSurviveTrendRemovalButUnevenFramesAreRejected() {
        val s = List(160) { i ->
            val t = i/40.0
            Observation(i*25_000_000L,Point(100+6*t+30*sin(2*PI*t)+12*cos(6*PI*t),100.0),.95)
        }
        val t = Track(s,400,200,"Synthetic",null,"Stopped by user",null)
        val q = TrackAnalysis.spectrum(t,159,0,true)
        assertEquals(.25,q.resolution,1e-9)
        assertEquals(1.0,q.peaks.first().hz,1e-9)
        assertEquals(3.0,q.peaks[1].hz,1e-9)
        assertEquals(12.0,q.peaks[1].amplitudePx,.1)
        assertFails { TrackAnalysis.spectrum(t,0,159,false) }
        assertFails { TrackAnalysis.spectrum(t.copy(samples=s.filterIndexed { i,_ -> i != 52 }),0,158,true) }
    }
}
