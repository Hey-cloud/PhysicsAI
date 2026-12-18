package org.physicsai.lab

import android.graphics.Matrix
import android.graphics.Rect
import androidx.camera.core.ImageInfo
import androidx.camera.core.ImageProxy
import java.lang.reflect.Proxy
import java.nio.ByteBuffer
import org.junit.Assert.*
import org.junit.Test
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.Objdetect
import org.physicsai.core.*
import org.physicsai.lab.device.*
import kotlin.math.*

internal val syntheticProfile=CameraProfile(
    CameraStream("Synthetic",800,600,0,1.0,listOf(0,0,800,600),listOf(1f,0f,0f,0f,1f,0f,0f,0f,1f)),
    100,800.0,800.0,400.0,300.0,List(5){.0},.1,List(10){.1},listOf(.2,.2),.4
)

class PoseCameraTest {
    private var closed=0
    private var sent=0
    private val blank=ByteArray(800*600) { -1 }
    private inline fun <reified T> proxy(crossinline method: (String)->Any?): T =
        Proxy.newProxyInstance(T::class.java.classLoader,arrayOf(T::class.java)) { _,m,_ -> method(m.name) } as T

    private fun image(pixels: ByteArray,time: Long=(sent+1)*40_000_000L): ImageProxy {
        sent++
        val bytes=ByteBuffer.allocateDirect(816*600)
        repeat(600) { row -> bytes.position(816*row); bytes.put(pixels,800*row,800) }
        bytes.rewind()
        val plane=proxy<ImageProxy.PlaneProxy> {
            when (it) {
                "getPixelStride" -> 1
                "getRowStride" -> 816
                "getBuffer" -> bytes
                else -> error(it)
            }
        }
        val info=proxy<ImageInfo> {
            when (it) {
                "getSensorToBufferTransformMatrix" -> Matrix()
                "getTimestamp" -> time
                "getRotationDegrees" -> 0
                else -> error(it)
            }
        }
        return proxy {
            when (it) {
                "getWidth" -> 800
                "getHeight" -> 600
                "getCropRect" -> Rect(0,0,800,600)
                "getImageInfo" -> info
                "getPlanes" -> arrayOf(plane)
                "close" -> { closed++; null }
                else -> error(it)
            }
        }
    }

    private fun project(p: Vec3,z0: Double,x0: Double=12.0): Point {
        val z=z0+p.y*sin(.55)
        return Point(400+800*(p.x+x0)/z,300+800*(p.y*cos(.55)-8)/z)
    }

