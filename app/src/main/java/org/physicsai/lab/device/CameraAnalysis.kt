package org.physicsai.lab.device

import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import org.physicsai.core.*
import kotlin.math.roundToInt

data class Viewport(val width: Int, val height: Int)
data class Feed(
    val message: String = "Preparing the camera…",
    val lastFrame: Long = 0,
    val path: List<Observation> = emptyList(),
    val estimate: Estimate? = null,
    val count: Int = 0,
    val frozen: Track? = null
)

/** Commands and analyze run on one executor. CameraX supplies the view transform separately. */
class CameraAnalysis(
    private val camera: String, private val viewport: Viewport,
    private val finished: (Track, Boolean) -> Unit = { _, _ -> }
) : ImageAnalysis.Analyzer {
    val state = MutableStateFlow(Feed())
    @Volatile private var sensorToView: Matrix? = null
    private var lastMapping: Matrix? = null
    private val tracker = Tracker()
    val sensorSync = SensorSync()
    val gyroSync = SensorSync()
    private var includePhone = false
    private var includeGyro = false
    private var saveOnStop = false
    private var keepFrames = false
    private val frames = mutableListOf<GrayFrame>()
    private var startedMs: Long? = null
    private val observations = mutableListOf<Observation>()
    private var selection: Point? = null
    private var calibration: Calibration? = null
    private var ended = false
    private var status = "Tap a textured point to start a track."
    private var lastPublished = 0L

    override fun getTargetCoordinateSystem() = ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED
    override fun updateTransform(matrix: Matrix?) { sensorToView = matrix?.let { Matrix(it) } }

    fun select(where: Point, scale: Calibration?, syncPhone: Boolean = false,
               syncGyro: Boolean = false, automaticSave: Boolean = false, captureFrames: Boolean = false) {
        if (observations.isNotEmpty() || ended) return
        selection = where
        calibration = scale
        includePhone = syncPhone
        includeGyro = syncGyro
        saveOnStop = automaticSave
        keepFrames = captureFrames
    }

    fun reset() {
        observations.clear()
        frames.clear()
        keepFrames = false
        ended = false
        selection = null
        calibration = null
        status = "Tap a textured point to start a track."
        state.value = Feed(status, state.value.lastFrame)
    }

    fun stop(reason: String = "Stopped by user", allowFit: Boolean = true) {
        selection = null
        if (ended) return
        if (observations.isEmpty()) {
            status = reason
            state.value = Feed(status, SystemClock.elapsedRealtime())
            return
        }
        ended = true
        val fit = if (allowFit) Motion.fit(observations) else Estimate.Withheld(reason)
        val record = Track(observations.toList(), viewport.width, viewport.height, camera, calibration,
            reason, (fit as? Estimate.Forecast)?.let { SavedForecast(it) }, phoneSync = includePhone,
            gyroSync = includeGyro, captureStartMs = startedMs, frames = frames.toList())
        state.value = Feed(reason, SystemClock.elapsedRealtime(), observations.takeLast(32), fit,
            observations.size, record)
        finished(record, saveOnStop)
    }

    fun interrupt() {
        selection = null
        if (observations.isNotEmpty()) stop("Observation interrupted.", false)
    }

    override fun analyze(image: ImageProxy) {
        try {
            if (ended) return
            val mapping = Matrix()
            val view = sensorToView
            val inverse = Matrix()
            if (view == null || !image.imageInfo.sensorToBufferTransformMatrix.invert(inverse)) {
                if (selection != null || observations.isNotEmpty()) stop("Preview coordinates unavailable.", false)
                return
            }
            mapping.setConcat(view, inverse)
            if (lastMapping != null && mapping != lastMapping && observations.isNotEmpty()) {
                stop("Preview geometry changed.", false)
                return
            }
            lastMapping = mapping
            val now = SystemClock.elapsedRealtime()
            val tap = selection
            if (tap == null && observations.isEmpty()) {
                if (now - lastPublished >= 350) {
                    state.value = Feed(status, now)
                    lastPublished = now
                }
                return
            }
            selection = null
            val ns = image.imageInfo.timestamp
            if (ns < 0) {
                stop("Invalid camera timestamp. Try another lens or device.", false)
                return
            }
            if (observations.isNotEmpty() && ns - observations.last().ns !in 1..Motion.GAP_NS) {
                stop("Frame timing interrupted.", false)
                return
            }
            val plane = image.planes.first()
            require(plane.pixelStride == 1)
            val luma = Luma(image.width, image.height, plane.rowStride, plane.buffer)
            val match = if (tap != null) {
                require(mapping.invert(inverse))
                val target = inverse.map(tap)
                tracker.select(luma, target.x.roundToInt(), target.y.roundToInt())
            } else tracker.next(luma)
            if (match == null) {
                if (observations.isEmpty()) {
                    status = "Select a clearer pattern away from the edge."
                    state.value = Feed(status, now)
                } else stop("Target lost or ambiguous. Track ended.", false)
                return
            }
            val pt = mapping.map(Point(match.x.toDouble(), match.y.toDouble()))
            if (!pt.finite || pt.x !in 0.0..viewport.width.toDouble() || pt.y !in 0.0..viewport.height.toDouble()) {
                stop("Target left the preview.", false)
                return
            }
            if (observations.isEmpty()) startedMs = System.currentTimeMillis()
            observations += Observation(ns, pt, match.score, sensorSync.nearest(ns, includePhone),
                gyroSync.nearest(ns, includeGyro))
            if (keepFrames && frames.size < GrayFrame.LIMIT) {
                val previous = frames.lastOrNull()
                if (previous == null || ns - observations[previous.sampleIndex].ns >= GrayFrame.PERIOD_NS) {
                    thumbnail(luma, mapping, viewport, observations.lastIndex)?.let { frames.add(it) }
                }
            }
            if (observations.size >= 600 || ns - observations.first().ns >= 15_000_000_000L) {
                stop("Recording limit reached.")
            } else if (tap != null || now - lastPublished >= 66) {
                val window = observations.takeLastWhile { ns - it.ns <= Motion.WINDOW_NS }
                state.value = Feed("Recording positions", now, observations.takeLast(32), Motion.fit(window),
                    observations.size)
                lastPublished = now
            }
        } catch (_: RuntimeException) {
            if (observations.isNotEmpty()) stop("Frame could not be analyzed.", false)
            else {
                status = "Frame unavailable. Try another camera."
                state.value = Feed(status)
            }
        } finally {
            image.close()
        }
    }
}

