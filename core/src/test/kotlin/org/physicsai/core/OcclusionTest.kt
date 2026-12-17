package org.physicsai.core

import kotlin.test.*
import java.nio.ByteBuffer
import kotlin.random.Random

class OcclusionTest {
    private val example = GapExperiments.synthetic(GapExperiments.Example.STRAIGHT, 600)
    private fun run(input: GapInput = example.input) = assertIs<GapResult.Prediction>(Occlusion.predict(input))

    @Test fun priorsHaveFourModesGrowAndDoNotClaimUniqueLocations() {
        val prior = run()
        assertEquals(13, prior.history.size)
        assertTrue(prior.end.radius90 > 5 * prior.history.first().radius90)
        assertEquals(List(4) { 100 }, PathMode.entries.map { m -> prior.end.particles.count { it.mode == m } })
        assertEquals(352.0, prior.end.centers.first().x, 4.0)
        assertTrue(prior.end.centers[2].y < 135)
        assertTrue(prior.end.centers[3].y > 225)
        assertNotNull(prior.end.reason)
        assertNull(prior.study(null,null).summary.location)
        assertNull(run(example.input.copy(durationNs = 100_000_000)).end.reason)
    }

    @Test fun eachReturnUpdatesOnlyThePosterior() {
        val prior = run()
        for ((kind, expected) in listOf(GapExperiments.Example.STRAIGHT to PathMode.COAST,
            GapExperiments.Example.TURN to PathMode.TURN_UP, GapExperiments.Example.SLOWING to PathMode.BRAKE)) {
            val exp = GapExperiments.synthetic(kind, 600)
            assertEquals(prior.input, exp.input)
            val obs = exp.heldOut!!
            val result = Occlusion.update(prior, obs)
            assertNull(result.issue)
            val weights = assertNotNull(result.weights)
            assertEquals(1.0, weights.sum(), 1e-10)
            assertTrue(weights[expected.ordinal] > .9)
            assertEquals(400, result.posterior.size)
            assertTrue(result.posterior.count { it.mode == expected } >= 350)
            assertEquals(.85, result.continuation!!.seconds, 1e-9)
            val record = Record("Synthetic gap", "", 1, gap = prior.study(obs, result))
            val read = Record.read(record.encode())
            assertEquals(record, read)
            val replay = run(read.gap!!.input)
            assertEquals(prior.end, replay.end)
            assertEquals(result, Occlusion.update(replay, read.gap.returned!!))
        }
    }

    @Test fun insufficientEvidenceAndUnsupportedReturnsAbstain() {
        val i = example.input
        val short = i.visible.take(3)
        val late = i.visible.dropLast(1) + i.visible.last().copy(ns = 2_000_000_000L)
        val weak = i.visible.dropLast(1) + i.visible.last().copy(correlation = .1)
        for (prefix in listOf(short, late, weak)) {
            assertIs<GapResult.Unavailable>(Occlusion.predict(i.copy(visible = prefix)))
        }
        assertIs<GapResult.Unavailable>(Occlusion.predict(i.copy(model = "newer/2")))
        val prior = run()
        val obs = example.heldOut!!
        for (bad in listOf(obs.copy(ns = obs.ns + 1), obs.copy(correlation = .3),
            obs.copy(position = Point(639.0, 359.0)), obs.copy(position = Point(Double.NaN, 10.0)))) {
            val result = Occlusion.update(prior, bad)
            assertNotNull(result.issue)
            assertNull(result.weights)
            assertTrue(result.posterior.isEmpty())
        }
        assertFails { i.copy(count = 100000) }
        assertFails { i.copy(durationNs = 1_500_000_001) }
        assertFails { i.copy(sigmaPx = 0.0) }
        assertFails { Occlusion.predict(i) { error("cancel") } }
    }

    @Test fun stationaryReturnDoesNotIdentifyAMotionMode() {
        val input = example.input.copy(visible = example.input.visible.map { it.copy(position = Point(220.0, 180.0)) })
        val prior = run(input)
        val result = Occlusion.update(prior, example.heldOut!!.copy(position = Point(220.0, 180.0)))
        assertTrue(result.weights!!.all { it in .05.. .70 })
        assertTrue(result.posterior.map { it.mode }.distinct().size > 1)
    }