    private fun render(board: Boolean,view: Int?=null)=MatScope().use { scope ->
        val print=scope.own(Mat())
        val w=if (board) 180 else 40
        val h=if (board) 140 else 40
        if (board) {
            print.create(420,540,CvType.CV_8UC1)
            print.put(0,0,ByteArray(420*540) { if ((it%540/60+it/540/60)%2==0) 0 else -1 })
        } else Objdetect.generateImageMarker(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50),0,120,print,1)
        val signs=listOf(-1 to -1,1 to -1,1 to 1,-1 to 1)
        val src=scope.image(signs.map { (x,y) -> Point((x+1)*w*1.5-.5,(y+1)*h*1.5-.5) })
        val dst=scope.image(signs.map { (x,y) ->
            val p=Vec3(x*w*.5,y*h*.5,.0)
            if (view==null) project(p,if (board) 390.0 else 265.0)
            else {
                val a=if (view%2==0) .39 else -.44
                val b=if (view%4<2) .37 else -.28
                val roll=if (view<6) .0 else .53
                val u=p.x*cos(roll)-p.y*sin(roll)
                val v=p.x*sin(roll)+p.y*cos(roll)
                val z=460+view*12-u*sin(b)+v*sin(a)*cos(b)
                Point(400+800*(u*cos(b)+v*sin(a)*sin(b)+(view%3-1)*92)/z,
                    300+800*(v*cos(a)+(if (view%6<3) -55 else 55))/z)
            }
        })
        val gray=scope.own(Mat())
        Imgproc.warpPerspective(print,gray,scope.own(Imgproc.getPerspectiveTransform(src,dst)),
            Size(800.0,600.0),Imgproc.INTER_LINEAR,Core.BORDER_CONSTANT,Scalar(255.0))
        ByteArray(600*800).also { gray.get(0,0,it) }
    }

    @Test fun twelveBoardImagesToMetricLidWithoutSupplyingIntrinsics() {
        assertTrue(Vision.available)
        val a=PoseAnalysis {}
        a.lensState=LensState("Synthetic",1.0)
        a.analyze(image(blank))
        repeat(12) { i ->
            a.take()
            a.analyze(image(render(true,i)))
            assertEquals(a.state.value.message,i+1,a.state.value.views)
        }
        a.solve()
        val s=a.state.value
        val profile=requireNotNull(s.profile) { s.message }
        assertEquals(800.0,profile.fx,15.0)
        assertEquals(800.0,profile.fy,15.0)
        assertTrue(profile.worstCheck<.8)
        a.analyze(image(render(false)))
        val result=a.state.value
        val pose=requireNotNull(result.frame?.estimate) { result.message }
        assertTrue((pose.position-Vec3(12.0,-8.0,265.0)).norm<8)
        assertEquals(.55,requireNotNull(pose.rotation.angles()).x,.06)
        assertNotNull(result.spread)
        assertEquals(sent,closed)
    }

    @Test fun strideRecheckLossPauseAndStreamInvalidation() {
        assertTrue(Vision.available)
        val board=render(true)
        val marker=render(false)
        val results=mutableListOf<CameraStudy>()
        val a=PoseAnalysis { results+=it }
        a.lensState=LensState("Synthetic",1.0)
        a.updateTransform(Matrix())
        a.analyze(image(blank))
        a.take()
        a.analyze(image(blank))
        assertEquals(0,a.state.value.views)
        a.take()
        a.analyze(image(board))
        assertEquals(1,a.state.value.views)
        assertEquals(4,a.state.value.overlay.single().size)
        a.undo()
        a.take(syntheticProfile)
        a.analyze(image(board))
        assertEquals(a.state.value.message,syntheticProfile,a.state.value.profile)
        a.analyze(image(marker))
        assertNotNull(a.state.value.message,a.state.value.frame?.lid)
        a.start()
        repeat(8) { a.analyze(image(marker)) }
        a.analyze(image(blank))
        a.analyze(image(marker))
        a.interrupt()
        val study=results.single()
        val run=requireNotNull(study.capture)
        assertTrue(requireNotNull(study.recheckPx)<1.5)
        assertEquals(9,run.accepted)
        assertEquals(PoseLoss.MISSING,run.frames[8].loss)
        assertNotNull(PoseMotion.estimate(run.frames,7))
        assertNull(PoseMotion.estimate(run.frames))
        assertNull(a.state.value.profile)
        a.analyze(image(blank))
        a.take(syntheticProfile)
        a.analyze(image(board))
        a.lensState=LensState("Synthetic",2.0)
        a.analyze(image(marker))
        assertNull(a.state.value.profile)
        a.take(syntheticProfile)
        assertTrue(a.state.value.message.contains("mismatch"))
        a.analyze(image(blank,1))
        assertNull(a.state.value.stream)
        assertEquals(sent,closed)
    }

    @Test fun markerlessPerspectiveMotionAndLossThroughFrozenSelection() {
        assertTrue(Vision.available)
        val solver=LidDetector()
        val rng=java.util.Random(9)
        val pixels=ByteArray(180*240)
        rng.nextBytes(pixels)
        fun quad(offset: Double)=listOf(-1 to -1,1 to -1,1 to 1,-1 to 1).map { (x,y) ->
            project(Vec3(40.0*x,30.0*y,.0),310.0,offset)
        }
        fun view(x: Double)=MatScope().use { s ->
            val src=s.own(Mat(180,240,CvType.CV_8UC1))
            src.put(0,0,pixels)
            Imgproc.GaussianBlur(src,src,Size(5.0,5.0),1.2)
            val warp=s.own(Imgproc.getPerspectiveTransform(s.image(listOf(Point(.0,.0),Point(239.0,.0),
                Point(239.0,179.0),Point(.0,179.0))),s.image(quad(x))))
            val dst=s.own(Mat())
            Imgproc.warpPerspective(src,dst,warp,Size(800.0,600.0))
            ByteArray(800*600).also { dst.get(0,0,it) }
        }
        val patch=LidPatch(80.0,60.0,quad(.0))
        val plain=Mat(600,800,CvType.CV_8UC1,Scalar(127.0))
        try {
            TextureTracker(patch,syntheticProfile,solver).use { t ->
                assertTrue(runCatching { t.begin(plain) }.isFailure)
            }
        } finally { plain.release() }
        val results=mutableListOf<CameraStudy>()
        val a=PoseAnalysis { results+=it }
        a.lensState=LensState("Synthetic",1.0)
        a.updateTransform(Matrix().apply { setScale(.75f,.75f) })
        a.analyze(image(blank))
        a.take(syntheticProfile)
        a.analyze(image(render(true)))
        a.mode(Fiducial.NATURAL,false)
        a.freeze()
        a.analyze(image(view(.0)))
        assertNotNull(a.state.value.frozen)
        patch.corners.forEach { a.select(Point(it.x*.75,it.y*.75)) }
        a.startTexture(80.0,60.0)
        a.analyze(image(view(.0)))
        assertNotNull(a.state.value.message,a.state.value.frame?.lid)
        a.start()
        repeat(9) { a.analyze(image(view((it+1)*1.0))) }
        a.analyze(image(blank))
        val study=results.single()
        val run=study.capture!!
        assertEquals(9,run.accepted)
        assertEquals(PoseLoss.TEXTURE,run.frames.last().loss)
        val hit=requireNotNull(run.frames[8].lid)
        assertEquals(9.0,hit.pose.position.x,1.0)
        assertEquals(310.0,hit.pose.position.z,3.0)
        assertEquals(.55,hit.pose.rotation.angles()!!.x,.04)
        assertTrue(hit.flow!!.inliers>=12)
        val record=Record("Synthetic","",100,schema=11,cameraStudy=study)
        assertEquals(record,Record.read(record.encode()))
        assertEquals(sent,closed)
    }

    @Test fun tableMotionStopsRelativeMeasurements() {
        assertTrue(Vision.available)
        val d=LidDetector()
        fun view(offset: Double)=mapOf(
            0 to Fiducial.LID.corners().map { project(it,265.0) },
            1 to Fiducial.TABLE.corners().map { project(it,340.0,offset) })
        val f=d.estimate(1,syntheticProfile,view(-70.0),Fiducial.LID,true,null,null)
        val fixed=requireNotNull(f.reference).pose
        assertEquals(82.0,requireNotNull(f.estimate).position.x,.1)
        val moved=d.estimate(40_000_001,syntheticProfile,view(-96.0),Fiducial.LID,true,fixed,f)
        assertEquals(PoseLoss.MOVED,moved.loss)
        assertNull(moved.estimate)
    }
}
