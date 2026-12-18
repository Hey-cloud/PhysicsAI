package org.physicsai.lab.device

import android.graphics.Matrix
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.physicsai.core.*

internal data class LensState(val id: String,val zoom: Double)

internal data class MarkerFeed(
    val stream: CameraStream?=null, val message: String="Opening rear camera…",
    val lastFrame: Long=0, val views: Int=0, val busy: Boolean=false,
    val profile: CameraProfile?=null, val target: Fiducial=Fiducial.LID, val table: Boolean=false,
    val frame: PoseFrame?=null, val rates: PoseRates?=null,val spread: PoseSpread?=null,
    val overlay: List<List<Point>> = emptyList(),val recording: Boolean=false,
    val count: Int=0,val accepted: Int=0,val verifyPx: Double?=null
)

/** Commands and frame analysis are serialized on the same CameraX worker. */
internal class PoseAnalysis(private val finish: (CameraStudy)->Unit): ImageAnalysis.Analyzer {
    val state=MutableStateFlow(MarkerFeed())
    private var feed: MarkerFeed
        get()=state.value
        set(value) { state.value=value }
    @Volatile var lensState: LensState?=null
    @Volatile private var sensorToView: Matrix?=null
    private val views=mutableListOf<List<Point>>()
    private val window=mutableListOf<PoseFrame>()
    private val samples=mutableListOf<PoseFrame>()
    private var anchor: Pose3?=null
    private var checking: CameraProfile?=null
    private var requested=false
    private var started=0L
    private var lastNs: Long?=null
    private var lastUi=0L
    private val detector by lazy { LidDetector() }

    override fun getTargetCoordinateSystem()=ImageAnalysis.COORDINATE_SYSTEM_VIEW_REFERENCED
    override fun updateTransform(matrix: Matrix?) { sensorToView=matrix?.let { Matrix(it) } }

    private fun streamOf(image: ImageProxy): CameraStream? {
        val (lens,zoom)=lensState ?: return null
        val crop=image.cropRect
        val values=FloatArray(9)
        image.imageInfo.sensorToBufferTransformMatrix.getValues(values)
        return CameraStream(lens,image.width,image.height,image.imageInfo.rotationDegrees,zoom.toDouble(),
            listOf(crop.left,crop.top,crop.right,crop.bottom),values.toList())
    }

    fun take(profile: CameraProfile?=null) {
        if (feed.profile!=null || requested || feed.stream==null) return
        if (profile!=null && profile.stream!=feed.stream) {
            feed=feed.copy(message="Profile mismatch. Check lens, zoom, orientation, crop and resolution.")
            return
        }
        checking=profile
        requested=true
        feed=feed.copy(busy=true,message="Checking the next frame…",overlay=emptyList())
    }

    fun undo() {
        if (feed.profile!=null || views.isEmpty() || feed.busy) return
        views.removeAt(views.lastIndex)
        feed=feed.copy(views=views.size,message="Removed latest view.",overlay=emptyList())
    }

    fun solve() {
        val stream=feed.stream ?: return
        if (views.size<Checker.REQUIRED || feed.busy || feed.profile!=null) return
        feed=feed.copy(busy=true,message="Fitting camera parameters…")
        try {
            val profile=Optics.fit(stream,views,System.currentTimeMillis())
            feed=feed.copy(profile=profile,busy=false,overlay=emptyList(),message="Calibration accepted.")
        } catch (e: RuntimeException) {
            val reason=e.message?.takeIf { it.startsWith("Add tilted") || it.startsWith("Move the board") }
            feed=feed.copy(busy=false,message=reason ?: "Fit rejected. Check focus and board flatness. Vary distance and tilt, then retry.")
        }
    }

    fun reset() {
        if (feed.recording) return
        anchor=null
        lastNs=null
        checking=null
        requested=false
        views.clear()
        window.clear()
        feed=MarkerFeed(stream=feed.stream,lastFrame=feed.lastFrame,message="Ready for a new calibration.")
    }

    fun mode(target: Fiducial,table: Boolean) {
        if (feed.recording || target==Fiducial.TABLE) return
        anchor=null
        window.clear()
        feed=feed.copy(target=target,table=table,frame=null,rates=null,overlay=emptyList(),message="Find the printed targets.")
    }

    fun start() {
        if (feed.profile==null || feed.frame?.lid==null || feed.recording ||
            SystemClock.elapsedRealtime()-feed.lastFrame>800) return
        samples.clear()
        window.clear()
        anchor=feed.frame?.reference?.pose
        started=System.currentTimeMillis()
        feed=feed.copy(recording=true,count=0,accepted=0,rates=null)
    }

    fun stop(reason: String="Stopped by user") {
        if (!feed.recording) return
        val profile=requireNotNull(feed.profile)
        val done=samples.toList()
        samples.clear()
        feed=feed.copy(recording=false,frame=null,rates=null,overlay=emptyList(),message=reason)
        if (done.isNotEmpty()) finish(CameraStudy(profile,CupCapture(feed.target,feed.table,started,done,reason),feed.verifyPx))
    }

