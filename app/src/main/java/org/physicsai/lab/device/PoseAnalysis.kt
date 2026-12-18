package org.physicsai.lab.device

import android.graphics.Matrix
import android.graphics.Bitmap
import org.opencv.android.Utils
import android.os.SystemClock
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import kotlinx.coroutines.flow.MutableStateFlow
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.physicsai.core.*

internal data class LensState(val id: String,val zoom: Double)

internal data class FrozenLid(val bitmap: Bitmap,val mapping: Matrix)
internal data class MarkerFeed(
    val stream: CameraStream?=null, val message: String="Opening rear camera…",
    val lastFrame: Long=0, val views: Int=0, val busy: Boolean=false,
    val profile: CameraProfile?=null, val target: Fiducial=Fiducial.LID, val table: Boolean=false,
    val frame: PoseFrame?=null, val rates: PoseRates?=null,val spread: PoseSpread?=null,
    val overlay: List<List<Point>> = emptyList(),val recording: Boolean=false,
    val count: Int=0,val accepted: Int=0,val verifyPx: Double?=null,
    val seconds: Double=.0,val limit: Int=15,val skipCount: Int=0,
    val frozen: FrozenLid?=null,val taps: List<Point> = emptyList()
)

/** Commands and frame analysis are serialized on the same CameraX worker. */
internal class PoseAnalysis(private val draft: CaptureLog?=null,private val finish: (CameraStudy)->Unit): ImageAnalysis.Analyzer {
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
    private var kept=0
    private var slow=0
    private var backup=false
    private var autoStop=false
    private var moved=false
    private var stableFrom=0
    private val detector by lazy { LidDetector() }
    private var freezing=false
    private var frozenImage: Mat?=null
    private var texture: TextureTracker?=null
    private var patch: LidPatch?=null

    private fun releaseTexture() {
        freezing=false
        frozenImage?.release()
        frozenImage=null
        texture?.close()
        texture=null
        patch=null
    }

