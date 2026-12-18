package org.physicsai.lab

import org.junit.Assert.*
import org.junit.Test
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.physicsai.lab.device.*

class PipTest {
    private val patterns=listOf(listOf(4),listOf(0,8),listOf(0,4,8),listOf(0,2,6,8),
        listOf(0,2,4,6,8),listOf(0,2,3,5,6,8))

    private fun read(dots: List<Int>,dark: Boolean=false,tilt: Boolean=false,contrast: Int=170)=MatScope().use { s ->
        val light=Scalar(30.0+contrast)
        val shade=Scalar(30.0)
        val bg=if (dark) light else shade
        val face=s.own(Mat(200,200,CvType.CV_8UC1,if (dark) shade else light))
        for (dot in dots) Imgproc.circle(face,Point(50.0+dot%3*50,50.0+dot/3*50),14,bg,-1)
        val from=s.own(MatOfPoint2f(Point(.0,.0),Point(199.0,.0),Point(199.0,199.0),Point(.0,199.0)))
        val to=if (tilt) s.own(MatOfPoint2f(Point(94.0,41.0),Point(263.0,62.0),
            Point(290.0,240.0),Point(42.0,188.0)))
        else s.own(MatOfPoint2f(Point(70.0,40.0),Point(270.0,40.0),Point(270.0,240.0),Point(70.0,240.0)))
        val scene=s.own(Mat())
        Imgproc.warpPerspective(face,scene,s.own(Imgproc.getPerspectiveTransform(from,to)),
            Size(340.0,280.0),Imgproc.INTER_LINEAR,Core.BORDER_CONSTANT,bg)
        PipReader.read(scene)
    }

    @Test fun perspectiveBothPolaritiesAndBrightness() {
        assertTrue(Vision.available)
        for ((i,dots) in patterns.withIndex()) for (dark in listOf(true,false)) for (tilt in listOf(true,false)) {
            assertEquals("face ${i+1} dark $dark tilt $tilt",setOf(i+1),read(dots,dark,tilt,if (tilt) 85 else 205))
        }
    }
    @Test fun rejectEmptyWrongGridAndLowContrast() {
        assertTrue(Vision.available)
        assertTrue(read(emptyList()).isEmpty())
        assertTrue(read(listOf(0,1,7)).isEmpty())
        assertTrue(read(patterns.last(),contrast=20).isEmpty())
    }
}
