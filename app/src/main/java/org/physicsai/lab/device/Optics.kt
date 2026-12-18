package org.physicsai.lab.device

import org.opencv.android.OpenCVLoader
import org.opencv.calib3d.Calib3d
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.physicsai.core.CameraProfile
import org.physicsai.core.CameraStream
import org.physicsai.core.Checker
import org.physicsai.core.Point as Pixel
import kotlin.math.*

internal object Vision {
    val available by lazy {
        try { OpenCVLoader.initLocal() }
        catch (_: LinkageError) { false }
        catch (_: RuntimeException) { false }
    }
}

/** Release native image data deterministically on every exit, including OpenCV exceptions. */
internal class MatScope : AutoCloseable {
    private val owned=ArrayList<Mat>()
    fun <T:Mat> own(mat: T): T { owned.add(mat); return mat }
    fun image(p: List<Pixel>) = own(MatOfPoint2f(*p.map { Point(it.x,it.y) }.toTypedArray()))
    fun matrix(p: CameraProfile) = own(Mat.eye(3,3,CvType.CV_64F)).apply {
        put(0,0,p.fx,.0,p.cx,.0,p.fy,p.cy,.0,.0,1.0)
    }
    fun distortion(p: CameraProfile)=own(MatOfDouble(*p.distortion.toDoubleArray()))
    override fun close() { owned.asReversed().forEach { it.release() } }
}

internal fun Mat.vector(): List<Double> {
    val out=DoubleArray((total()*channels()).toInt())
    get(0,0,out)
    return out.toList()
}

internal fun rms(objectPoints: MatOfPoint3f, pixels: List<Pixel>, r: Mat,t: Mat,k: Mat,d: MatOfDouble): Double {
    val projected=MatOfPoint2f()
    try {
        Calib3d.projectPoints(objectPoints,r,t,k,d,projected)
        val p=projected.toArray()
        require(p.size==pixels.size)
        return sqrt(p.indices.sumOf { (p[it].x-pixels[it].x).pow(2)+(p[it].y-pixels[it].y).pow(2) }/p.size)
    } finally { projected.release() }
}

internal object Optics {
    fun board(gray: Mat): List<Pixel> = MatScope().use { scope ->
        val size=Size(Checker.COLS.toDouble(),Checker.ROWS.toDouble())
        val found=scope.own(MatOfPoint2f())
        val flags=Calib3d.CALIB_CB_ADAPTIVE_THRESH or Calib3d.CALIB_CB_NORMALIZE_IMAGE
        if (!Calib3d.findChessboardCorners(gray,size,found,flags)) return emptyList()
        Imgproc.cornerSubPix(gray,found,Size(4.0,4.0),Size(-1.0,-1.0),
            TermCriteria(TermCriteria.EPS or TermCriteria.COUNT,30,.01))
        found.toArray().map { Pixel(it.x,it.y) }
    }

    private fun physical(scope: MatScope)=scope.own(MatOfPoint3f(*Array(Checker.COLS*Checker.ROWS) { i ->
        Point3((i%Checker.COLS)*Checker.SIDE_MM.toDouble(),(i/Checker.COLS)*Checker.SIDE_MM.toDouble(),.0)
    }))

    fun verify(profile: CameraProfile,points: List<Pixel>)=MatScope().use { scope ->
        require(Checker.issue(profile.stream,emptyList(),points)==null)
        val obj=physical(scope)
        val k=scope.matrix(profile)
        val d=scope.distortion(profile)
        val r=scope.own(Mat())
        val t=scope.own(Mat())
        require(Calib3d.solvePnP(obj,scope.image(points),k,d,r,t) && t.vector()[2]>0)
        rms(obj,points,r,t,k,d)
    }

    fun fit(stream: CameraStream, views: List<List<Pixel>>, now: Long): CameraProfile = MatScope().use { scope ->
        require(views.size in Checker.REQUIRED..Checker.LIMIT)
        for ((i,view) in views.withIndex()) {
            val issue=Checker.issue(stream,views.take(i),view)
            require(issue==null) { requireNotNull(issue) }
        }
        val train=views.dropLast(2)
        Checker.checkTraining(stream,train)
        val physical=physical(scope)
        val k=scope.own(Mat.eye(3,3,CvType.CV_64F))
        val d=scope.own(MatOfDouble(.0,.0,.0,.0,.0))
        val rotations=ArrayList<Mat>()
        val translations=ArrayList<Mat>()
        try {
            val fit=Calib3d.calibrateCamera(List<Mat>(train.size){ physical },train.map { scope.image(it) },
                Size(stream.width.toDouble(),stream.height.toDouble()),k,d,rotations,translations,
                Calib3d.CALIB_FIX_K3 or Calib3d.CALIB_USE_LU,
                TermCriteria(TermCriteria.EPS or TermCriteria.COUNT,50,1e-9))
            val residuals=train.indices.map { rms(physical,train[it],rotations[it],translations[it],k,d) }
            val checks=views.takeLast(2).map { pixels ->
                val r=scope.own(Mat())
                val t=scope.own(Mat())
                require(Calib3d.solvePnP(physical,scope.image(pixels),k,d,r,t) && t.vector()[2]>0)
                rms(physical,pixels,r,t,k,d)
            }
            val v=k.vector()
            CameraProfile(stream,now,v[0],v[4],v[2],v[5],d.vector(),fit,residuals,checks,Checker.coverage(stream,train))
        } finally {
            rotations.forEach { it.release() }
            translations.forEach { it.release() }
        }
    }
}