    @Test fun recordedPrefixDoesNotLeakLaterCoordinatesOrSensors() {
        val visible = example.input.visible.map { it.copy(phone = PhoneSample(it.ns, 1f,2f,3f,3)) }
        fun exp(x: Double): GapExperiment {
            val after = List(12) { Observation(650_000_000L + 50_000_000L * it, Point(x, 0.0), .9) }
            val track = Track(visible + after, 640, 360, "Synthetic", null, "Stopped", null, phoneSync = true)
            return GapExperiments.recorded(track, 12, 600)
        }
        val a = exp(15.0)
        val b = exp(630.0)
        assertEquals(a.input, b.input)
        assertNotEquals(a.heldOut, b.heldOut)
        assertEquals(run(a.input).end, run(b.input).end)
        assertTrue(a.input.visible.none { it.phone != null || it.gyro != null })
    }

    @Test fun boundariesSeedsAndSampleBudgets() {
        val narrow = example.input.copy(width = 230)
        assertTrue(run(narrow).end.inView < .1)
        assertNotNull(run(narrow).end.reason)
        for (count in listOf(200,400,800)) {
            val i = narrow.copy(walls = true, count = count, durationNs = 1_500_000_000)
            val r = run(i)
            assertEquals(count, r.end.particles.size)
            assertTrue(r.history.all { it.inView == 1.0 })
            assertEquals(r.end, run(i).end)
            assertNotEquals(r.end, run(i.copy(seed = 19)).end)
        }
    }

    @Test fun pathCsvHasNoReturnedPointsAndBlanksWithheldEstimates() {
        val prior = run()
        val csv = buildString { prior.writeGapCsv(this) }.trimEnd().lines()
        assertEquals(14, csv.size)
        assertTrue(csv.all { it.split(',').size == 13 })
        assertTrue(csv[1].split(',')[3].isNotEmpty())
        assertEquals(listOf("", ""), csv.last().split(',').slice(3..4))
        assertFalse(csv.first().contains("return"))
    }

    @Test fun independentAccelerationSweepMeasuresSupportAndAbstention() {
        // Synthetic challenge outside the model families. No acceleration enters the fit.
        for (gapMs in listOf(200, 600, 1000)) {
            var covered = 0
            var withheld = 0
            var rejected = 0
            var count = 0
            for (speed in listOf(100.0, 160.0, 220.0)) for (seed in 0..4) {
                val rng = Random(seed)
                val prefix = List(13) { k ->
                    val t = (k - 12) * .05
                    Observation(k * 50_000_000L, Point(220 + speed*t + rng.nextDouble(-1.0, 1.0),
                        180 + rng.nextDouble(-1.0, 1.0)), .98)
                }
                val input = example.input.copy(visible = prefix, seed = seed, durationNs = gapMs * 1_000_000L)
                val prediction = run(input)
                val prior = prediction.end
                for (ay in listOf(-280.0, -140.0, 0.0, 140.0, 280.0)) {
                    val t = input.seconds
                    val truth = Point(220 + speed*t, 180 + .5 * ay * t * t)
                    val obs = Observation(prefix.last().ns + input.durationNs, truth, .98)
                    if (truth.distance(prior.center) <= prior.radius90) covered++
                    if (prior.reason != null) withheld++
                    val update = Occlusion.update(prediction, obs)
                    if (update.issue != null) {
                        assertNull(update.weights)
                        rejected++
                    } else {
                        assertEquals(1.0, update.weights!!.sum(), 1e-10)
                        assertTrue(update.effectiveCount!! >= 5.0)
                    }
                    count++
                }
            }
            assertEquals(75, count)
            println("Gap ${gapMs}ms of $count synthetic cases, inside radius $covered, center withheld $withheld, return rejected $rejected")
            if (gapMs == 1000) {
                assertTrue(rejected > 0)
                assertTrue(withheld > 0)
                assertTrue(covered < count)
            }
        }
    }

    @Test fun duplicatedCameraPatternsRejectReassociation() {
        val t = Tracker()
        fun image(vararg centers: Int): Luma {
            val data = ByteBuffer.allocate(128 * 60)
            for (cx in centers) {
                val random = Random(87)
                for (y in 20..36) for (x in cx-8..cx+8) data.put(y*128+x, random.nextInt(255).toByte())
            }
            return Luma(128,60,128,data)
        }
        val centers = listOf(Point(40.0,28.0),Point(90.0,28.0))
        assertNotNull(t.select(image(30),30,28))
        assertNull(t.next(image()))
        assertNull(t.candidate(image(40,90),centers))
        assertEquals(90, t.candidate(image(90),centers)?.x)
        assertNull(t.next(image(90)))
    }
}
