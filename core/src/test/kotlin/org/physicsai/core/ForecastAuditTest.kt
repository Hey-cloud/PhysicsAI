package org.physicsai.core

import kotlin.test.*
import kotlin.math.*

class ForecastAuditTest {
    private fun track(n: Int = 201): Track {
        val s = List(n) { i -> Observation(i*40_000_000L,Point(40.0+min(i,100)*.3,80.0),.95) }
        return Track(s,200,200,"Synthetic",Calibration(Point(0.0,0.0),Point(100.0,0.0),.1,1.0,.001),
            "Stopped by user",SavedForecast(Motion.fit(s) as Estimate.Forecast),captureStartMs=10)
    }

    @Test fun longRecordingAndProvenanceRoundTrip() {
        val t = track()
        val p = CupPath.measured(t)
        assertEquals(8.0,p.duration,1e-9)
        assertEquals(.04,p.worstGap,1e-9)
        assertEquals(15.0,CupPath.measured(track(376)).duration)
        assertFails { CupPath.measured(track(377)) }
        val c = DiceConfig(p,DiePose(),count=32)
        assertEquals(DiceSimulation.EXTENDED,c.model)
        val progress = mutableListOf<Float>()
        val f = DiceSimulation.run(c,progress={ progress.add(it) }).copy(
            observation=DiceObservation.from(t),generatedMs=8500)
        assertEquals(1f,progress.last())
        assertTrue(progress.zipWithNext().all { (a,b) -> a<b })
        assertEquals(101,f.samples.size)
        assertEquals(32,f.resolved)
        assertEquals(f.settled,DiceSimulation.run(c).settled)
        assertEquals(8.0,TrialFeatures.from(f).duration,1e-9)
        val r = Record("Synthetic","",9000,dice=DiceTrial(f,9000))
        assertEquals(r,Record.read(r.encode()))
        assertFails { r.copy(schema=8) }
        assertFails { DiceTrial(f,8400) }
        assertFails { f.copy(observation=DiceObservation.from(track(200))) }
        assertNotEquals(f.observation!!.scaleId,DiceObservation.from(t.copy(widthPx=300)).scaleId)
    }

    @Test fun rejectBoundaryMotionImageDepartureAndGaps() {
        val t = track()
        fun move(i: Int,x: Double) = t.copy(samples=t.samples.mapIndexed { j,s ->
            if (i==j) s.copy(position=Point(x,80.0)) else s
        })
        // Last 120 ms are still, but a sample 160 ms before stop contradicts a full 150 ms hold.
        assertFails { CupPath.measured(move(196,80.0)) }
        assertFails { CupPath.measured(move(1,-1.0)) }
        assertFails { CupPath.measured(t.copy(samples=t.samples.filterIndexed { i,_ -> i !in 18..19 })) }
    }

