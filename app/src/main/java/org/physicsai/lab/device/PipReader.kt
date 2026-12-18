package org.physicsai.lab.device

import android.graphics.Bitmap
import org.opencv.android.Utils
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import kotlin.math.*

/** Visible, high-contrast pips. Each candidate must fit a complete square
 * footprint, one polarity, and a standard arrangement in a rectified view. */
internal object PipReader {
    const val MODEL="visible-pips/1"
    fun read(bitmap: Bitmap): Set<Int> = MatScope().use { s ->
        check(Vision.available)
        val gray=s.own(Mat())
        Utils.bitmapToMat(bitmap,gray)
        Imgproc.cvtColor(gray,gray,Imgproc.COLOR_RGBA2GRAY)
        if (max(gray.cols(),gray.rows())>960) {
            val factor=960.0/max(gray.cols(),gray.rows())
            Imgproc.resize(gray,gray,Size(),factor,factor,Imgproc.INTER_AREA)
        }
        read(gray)
    }

    private fun contours(mask: Mat,scope: MatScope): List<MatOfPoint> {
        val shapes=ArrayList<MatOfPoint>()
        try {
            Imgproc.findContours(mask,shapes,scope.own(Mat()),Imgproc.RETR_EXTERNAL,Imgproc.CHAIN_APPROX_SIMPLE)
        } finally { shapes.forEach { scope.own(it) } }
        return shapes
    }

    fun read(gray: Mat): Set<Int> = MatScope().use { s ->
        require(gray.type()==CvType.CV_8UC1)
        val mask=s.own(Mat())
        val votes=sortedSetOf<Int>()
        val area=gray.rows().toDouble()*gray.cols()
        for (polarity in listOf(Imgproc.THRESH_BINARY,Imgproc.THRESH_BINARY_INV)) {
            Imgproc.threshold(gray,mask,.0,255.0,polarity or Imgproc.THRESH_OTSU)
            for (shape in contours(mask,s).filter { Imgproc.contourArea(it)/area in .048.. .86 }
                .sortedByDescending { Imgproc.contourArea(it) }.take(4)) {
                val contour=s.own(MatOfPoint2f(*shape.toArray()))
                val quad=s.own(MatOfPoint2f())
                Imgproc.approxPolyDP(contour,quad,Imgproc.arcLength(contour,true)*.035,true)
                val p=quad.toArray()
                if (p.size!=4 || !Imgproc.isContourConvex(s.own(MatOfPoint(*p)))) continue
                if (p.any { it.x<3 || it.y<3 || it.x>gray.cols()-4 || it.y>gray.rows()-4 }) continue
                val edges=p.indices.map { i -> hypot(p[i].x-p[(i+1)%4].x,p[i].y-p[(i+1)%4].y) }
                if (edges.min()<50 || edges.min()<.53*edges.max()) continue
                val dst=s.own(MatOfPoint2f(Point(.0,.0),Point(159.0,.0),Point(159.0,159.0),Point(.0,159.0)))
                val tile=s.own(Mat())
                Imgproc.warpPerspective(gray,tile,s.own(Imgproc.getPerspectiveTransform(quad,dst)),Size(160.0,160.0))
                val inside=s.own(tile.submat(10,150,10,150))
                val range=Core.minMaxLoc(inside)
                if (range.maxVal-range.minVal<45) continue
                val dots=s.own(Mat())
                val pipType=if (polarity==Imgproc.THRESH_BINARY) Imgproc.THRESH_BINARY_INV else Imgproc.THRESH_BINARY
                Imgproc.threshold(inside,dots,.0,255.0,pipType or Imgproc.THRESH_OTSU)
                classify(contours(dots,s))?.let { votes.add(it) }
            }
        }
        votes
    }

    private fun classify(shapes: List<MatOfPoint>): Int? {
        val areas=mutableListOf<Double>()
        val grid=mutableSetOf<Int>()
        for (shape in shapes) {
            val area=Imgproc.contourArea(shape)
            if (area<35) continue
            val box=Imgproc.boundingRect(shape)
            if (area !in 75.0..1050.0 || box.width.toDouble()/box.height !in .65..1.55 ||
                area/(box.width*box.height) !in .51.. .9) return null
            fun cell(centre: Double): Int? = when (centre) {
                in 18.0..53.0 -> 0
                in 66.0..94.0 -> 1
                in 107.0..142.0 -> 2
                else -> null
            }
            val col=cell(10+box.x+box.width*.5) ?: return null
            val row=cell(10+box.y+box.height*.5) ?: return null
            if (!grid.add(3*row+col)) return null
            areas+=area
        }
        if (areas.isEmpty() || areas.min()<.5*areas.max()) return null
        return when (grid) {
            setOf(4) -> 1
            setOf(0,8),setOf(2,6) -> 2
            setOf(0,4,8),setOf(2,4,6) -> 3
            setOf(0,2,6,8) -> 4
            setOf(0,2,4,6,8) -> 5
            setOf(0,2,3,5,6,8),setOf(0,1,2,6,7,8) -> 6
            else -> null
        }
    }
}
