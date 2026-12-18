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
    val frozen: Track? = null,
    val searchCenters: List<Point> = emptyList(),
    val headingMark: Point? = null,
    val firstNs: Long? = null,
    val qualityWarning: String? = null
)

/** Commands and analyze run on one executor. CameraX supplies the view transform separately. */
class CameraAnalysis(
    private val camera: String, private val viewport: Viewport,
    private val finished: (Track, Boolean) -> Unit = { _, _ -> },
    private val checkpoint: (Track) -> Unit = {}
) : ImageAnalysis.Analyzer {
    val state = MutableStateFlow(Feed())
    @Volatile private var sensorToView: Matrix? = null
    private var lastMapping: Matrix? = null
    private var tracker: PointTracker = Tracker()
    private val second = Tracker()
    private var markTap: Point? = null
    private val marks = mutableListOf<Observation>()
    val sensorSync = SensorSync()
    val gyroSync = SensorSync()
    private var includePhone = false
    private var includeGyro = false
    private var saveOnStop = false
    private var keepFrames = false
    private var recovery = false
    private var checkpointNs: Long? = null
    private var searchEnabled = false
    private var searchFit: Estimate.Forecast? = null
    private var lastSearchNs: Long? = null
    private var pendingMatch: Match? = null
    private var candidate: Observation? = null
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
               syncGyro: Boolean = false, automaticSave: Boolean = false, captureFrames: Boolean = false,
               searchOnLoss: Boolean = false, headingMark: Point? = null, guided: Boolean = false,
               recover: Boolean = false) {
        if (observations.isNotEmpty() || ended) return
        require(!guided || headingMark==null)
        tracker.clear()
        tracker=if (guided) GuidedTracker() else Tracker()
        selection = where
        calibration = scale
        includePhone = syncPhone
        includeGyro = syncGyro
        saveOnStop = automaticSave
        keepFrames = captureFrames
        recovery = recover
        checkpointNs = null
        markTap = headingMark
        searchEnabled = searchOnLoss && headingMark == null
    }

    fun reset() {
        tracker.clear()
        second.clear()
        observations.clear()
        marks.clear()
        markTap = null
        frames.clear()
        keepFrames = false
        recovery = false
        searchEnabled = false
        searchFit = null
        pendingMatch = null
        lastSearchNs = null
        candidate = null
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
        val fit = if (allowFit && searchFit == null) Motion.fit(observations) else Estimate.Withheld(reason)
        val record = Track(observations.toList(), viewport.width, viewport.height, camera, calibration,
            reason, (fit as? Estimate.Forecast)?.let { SavedForecast(it) }, phoneSync = includePhone,
            gyroSync = includeGyro, captureStartMs = startedMs, frames = frames.toList(),
            searchEnabled = searchEnabled, returnCandidate = candidate, marks = marks.toList(),
            tracker = if (marks.isEmpty()) tracker.id else "zncc17-pair/1")
        tracker.clear()
        second.clear()
        state.value = Feed(reason, SystemClock.elapsedRealtime(), observations.takeLast(32), fit,
            observations.size, record)
        if (recovery) checkpoint(record)
        finished(record, saveOnStop)
    }

    fun interrupt() {
        selection = null
        if (observations.isNotEmpty()) stop("Observation interrupted.", false)
    }

    private fun publishSearch(centers: List<Point>) {
        val message = "Point missing. Hollow orange rings mark possible paths."
        state.value = Feed(message, SystemClock.elapsedRealtime(), observations.takeLast(32),
            Estimate.Withheld(message), observations.size, searchCenters = centers)
    }

    private fun search(luma: Luma, mapping: Matrix, ns: Long, fit: Estimate.Forecast) {
        val last = observations.last()
        val elapsed = ns - last.ns
        if (elapsed > 1_000_000_000L || ns - observations.first().ns >= 15_000_000_000L) {
            stop("Search ended without a reliable return.", false)
            return
        }
        lastSearchNs = ns
        val inverse = Matrix()
        if (!mapping.invert(inverse)) {
            stop("Preview coordinates unavailable.", false)
            return
        }
        val centers = Occlusion.searchCenters(last.position, fit, elapsed * 1e-9)
        val found = tracker.candidate(luma, centers.map { inverse.map(it) })
        val previous = pendingMatch
        pendingMatch = found
        if (found != null && previous != null &&
            kotlin.math.abs(previous.x - found.x) <= 16 && kotlin.math.abs(previous.y - found.y) <= 16) {
            val point = mapping.map(Point(found.x.toDouble(), found.y.toDouble()))
            if (point.x in 0.0..viewport.width.toDouble() && point.y in 0.0..viewport.height.toDouble()) {
                candidate = Observation(ns, point, found.score)
                stop("Possible return found. Identity is unverified.", false)
                return
            }
        }
        publishSearch(centers)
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
            if (observations.isNotEmpty() && ns - (lastSearchNs ?: observations.last().ns) !in 1..Motion.GAP_NS) {
                stop("Frame timing interrupted.", false)
                return
            }
            val plane = image.planes.first()
            require(plane.pixelStride == 1)
            val luma = Luma(image.width, image.height, plane.rowStride, plane.buffer)
            searchFit?.let {
                search(luma, mapping, ns, it)
                return
            }
            val match = if (tap != null) {
                require(mapping.invert(inverse))
                val target = inverse.map(tap)
                tracker.start(luma, target.x.roundToInt(), target.y.roundToInt(),ns)
            } else tracker.follow(luma,ns)
            if (match == null) {
                if (observations.isEmpty()) {
                    status = "Select a clearer pattern away from the edge."
                    state.value = Feed(status, now)
                } else {
                    val fit = if (searchEnabled) Motion.fit(observations) as? Estimate.Forecast else null
                    if (fit == null || fit.speed > 2 * kotlin.math.hypot(viewport.width.toDouble(), viewport.height.toDouble())) {
                        stop("Target lost or ambiguous. Track ended.", false)
                    } else {
                        searchFit = fit
                        lastSearchNs = ns
                        val last = observations.last()
                        publishSearch(Occlusion.searchCenters(last.position, fit, (ns - last.ns) * 1e-9))
                    }
                }
                return
            }
            val pt = mapping.map(Point(match.x.toDouble(), match.y.toDouble()))
            if (!pt.finite || pt.x !in 0.0..viewport.width.toDouble() || pt.y !in 0.0..viewport.height.toDouble()) {
                stop("Target left the preview.", false)
                return
            }
            val secondTap = markTap
            if (secondTap != null) {
                val other = if (tap != null) {
                    val q = inverse.map(secondTap)
                    second.select(luma,q.x.roundToInt(),q.y.roundToInt())
                } else second.next(luma)
                val mark = other?.let { mapping.map(Point(it.x.toDouble(), it.y.toDouble())) }
                val initial = marks.firstOrNull()?.position?.distance(observations.first().position)
                if (other == null || mark == null || mark.x !in 0.0..viewport.width.toDouble() ||
                    mark.y !in 0.0..viewport.height.toDouble() || (initial == null && pt.distance(mark) < 36) ||
                    (initial != null && kotlin.math.abs(pt.distance(mark)/initial - 1) > .10)) {
                    stop(if (initial == null) "Choose two clear marks at least 36 preview pixels apart."
                        else "Second mark lost or spacing changed. Track ended.", false)
                    return
                }
                marks += Observation(ns,mark,other.score)
            }
            if (observations.isEmpty()) startedMs = System.currentTimeMillis()
            val quality=PatchQuality.read(luma,match)
            observations += Observation(ns, pt, match.score, sensorSync.nearest(ns, includePhone),
                gyroSync.nearest(ns, includeGyro),quality)
            if (recovery && (checkpointNs==null || ns-requireNotNull(checkpointNs)>=1_000_000_000L)) {
                checkpointNs=ns
                checkpoint(Track(observations.toList(),viewport.width,viewport.height,camera,calibration,
                    "Incomplete",null,tracker=if (marks.isEmpty()) tracker.id else "zncc17-pair/1",
                    phoneSync=includePhone,gyroSync=includeGyro,captureStartMs=startedMs,marks=marks.toList()))
            }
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
                    observations.size, headingMark = marks.lastOrNull()?.position,
                    firstNs=observations.first().ns,qualityWarning=quality.warning(requireNotNull(observations.first().quality)))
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