    @Test fun allDrawsAccountedForIncludingUnsettledAndFailures() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),count=32)
        fun bin(n:Int) = listOf(n,0,0,0,0,0)
        val f = DiceForecast(c,bin(26),4,listOf(DieSample(.0,bin(32),null,null,null),
            DieSample(4.0,bin(28),null,null,null)),.0,.0,1)
        assertEquals(6,f.unresolved)
        assertEquals(2,f.unsettled)
        assertEquals(3,f.numericalFailures)
        assertEquals(32,f.resolved+f.unsettled+f.numericalFailures!!+f.containmentFailures!!)
        assertEquals(.8125..1.0,f.missingRange(1))
        assertEquals(.0.. .1875,f.missingRange(2))
        assertEquals(.87127,f.samplingInterval(1)!!.start,.0001)
        assertNull(f.copy(settled=bin(25)).samplingInterval(1))
        assertFails { f.copy(unstable=3) }
        assertFails { f.copy(containmentFailures=5) }
        assertFails { f.copy(samples=f.samples.reversed()) }
        assertFails { f.copy(samples=f.samples+f.samples.last()) }
        assertFails { f.samples.first().copy(counts=List(6){Int.MAX_VALUE}) }
    }

    @Test fun extendedDrawsAreSeededAndLegacyRemainsReproducible() {
        val c = DiceConfig(CupPath.practice(80,4),DiePose(),count=256,friction=.15,frictionSpread=.05)
        val f = DiceSimulation.run(c)
        assertEquals(f,DiceSimulation.run(c))
        assertEquals(256,f.resolved+f.unresolved)
        assertEquals(256,f.samples.first().counts.sum())
        assertFails { c.copy(model=DiceSimulation.MODEL) }
        assertFails { c.copy(frictionSpread=.2) }
        val original = c.copy(count=32,frictionSpread=.0,model=DiceSimulation.MODEL)
        val baseline = DiceSimulation.run(original)
        val extended = DiceSimulation.run(original.copy(model=DiceSimulation.EXTENDED))
        assertEquals(baseline.samples,extended.samples)
        assertEquals(baseline.settled,extended.settled)
        assertNotEquals(extended.samples,DiceSimulation.run(original.copy(
            model=DiceSimulation.EXTENDED,frictionSpread=.05)).samples)
    }

    @Test fun pairedDiagnosticsDoNotMutateOrScoreAnOutcome() {
        val c = DiceConfig(CupPath.practice(0),DiePose(),count=32)
        val f = DiceSimulation.run(c)
        val trial = Record("Synthetic","",10,dice=DiceTrial(f,10).reveal(3,20))
        val bytes = trial.encode()
        val rate = DiceSensitivity.RATE.compare(f)
        assertEquals(1440,rate.alternative.config.hz)
        assertEquals(.0,rate.totalVariation)
        val budget = DiceSensitivity.BUDGET.compare(f)
        assertEquals(64,budget.alternative.config.count)
        assertEquals(c.seed,budget.alternative.config.seed)
        assertTrue(budget.totalVariation!! in .0..1.0)
        assertEquals(.4,DiceSensitivity.MATERIAL.alternative(c)!!.friction,1e-9)
        assertNull(DiceSensitivity.RATE.compare(f.copy(settled=List(6){0})).totalVariation)
        assertFails { DiceSensitivity.RATE.compare(f) { error("cancel") } }
        assertEquals(bytes,trial.encode())
    }

    @Test fun syntheticExchangeForDesktopSessionCheck() {
        val folder=java.io.File("build/reports/example/synthetic-field").apply { mkdirs() }
        val table=StringBuilder("attempt,session,split,device,apparatus,intensity,status,record\n")
        for (i in 1..2) {
            val time=i*20_000L
            val input=track().copy(captureStartMs=time)
            val config=DiceConfig(CupPath.measured(input),DiePose(),count=32,seed=i)
            val f=DiceSimulation.run(config).copy(observation=DiceObservation.from(input),generatedMs=time+8500)
            val lock=DiceTrial(f,time+9000).reveal(i,time+9500)
            val record=Record("Synthetic fixture","No physical trial",time+9000,dice=lock)
            assertEquals(record,Record.read(record.encode()))
            java.io.File(folder,"example$i.json").writeText(record.encode())
            val split=if (i==1) "train" else "test"
            table.append("a$i,s$i,$split,synthetic,fixture,low,lock,example$i.json\n")
        }
        table.append("a3,s2,test,synthetic,fixture,high,lost,\n")
        java.io.File(folder,"attempts.csv").writeText(table.toString())
    }

    @Test fun rankingTiesOnlyAbstainAtTheRelevantBoundary() {
        val a = listOf(.35,.35,.15,.05,.05,.05)
        val b = listOf(.4,.2,.2,.1,.05,.05)
        val report = ModelReport(listOf(PredictionScore(a,2),PredictionScore(a,3),PredictionScore(b,1),
            PredictionScore(DiceTrial.uniform,4)))
        assertEquals(Accuracy(1,2),report.topTwo)
        assertEquals(Accuracy(1,1),report.topOne)
        assertEquals(Accuracy(3,3),report.topThree)
    }
}