private fun Matrix.map(p: Point): Point {
    val v = floatArrayOf(p.x.toFloat(), p.y.toFloat())
    mapPoints(v)
    return Point(v[0].toDouble(), v[1].toDouble())
}

/** Sample pixel centers in preview orientation. No image buffer survives analyze(). */
private fun thumbnail(luma: Luma, mapping: Matrix, view: Viewport, index: Int): GrayFrame? {
    val inverse = Matrix()
    if (!mapping.invert(inverse)) return null
    val factor = GrayFrame.SIDE.toDouble() / maxOf(view.width, view.height)
    val w = (view.width * factor).roundToInt().coerceIn(1, GrayFrame.SIDE)
    val h = (view.height * factor).roundToInt().coerceIn(1, GrayFrame.SIDE)
    val pixels = ByteArray(w * h)
    val line = FloatArray(w * 2)
    for (row in 0 until h) {
        for (col in 0 until w) {
            line[col * 2] = (col + .5f) * view.width / w
            line[col * 2 + 1] = (row + .5f) * view.height / h
        }
        inverse.mapPoints(line)
        for (col in 0 until w) {
            val x = line[col * 2]
            val y = line[col * 2 + 1]
            if (!(x >= 0 && x < luma.width && y >= 0 && y < luma.height)) return null
            pixels[row * w + col] = luma[x.toInt(), y.toInt()].toByte()
        }
    }
    return GrayFrame.from(index, w, h, pixels)
}
