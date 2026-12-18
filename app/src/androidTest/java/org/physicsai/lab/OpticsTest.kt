package org.physicsai.lab

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.*
import org.junit.Test
import org.opencv.android.Utils
import org.opencv.core.Mat
import org.opencv.core.Core
import org.opencv.core.Scalar
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.Objdetect
import org.physicsai.core.*
import org.physicsai.lab.device.*
import java.io.File
import kotlin.math.*

class OpticsTest {
    private val stream=CameraStream("Synthetic",800,600,0,1.0,listOf(0,0,800,600),
        listOf(1f,0f,0f,0f,1f,0f,0f,0f,1f))

    /** Independent projection from a pinhole with a known radial term. */
    private fun views()=List(12) { i ->
        val a=if (i%2==0) .39 else -.44
        val b=if (i%4<2) .37 else -.28
        List(48) { j ->
            val roll=if (i<6) .0 else .53
            val u=(j%8-3.5)*20*cos(roll)-(j/8-2.5)*20*sin(roll)
            val v=(j%8-3.5)*20*sin(roll)+(j/8-2.5)*20*cos(roll)
            val z=410.0+i*12-u*sin(b)+v*sin(a)*cos(b)
            val x=(u*cos(b)+v*sin(a)*sin(b)+(i%3-1)*100)/z
            val y=(v*cos(a)+(if (i%6<3) -62 else 62))/z
            val f=730*(1-.08*(x*x+y*y))
            Point(407+x*f,293+y*f)
        }
    }

    @Test fun fitIndependentGeometryAndRejectBadCheckViews() {
        assertTrue(Vision.available)
        val frames=views()
        val profile=Optics.fit(stream,frames,100)
        assertEquals(730.0,profile.fx,.2)
        assertEquals(730.0,profile.fy,.2)
        assertEquals(407.0,profile.cx,.2)
        assertEquals(293.0,profile.cy,.2)
        assertEquals(-.08,profile.distortion[0],.001)
        assertTrue(profile.worstCheck<.01)
        val corrupt=frames.last().mapIndexed { i,p -> p.copy(x=p.x+if (i%2==0) 5 else -5) }
        assertTrue(runCatching { Optics.fit(stream,frames.dropLast(1)+listOf(corrupt),100) }.isFailure)
        assertTrue(runCatching { Optics.fit(stream,List(12){frames[0]},100) }.isFailure)
    }

    @Test fun printedPagesRenderAndDecode() {
        assertTrue(Vision.available)
        val app=ApplicationProvider.getApplicationContext<LabApp>()
        val file=File(app.cacheDir,"PhysicsAI-calibration.pdf")
        file.outputStream().use { CalibrationKit.write(it) }
        PdfRenderer(ParcelFileDescriptor.open(file,ParcelFileDescriptor.MODE_READ_ONLY)).use { pdf ->
            assertEquals(2,pdf.pageCount)
            repeat(2) { index ->
                pdf.openPage(index).use { page ->
                    val bitmap=Bitmap.createBitmap(page.width*2,page.height*2,Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE)
                    page.render(bitmap,null,null,PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                    MatScope().use { scope ->
                        val image=scope.own(Mat())
                        Utils.bitmapToMat(bitmap,image)
                        bitmap.recycle()
                        Imgproc.cvtColor(image,image,Imgproc.COLOR_RGBA2GRAY)
                        if (index==0) {
                            val p=Optics.board(image)
                            assertEquals(48,p.size)
                            assertEquals(20*2*72/25.4,p[0].distance(p[7])/7,.3)
                        } else {
                            val corners=ArrayList<Mat>()
                            val ids=scope.own(Mat())
                            val detector=ArucoDetector(Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50))
                            try {
                                detector.detectMarkers(image,corners,ids)
                                assertEquals(setOf(0,1,2,3),corners.indices.map { ids.get(it,0)[0].toInt() }.toSet())
                                for ((i,m) in corners.withIndex()) {
                                    val side=listOf(40,60,30,30)[ids.get(i,0)[0].toInt()]
                                    assertEquals(side*2*72/25.4,m.get(0,1)[0]-m.get(0,0)[0],2.0)
                                }
                            } finally { corners.forEach { it.release() } }
                        }
                    }
                }
            }
        }
    }

    @Test fun detectAndMeasureTiltedTargetsWithIndependentProjection() {
        assertTrue(Vision.available)
        val profile=CameraProfile(stream,100,800.0,800.0,400.0,300.0,List(5){.0},.1,
            List(10){.1},listOf(.2,.2),.4)
        val detector=LidDetector()
        for (target in listOf(Fiducial.LID,Fiducial.TABLE,Fiducial.STRIP)) {
            val corners=target.corners().map { p ->
                val z=265+p.y*sin(.55)
                Point(400+800*(p.x+12)/z,300+800*(p.y*cos(.55)-8)/z)
            }
            val exact=detector.solve(profile,target,corners)
            assertEquals(265.0,exact.pose.position.z,.02)
            assertEquals(.55,exact.pose.rotation.angles()!!.x,.001)
            MatScope().use { scope ->
                val dictionary=Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50)
                val source=scope.image(listOf(Point(.0,.0),Point(239.0,.0),Point(239.0,239.0),Point(.0,239.0)))
                val gray=scope.own(Mat(600,800,org.opencv.core.CvType.CV_8UC1,Scalar(255.0)))
                for ((index,id) in target.ids.withIndex()) {
                    val marker=scope.own(Mat())
                    Objdetect.generateImageMarker(dictionary,id,240,marker,1)
                    val matrix=scope.own(Imgproc.getPerspectiveTransform(source,scope.image(corners.drop(4*index).take(4))))
                    val warped=scope.own(Mat())
                    Imgproc.warpPerspective(marker,warped,matrix,Size(800.0,600.0),Imgproc.INTER_LINEAR,
                        Core.BORDER_CONSTANT,Scalar(255.0))
                    Core.min(warped,gray,gray)
                }
                val found=detector.detect(gray)
                assertEquals(target.ids.toSet(),found.keys)
                val fitted=detector.solve(profile,target,target.ids.flatMap { found.getValue(it) })
                assertTrue((exact.pose.position-fitted.pose.position).norm<5)
                assertTrue(exact.pose.rotation.distance(fitted.pose.rotation)<.05)
                if (target!=Fiducial.TABLE) {
                    assertEquals(PoseLoss.MISSING,detector.estimate(10,profile,found-target.ids.last(),
                        target,false,null,null).loss)
                    assertEquals(PoseLoss.REFERENCE,detector.estimate(10,profile,found,target,true,null,null).loss)
                }
            }
        }
    }
}
