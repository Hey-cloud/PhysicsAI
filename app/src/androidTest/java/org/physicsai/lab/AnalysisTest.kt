package org.physicsai.lab

import android.graphics.Matrix
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import kotlin.random.Random
import org.junit.Assert.*
import org.junit.Test
import org.physicsai.core.*
import org.physicsai.lab.device.CameraAnalysis
import org.physicsai.lab.device.Viewport

/** Android matrix and analyzer integration with synthetic Y planes and clocks. */
class AnalysisTest {
    private var closed = 0

    private inline fun <reified T> fake(crossinline method: (String) -> Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader, arrayOf(T::class.java)) { _, m, _ ->
            method(m.name)
        } as T

    private fun image(time: Long, center: Int?, markY: Int? = null): ImageProxy {
        val bytes = ByteBuffer.allocate(128 * 80)
        val random = Random(835)
        if (center != null) for (y in 32..48) for (x in center - 8..center + 8)
            bytes.put(y * 128 + x, random.nextInt(10, 245).toByte())
        if (markY != null) for (y in markY-8..markY+8) for (x in 64..80)
            bytes.put(y * 128 + x, random.nextInt(10, 245).toByte())
        val plane = fake<ImageProxy.PlaneProxy> {
            when (it) {
                "getPixelStride" -> 1
                "getRowStride" -> 128
                "getBuffer" -> bytes
                else -> error(it)
            }
        }
        val info = fake<ImageInfo> {
            when (it) {
                "getSensorToBufferTransformMatrix" -> Matrix().apply { setScale(.5f, .5f) }
                "getTimestamp" -> time
                else -> error(it)
            }
        }
        return fake<ImageProxy> {
            when (it) {
                "getWidth" -> 128
                "getHeight" -> 80
                "getImageInfo" -> info
                "getPlanes" -> arrayOf(plane)
                "close" -> { closed++; null }
                else -> error(it)
            }
        }
    }

    private fun analyzer() = CameraAnalysis("Synthetic", Viewport(256, 160)).apply {
        updateTransform(Matrix())
        select(Point(64.0, 80.0), null, true)
    }

    @Test fun pairedMarkerRotationAndLossCloseEveryFrame() {
        for (lost in listOf(false,true)) {
            val a = CameraAnalysis("Synthetic",Viewport(256,160))
            a.updateTransform(Matrix())
            val scale = Calibration(Point(.0,.0),Point(100.0,.0),.05)
            a.select(Point(64.0,80.0),scale,searchOnLoss = true,headingMark = Point(144.0,80.0))
            repeat(15) { i -> a.analyze(image(i*40_000_000L,32,40-minOf(i,8))) }
            assertNotNull(a.state.value.headingMark)
            if (lost) a.analyze(image(600_000_000L,32)) else a.stop()
            val t = requireNotNull(a.state.value.frozen)
            assertFalse(t.searchEnabled)
            assertEquals(15,t.marks.size)
            assertEquals(t.samples.map { it.ns },t.marks.map { it.ns })
            if (lost) {
                assertNull(t.forecast)
                assertTrue(runCatching { CupPath.measured(t) }.isFailure)
            } else assertEquals(kotlin.math.atan(.2),CupPath.measured(t).turn,1e-6)
        }
        assertEquals(31,closed)
    }

    @Test fun stationaryAndMovingTracksYieldMappedForecasts() {
        for (delta in listOf(0, 2)) {
            val a = analyzer()
            repeat(10) { i ->
                val ns = 1_000_000_000L + i * 50_000_000L
                a.sensorSync.add(PhoneSample(ns - 5_000_000, 0f, 0f, 9.81f, 3))
                a.analyze(image(ns, 32 + delta * i))
            }
            a.stop()
            val track = requireNotNull(a.state.value.frozen)
            assertEquals(10, track.samples.size)
            assertEquals(10, track.samples.count { it.phone != null })
            val result = requireNotNull(track.forecast)
            assertEquals(delta * 40.0, result.vx, 1e-6)
            assertEquals(64.0 + delta * 28, result.at.x, 1e-6)
            assertEquals(80.0, result.at.y, 1e-6)
            val entry = Record("Synthetic", "", 1, track)
            assertEquals(entry, Record.read(entry.encode()))
        }
        assertEquals(20, closed)
    }

    @Test fun guidedMotionIsOptInAndStoredWithTimingAndQuality() {
        val a=CameraAnalysis("Synthetic",Viewport(256,160))
        a.updateTransform(Matrix())
        a.select(Point(64.0,80.0),null,guided=true)
        a.analyze(image(0,32))
        a.analyze(image(40_000_000,46))
        a.analyze(image(80_000_000,68))
        a.stop()
        val t=requireNotNull(a.state.value.frozen)
        assertEquals(3,closed)
        assertEquals(3,t.samples.size)
        assertEquals(GuidedTracker.ID,t.tracker)
        assertEquals(Point(136.0,80.0),t.samples.last().position)
        assertTrue(t.samples.all { it.quality!=null })
        assertTrue(t.frames.isEmpty())
        assertEquals(t,Record.read(Record("Synthetic","",1,t).encode()).track)
    }

