package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class TrackAnalysisTest {
    private val scale = Calibration(Point(0.0,0.0),Point(100.0,0.0),1.0)
    private fun fixture(n: Int, path: (Double) -> Point): Track {
        val s = List(n) { i ->
            val ns = i*25_000_000L
            Observation(ns,path(ns*1e-9),.98)
        }
        return Track(s,1200,900,"Synthetic",scale,"Stopped by user",null)
    }

    @Test fun sideViewFlightWithJitterAndReversedSelection() {
        val t = fixture(33) { Point(30+600*it+.2*sin(60*it),300-400*it+490.5*it*it) }
        val q = TrackAnalysis.flight(t,32,0)
        assertEquals(6.0,q.vx,.002)
        assertEquals(4.0,q.vy,1e-8)
        assertEquals(sqrt(52.0),q.speed,.002)
        assertEquals(4.0-.2*9.81,TrackAnalysis.flight(t,8,30).vy,1e-8)
        assertTrue(q.rmsPx < .25)
        assertFails { TrackAnalysis.flight(t.copy(calibration = null),0,32) }
        assertFails { TrackAnalysis.flight(t,0,4) }
    }

    @Test fun rejectStraightPathGapsAndOutlier() {
        val t = fixture(40) { Point(40+it*100,200.0) }
        assertFails { TrackAnalysis.flight(t,0,39) }
        val gap = t.copy(samples = t.samples.take(15) + t.samples.drop(21))
        assertFails { TrackAnalysis.flight(gap,0,30) }
        val warped = fixture(31) { Point(22.0,50+490.5*it*it+if (it == .5) 45 else 0) }
        assertFails { TrackAnalysis.flight(warped,0,30) }
    }

    @Test fun fadingOscillationAndFixedAmplitude() {
        val t = fixture(241) { Point(200+80*exp(-.2*it)*sin(2*PI*it),300+40*cos(3*PI*it)) }
        val x = TrackAnalysis.cycles(t,0,240,true)
        assertEquals(1.0,x.period,.01)
        assertEquals(.2,x.decay!!,.005)
        val y = TrackAnalysis.cycles(t,240,0,false)
        assertEquals(1.5,y.frequency,.015)
        assertNull(y.decay)
        assertFails { TrackAnalysis.cycles(t,0,19,true) }
        assertFails { TrackAnalysis.cycles(t,0,40,true) }
    }

    @Test fun noisyStationaryAndAliasedMotionAreWithheld() {
        val t = fixture(101) { Point(50+3*cos(14*it),150+100*sin(2*PI*8*it)) }
        assertFails { TrackAnalysis.cycles(t,0,100,true) }
        assertFails { TrackAnalysis.cycles(t,0,100,false) }
        assertFails { TrackAnalysis.turn(t,0,100) }
    }

    @Test fun angleCrossingsAndDirectionReversal() {
        val t = fixture(101) { Point(200.0,200.0) }
        val marks = t.samples.mapIndexed { i,p ->
            val angle = 3.0 + (50-abs(i-50))*.15
            p.copy(position = Point(200+80*cos(angle),200-80*sin(angle)))
        }
        val paired = t.copy(marks = marks)
        val turn = TrackAnalysis.turn(paired,0,100)
        assertEquals(.0,turn.net,1e-9)
        assertEquals(15.0,turn.travel,1e-9)
        assertEquals(-6.0,TrackAnalysis.turn(paired,100,50).speed,1e-8)
    }
}