    fun interrupt(reason: String="Camera paused. Recheck calibration.") {
        stop(reason)
        reset()
        feed=MarkerFeed(message=reason)
    }

    private fun capture(gray: Mat,stream: CameraStream,project: (List<Point>)->List<Point>) {
        val points=Optics.board(gray)
        val prior=checking
        val issue=Checker.issue(stream,if (prior==null) views else emptyList(),points)
        when {
            issue!=null -> feed=feed.copy(message=issue,busy=false,overlay=emptyList())
            prior!=null && !Checker.canRecheck(stream,points) ->
                feed=feed.copy(busy=false,message="Move closer and tilt the board. Keep the full grid visible.")
            prior!=null -> {
                val error=Optics.verify(prior,points)
                if (error in .0..1.5) {
                    views.clear()
                    feed=feed.copy(profile=prior,busy=false,views=0,verifyPx=error,
                        message="Profile rechecked.",overlay=emptyList())
                } else feed=feed.copy(message="Recheck failed. Use a clear angled view or recalibrate.",busy=false)
            }
            else -> {
                views+=points
                feed=feed.copy(views=views.size,busy=false,message="View ${views.size} accepted. Reposition the board.",
                    overlay=listOf(project(listOf(points[0],points[7],points[47],points[40]))))
            }
        }
        requested=false
        checking=null
    }

    private fun track(gray: Mat,ns: Long,profile: CameraProfile,project: (List<Point>)->List<Point>) {
        val markers=detector.detect(gray)
        val table=feed.table
        val frame=detector.estimate(ns,profile,markers,feed.target,table,anchor,window.lastOrNull())
        if (table && anchor==null) anchor=frame.reference?.pose
        if (frame.loss!=null) window.clear()
        else {
            window+=frame
            while (window.size>32 || ns-window.first().ns>400_000_000L) window.removeAt(0)
        }
        if (feed.recording) samples+=frame
        val now=SystemClock.elapsedRealtime()
        if (now-lastUi>=75 || feed.frame?.loss!=frame.loss || feed.frame==null) {
            val outlines=(feed.target.ids+if (table) listOf(1) else emptyList()).mapNotNull { markers[it]?.let(project) }
            feed=feed.copy(frame=frame,spread=PoseSensitivity.estimate(profile,feed.target,frame),
                overlay=outlines,message=frame.loss?.label ?: "Lid pose estimated",
                rates=PoseMotion.estimate(window),count=samples.size,accepted=samples.count { it.lid!=null },lastFrame=now)
            lastUi=now
        }
        if (feed.recording && (samples.size>=CupCapture.LIMIT || ns-samples.first().ns>=20_000_000_000L))
            stop("Recording limit reached")
    }

    override fun analyze(image: ImageProxy) {
        try {
            val stream=streamOf(image) ?: return
            val now=SystemClock.elapsedRealtime()
            if (feed.stream!=null && feed.stream!=stream) {
                interrupt("Camera geometry changed. Recheck or recalibrate.")
            }
            val ns=image.imageInfo.timestamp
            if (ns<0 || lastNs?.let { ns<=it }==true) {
                interrupt("Invalid camera clock. Reopen the camera.")
                return
            }
            lastNs=ns
            if (feed.stream==null) {
                feed=feed.copy(stream=stream,lastFrame=now,message=if (feed.lastFrame==0L && feed.message.startsWith("Opening"))
                    "Show the complete checkerboard." else feed.message)
            }
            if (!requested && feed.profile==null) {
                if (now-feed.lastFrame>300) feed=feed.copy(lastFrame=now,overlay=emptyList())
                return
            }
            if (!Vision.available) {
                interrupt("Vision library unavailable on this device.")
                return
            }
            val inverse=Matrix()
            val view=sensorToView
            val mapping=if (view!=null && image.imageInfo.sensorToBufferTransformMatrix.invert(inverse))
                Matrix().apply { setConcat(view,inverse) } else null
            fun project(points: List<Point>): List<Point> {
                if (mapping==null) return emptyList()
                return points.map {
                    val xy=floatArrayOf(it.x.toFloat(),it.y.toFloat())
                    mapping.mapPoints(xy)
                    Point(xy[0].toDouble(),xy[1].toDouble())
                }
            }
            val plane=image.planes.first()
            require(plane.pixelStride==1 && plane.buffer.isDirect)
            val bytes=plane.buffer.slice()
            require(plane.rowStride>=stream.width && bytes.remaining()>=(stream.height-1L)*plane.rowStride+stream.width)
            val gray=Mat(stream.height,stream.width,CvType.CV_8UC1,bytes,plane.rowStride.toLong())
            try {
                if (requested) capture(gray,stream,::project)
                else track(gray,ns,requireNotNull(feed.profile),::project)
            } finally { gray.release() }
        } catch (_: RuntimeException) {
            if (requested) {
                requested=false
                checking=null
                feed=feed.copy(busy=false,message="Could not read this checkerboard. Hold it flat and retry.")
            } else interrupt("Frame analysis failed. Reopen the camera.")
        } finally { image.close() }
    }
}
