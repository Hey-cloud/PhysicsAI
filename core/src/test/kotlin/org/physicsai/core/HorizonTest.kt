package org.physicsai.core

import kotlin.test.*

class HorizonTest {
    private fun track(n: Int = 21, dt:Long=50_000_000, speed:Double=100.0): Track {
        val samples=List(n) { i ->
            Observation(i*dt,Point(10+speed*(i*dt*1e-9),1.0),.99)
        }
        return Track(samples,1000,100,"Synthetic",null,"Stopped",null)
    }

    @Test fun sameOriginsAndCorrectStationaryComparison() {
        val h=HorizonStudy.compare(track())
        assertEquals(7,h.matched)
        assertEquals(7,h.candidates)
        assertEquals(listOf(100,250,500),h.results.map { it.milliseconds })
        for(r in h.results) {
            assertEquals(.0,r.maePx,1e-8)
            assertEquals(r.milliseconds*.1,r.stationaryPx,1e-8)
            assertEquals(h.matched,r.wins)
        }
        assertTrue(HorizonStudy.compare(track(speed=0.0)).results.all { it.wins==0 })
    }

    @Test fun laterPositionCannotChangeEarlierPredictions() {
        val t=track(15)
        val changed=t.samples.toMutableList()
        changed[14]=changed.last().copy(position=Point(100.0,1.0))
        val study=HorizonStudy.compare(t.copy(samples=changed))
        assertEquals(1,study.matched)
        assertEquals(20.0,study.results.last().maePx,1e-8)
        assertEquals(.0,study.results[1].maePx,1e-8)
        assertTrue(HorizonStudy.compare(track(12)).results.isEmpty())
        assertTrue(HorizonStudy.compare(track(dt=100_000_000)).results.isEmpty())
    }

    @Test fun irregularSkewEvaluatesAtActualTime() {
        val h=HorizonStudy.compare(track(30,49_000_000))
        assertTrue(h.matched>0)
        assertEquals(490.0,h.results.last().averageDelayMs,1e-8)
        assertEquals(.0,h.results.last().rmsePx,1e-8)
    }
}