    fun freeze() {
        if (feed.recording || feed.profile==null || feed.target!=Fiducial.NATURAL) return
        mode(feed.target,feed.table)
        freezing=true
    }
    fun select(point: Point?) {
        if (feed.frozen==null) return
        if (point==null) feed=feed.copy(taps=feed.taps.dropLast(1))
        else if (feed.taps.size<4) feed=feed.copy(taps=feed.taps+point)
    }
    fun startTexture(width: Double,depth: Double) {
        val frozen=feed.frozen ?: return
        val gray=frozenImage ?: return
        val profile=feed.profile ?: return
        var candidate: TextureTracker?=null
        try {
            val inverse=Matrix()
            require(frozen.mapping.invert(inverse))
            val corners=feed.taps.map {
                val xy=floatArrayOf(it.x.toFloat(),it.y.toFloat())
                inverse.mapPoints(xy)
                Point(xy[0].toDouble(),xy[1].toDouble())
            }
            val shape=LidPatch(width,depth,corners)
            candidate=TextureTracker(shape,profile,detector)
            candidate.begin(gray)
            texture=candidate
            patch=shape
            frozenImage=null
            gray.release()
            feed=feed.copy(frozen=null,taps=emptyList(),message="Looking for the selected texture…")
        } catch (e: RuntimeException) {
            candidate?.close()
            feed=feed.copy(message=if (e is AmbiguousPose) "Ambiguous plane. Freeze from an oblique angle."
                else "Check corner order and size. Use a larger, sharp rectangle with detail in all four quarters.")
        }
    }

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
        releaseTexture()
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
        releaseTexture()
        anchor=null
        window.clear()
        feed=feed.copy(target=target,table=table,frame=null,rates=null,overlay=emptyList(),frozen=null,taps=emptyList(),
            message=if (target==Fiducial.NATURAL) "Hold the textured lid still and freeze a frame." else "Find the printed targets.")
    }

    fun start(limit: Int=15,recovery: Boolean=false,automatic: Boolean=false) {
        if (limit !in CupCapture.DURATIONS) return
        if (feed.profile==null || feed.frame?.lid==null || feed.recording ||
            SystemClock.elapsedRealtime()-feed.lastFrame>800) return
        samples.clear()
        window.clear()
        anchor=feed.frame?.reference?.pose
        started=System.currentTimeMillis()
        kept=0; slow=0; stableFrom=0; moved=false
        autoStop=automatic
        backup=recovery && draft!=null
        if (backup) try {
            draft?.begin(requireNotNull(feed.profile),feed.target,feed.table,started,feed.verifyPx,patch,limit)
        } catch (_: Exception) {
            runCatching { draft?.close() }
            feed=feed.copy(message="Recovery unavailable. Check space or turn off the recovery copy.")
            return
        }
        feed=feed.copy(recording=true,count=0,accepted=0,rates=null,seconds=.0,limit=limit,skipCount=0)
    }

    fun stop(reason: String="Stopped by user") {
        if (!feed.recording) return
        val profile=requireNotNull(feed.profile)
        val done=samples.toList()
        samples.clear()
        if (backup) runCatching { draft?.close() }
        backup=false
        feed=feed.copy(recording=false,frame=null,rates=null,overlay=emptyList(),message=reason)
        if (done.isNotEmpty()) finish(CameraStudy(profile,CupCapture(feed.target,feed.table,started,done,reason,
            model=if (patch==null) CupCapture.MODEL else LidPatch.MODEL,patch=patch,durationLimitSec=feed.limit),feed.verifyPx))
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
        val table=feed.table
        val natural=feed.target==Fiducial.NATURAL
        val markers=if (!natural || table) detector.detect(gray) else emptyMap()
        val frame=if (!natural) detector.estimate(ns,profile,markers,feed.target,table,anchor,window.lastOrNull())
        else try {
            val hit=requireNotNull(texture).follow(gray)
            detector.reference(ns,profile,markers,hit,table,anchor,window.lastOrNull())
        } catch (e: RuntimeException) {
            PoseFrame(ns,loss=if (e is AmbiguousPose) PoseLoss.AMBIGUOUS else PoseLoss.TEXTURE)
        }
        if (table && anchor==null) anchor=frame.reference?.pose
        if (frame.loss!=null) window.clear()
        else {
            window+=frame
            while (window.size>32 || ns-window.first().ns>400_000_000L) window.removeAt(0)
        }
        if (feed.recording) {
            if (samples.isNotEmpty() && ns-samples.last().ns>100_000_000L) slow++
            samples+=frame
            if (frame.lid!=null) kept++
            if (backup) try { draft?.append(frame) } catch (_: Exception) {
                stop("Recovery write failed")
                return
            }
            if (autoStop) {
                val p=frame.estimate
                val first=samples.first().estimate
                val still=samples[stableFrom].estimate
                if (p!=null && first!=null && ((p.position-first.position).norm>18 ||
                        p.rotation.distance(first.rotation)>.18)) moved=true
                if (p==null || still==null || (p.position-still.position).norm>3 ||
                    p.rotation.distance(still.rotation)>.03) stableFrom=samples.lastIndex
                if (moved && ns-samples[stableFrom].ns>=650_000_000L) {
                    stop("Stillness detected")
                    return
                }
            }
        }
        val now=SystemClock.elapsedRealtime()
        if (now-lastUi>=75 || feed.frame?.loss!=frame.loss || feed.frame==null) {
            val outlines=(feed.target.ids+if (table) listOf(1) else emptyList()).mapNotNull { markers[it]?.let(project) }+
                if (natural && frame.lid!=null) listOf(project(requireNotNull(frame.lid).pixels)) else emptyList()
            feed=feed.copy(frame=frame,spread=PoseSensitivity.estimate(profile,feed.target,frame),
                overlay=outlines,message=frame.loss?.label ?: "Lid pose estimated",
                rates=PoseMotion.estimate(window),count=samples.size,accepted=kept,lastFrame=now,skipCount=slow,
                seconds=if (samples.isEmpty()) .0 else (ns-samples.first().ns)*1e-9)
            lastUi=now
        }
        if (natural && frame.loss!=null && frame.loss!=PoseLoss.REFERENCE && frame.loss!=PoseLoss.MOVED) {
            stop("Texture tracking lost")
            releaseTexture()
            feed=feed.copy(frame=null,rates=null,overlay=emptyList(),message="${frame.loss?.label} Freeze again to restart.")
        }
        if (feed.recording && ns-samples.first().ns>=feed.limit*1_000_000_000L) stop("Duration reached")
        if (feed.recording && samples.size>=CupCapture.LIMIT) stop("Frame safety limit reached")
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
            if ((!requested && feed.profile==null) ||
                (feed.target==Fiducial.NATURAL && !freezing && texture==null)) {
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
                if (freezing) {
                    if (mapping!=null) {
                        val bitmap=Bitmap.createBitmap(gray.cols(),gray.rows(),Bitmap.Config.ARGB_8888)
                        Utils.matToBitmap(gray,bitmap)
                        frozenImage=gray.clone()
                        freezing=false
                        feed=feed.copy(frozen=FrozenLid(bitmap,mapping),lastFrame=now,
                            message="Tap top left, top right, bottom right, bottom left. Keep the lid still.")
                    }
                } else if (requested) capture(gray,stream,::project)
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