    @Test fun lossSuppressesForecastAndEveryFrameCloses() {
        val a = analyzer()
        repeat(6) { a.analyze(image(50_000_000L * it, 32)) }
        a.analyze(image(300_000_000L, null))
        val track = requireNotNull(a.state.value.frozen)
        assertEquals(6, track.samples.size)
        assertNull(track.forecast)
        assertTrue(a.state.value.estimate is Estimate.Withheld)
        assertEquals(7, closed)
    }

    private fun searching() = CameraAnalysis("Synthetic", Viewport(256, 160)).apply {
        updateTransform(Matrix())
        select(Point(64.0, 80.0), null, searchOnLoss = true)
        repeat(9) { i -> analyze(image(i * 50_000_000L, 32 + 2 * i)) }
        repeat(6) { i -> analyze(image((i + 9) * 50_000_000L, null)) }
    }

    @Test fun candidateAfterGapNeedsTwoFramesAndDoesNotFillMissingSamples() {
        val a = searching()
        assertTrue(a.state.value.estimate is Estimate.Withheld)
        assertEquals(4, a.state.value.searchCenters.size)
        assertEquals(120.0, a.state.value.searchCenters.first().x, 1e-6)
        a.analyze(image(750_000_000L, 62))
        assertNull(a.state.value.frozen)
        a.analyze(image(800_000_000L, 64))
        val result = requireNotNull(a.state.value.frozen)
        assertEquals(9, result.samples.size)
        assertNull(result.forecast)
        val experiment = GapExperiments.recorded(result, 8, 600)
        assertEquals(400_000_000L, experiment.input.durationNs)
        assertEquals(128.0, requireNotNull(experiment.heldOut).position.x, 1e-6)
        assertEquals(EvidenceSource.SEARCH, experiment.input.source)
        val prior = Occlusion.predict(experiment.input) as GapResult.Prediction
        assertNull(Occlusion.update(prior, experiment.heldOut!!).issue)
        val r = Record("Synthetic return", "", 1, result)
        assertEquals(r, Record.read(r.encode()))
        assertEquals(17, closed)
    }

    @Test fun interruptedOrExpiredSearchCannotProduceForecastOrReturn() {
        val a = searching()
        a.analyze(image(750_000_000L, 62))
        a.stop()
        val stopped = requireNotNull(a.state.value.frozen)
        assertNull(stopped.forecast)
        assertNull(stopped.returnCandidate)
        val b = searching()
        for (i in 15..29) b.analyze(image(i * 50_000_000L, null))
        val expired = requireNotNull(b.state.value.frozen)
        assertTrue(expired.termination.contains("without"))
        assertNull(expired.returnCandidate)
        assertNull(expired.forecast)
    }

    @Test fun invalidInitialTimestampExplainsRejection() {
        val a = analyzer()
        a.analyze(image(-55L, 32))
        assertTrue(a.state.value.message.contains("timestamp"))
        assertEquals(0, a.state.value.count)
        assertNull(a.state.value.estimate)
        assertEquals(1, closed)
    }

    @Test fun optInPreviewFramesUseMappedPixelsAndCorrectSampleTimes() {
        val a = CameraAnalysis("Synthetic", Viewport(256, 160))
        a.updateTransform(Matrix())
        a.select(Point(64.0, 80.0), null, captureFrames = true)
        repeat(22) { a.analyze(image(50_000_000L * it, 32)) }
        a.interrupt()
        val track = requireNotNull(a.state.value.frozen)
        assertEquals(listOf(0, 10, 20), track.frames.map { it.sampleIndex })
        val frame = track.frames.first()
        assertEquals(128, frame.width)
        assertEquals(80, frame.height)
        assertTrue((frame.bytes()[40 * 128 + 32].toInt() and 255) >= 10)
        assertEquals(0.toByte(), frame.bytes()[40 * 128 + 8])
        assertNull(track.forecast)
        assertEquals(22, closed)
        a.reset()
        a.select(Point(64.0, 80.0), null)
        a.analyze(image(1_500_000_000L, 32))
        a.stop()
        assertTrue(requireNotNull(a.state.value.frozen).frames.isEmpty())
    }

    @Test fun recoveryIsOptInAndSnapshotsHaveIndependentSampleLists() {
        for (optIn in listOf(false,true)) {
            val checkpoints=mutableListOf<Track>()
            val a=CameraAnalysis("Synthetic",Viewport(256,160),checkpoint={ checkpoints.add(it) })
            a.updateTransform(Matrix())
            a.select(Point(64.0,80.0),null,recover=optIn)
            repeat(25) { a.analyze(image(it*50_000_000L,32)) }
            a.interrupt()
            a.reset()
            if (optIn) assertEquals(listOf(1,21,25),checkpoints.map { it.samples.size })
            else assertTrue(checkpoints.isEmpty())
        }
        assertEquals(50,closed)
    }
}
