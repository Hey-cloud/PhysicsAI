package org.physicsai.core

import kotlin.math.ln
import kotlin.test.*

class DiceComparisonTest {
    private val practice = CupPath.practice(0)
    private val path = practice.copy(source = "track", scale = .001, meanMatch = .98)
    private val config = DiceConfig(path, DiePose(), count = 32)
    private val counts = listOf(10, 18, 1, 1, 1, 1)
    private val forecast = DiceForecast(config, counts, 0, listOf(
        DieSample(0.0, listOf(32,0,0,0,0,0), .0,.0,8.0),
        DieSample(4.0, counts, .0,.0,8.0)
    ), .0, .0)
    private val target = 10L to DiceTrial(forecast, 100L).reveal(2, 120L)
    private val withheld = forecast.copy(settled = listOf(0,0,0,0,0,0))

    @Test fun practiceLateRevealsSameTimeAndBackdatedRowsAreNeverEvidence() {
        val demo = forecast.copy(config = config.copy(path = practice))
        val rows = listOf(
            1L to DiceTrial(demo, 1L).reveal(2, 2L),
            2L to DiceTrial(withheld, 3L).reveal(2, 100L),
            3L to DiceTrial(withheld, 5L).reveal(2, 101L),
            4L to DiceTrial(forecast, 6L),
            11L to DiceTrial(withheld, 7L).reveal(2, 8L),
            target
        )
        assertNull(DiceComparison.of(rows))
        assertNull(DiceComparison.of(emptyList()))
        assertNull(DiceComparison.of(listOf(target)))
        val previous = 5L to DiceTrial(withheld, 20L).reveal(1, 21L)
        val report = assertNotNull(DiceComparison.of(rows + previous))
        assertEquals(1, report.pairs)
        assertEquals(target.second.score, report.model)
        assertEquals(-ln(.5/4.0), report.frequency.logLoss, 1e-10)
        assertEquals(1, report.unique)
        assertEquals(1, report.modelHits)
        assertEquals(0, report.startingFaceHits)
    }

    @Test fun pairedLossesUsePreviousCountsAndExcludeTiesOnlyFromHitRates() {
        val first = 1L to DiceTrial(forecast,1L).reveal(2,2L)
        val tied = forecast.copy(settled = listOf(16,16,0,0,0,0))
        val third = 12L to DiceTrial(tied,130L).reveal(1,140L)
        val report = assertNotNull(DiceComparison.of(listOf(third,target,first)))
        assertEquals(report,DiceComparison.of(listOf(first,target,third)))
        assertEquals(2, report.pairs)
        assertEquals(1, report.unique)
        assertEquals((-ln(1.5/4.0)-ln(.5/5.0))/2,report.frequency.logLoss,1e-10)
        assertEquals((target.second.score!!.brier + third.second.score!!.brier)/2,report.model.brier,1e-10)
        val unchanged = 15L to DiceTrial(forecast,150L).reveal(1,155L)
        val carry = assertNotNull(DiceComparison.of(listOf(first,unchanged)))
        assertEquals(0,carry.modelHits)
        assertEquals(1,carry.startingFaceHits)
    }
}
