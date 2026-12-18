package org.physicsai.lab.device

import org.opencv.calib3d.Calib3d
import org.opencv.core.*
import org.opencv.imgproc.Imgproc
import org.opencv.video.Video
import org.physicsai.core.*
import org.physicsai.core.Point as Pixel
import kotlin.math.*

/** Manually registered plane. Never reseed features from an unknown object. */
internal class TextureTracker(val patch: LidPatch,private val camera: CameraProfile,
                              private val solver: LidDetector): AutoCloseable {
    private val last=Mat()
    private val key=Mat()
    private var imagePoints=listOf<Pixel>()
    private var physical=listOf<Vec3>()
    private var initial=0
    private var failed=false

    private fun MatScope.rectify(p: List<Pixel>): MatOfPoint2f {
        val k=matrix(camera)
        val out=own(MatOfPoint2f())
        Calib3d.undistortPoints(image(p),out,k,distortion(camera),own(Mat()),k)
        return out
    }

    private fun MatScope.appearance(gray: Mat,corners: List<Pixel>): Mat {
        val dst=image(listOf(Pixel(.0,.0),Pixel(71.0,.0),Pixel(71.0,71.0),Pixel(.0,71.0)))
        val m=own(Imgproc.getPerspectiveTransform(image(corners),dst))
        val tile=own(Mat())
        Imgproc.warpPerspective(gray,tile,m,Size(72.0,72.0))
        return own(tile.submat(6,66,6,66))
    }

    fun begin(gray: Mat)=MatScope().use { scope ->
        require(initial==0)
        // The manual outline must be compatible with the measured plane.
        solver.solve(camera,Fiducial.NATURAL,patch.corners,patch)
        val mask=scope.own(Mat.zeros(gray.size(),CvType.CV_8UC1))
        val polygon=scope.own(MatOfPoint(*patch.corners.map { org.opencv.core.Point(it.x,it.y) }.toTypedArray()))
        Imgproc.fillConvexPoly(mask,polygon,Scalar(255.0))
        val kernel=scope.own(Imgproc.getStructuringElement(Imgproc.MORPH_RECT,Size(11.0,11.0)))
        Imgproc.erode(mask,mask,kernel)
        val features=scope.own(MatOfPoint())
        Imgproc.goodFeaturesToTrack(gray,features,96,.015,6.0,mask)
        val detected=features.toArray().map { Pixel(it.x,it.y) }
        require(detected.size>=12)
        val coords=scope.image(patch.geometry().map { Pixel(it.x,it.y) })
        val map=scope.own(Imgproc.getPerspectiveTransform(scope.rectify(patch.corners),coords))
        val metric=scope.own(MatOfPoint2f())
        Core.perspectiveTransform(scope.rectify(detected),metric,map)
        val locations=metric.toArray()
        val inside=locations.indices.filter { abs(locations[it].x)<.47*patch.widthMm &&
            abs(locations[it].y)<.47*patch.depthMm }
        physical=inside.map { Vec3(locations[it].x,locations[it].y,.0) }
        require(supported(physical))
        imagePoints=inside.map { detected[it] }
        initial=inside.size
        scope.appearance(gray,patch.corners).copyTo(key)
        gray.copyTo(last)
    }

    private fun supported(p: List<Vec3>)=p.size>=12 && p.size*3>=initial &&
        p.maxOf { it.x }-p.minOf { it.x }>.45*patch.widthMm &&
        p.maxOf { it.y }-p.minOf { it.y }>.45*patch.depthMm &&
        p.map { (it.x>0) to (it.y>0) }.distinct().size==4

    fun follow(gray: Mat): PoseHit {
        check(!failed && initial>=12)
        failed=true
        return MatScope().use { scope ->
            val a=scope.image(imagePoints)
            val b=scope.own(MatOfPoint2f())
            val back=scope.own(MatOfPoint2f())
            val ok=scope.own(MatOfByte())
            val reverse=scope.own(MatOfByte())
            val error=scope.own(MatOfFloat())
            Video.calcOpticalFlowPyrLK(last,gray,a,b,ok,error,Size(19.0,19.0),3)
            Video.calcOpticalFlowPyrLK(gray,last,b,back,reverse,error,Size(19.0,19.0),3)
            val f=ok.toArray()
            val r=reverse.toArray()
            val next=b.toArray().map { Pixel(it.x,it.y) }
            val dev=back.toArray().mapIndexed { i,v -> imagePoints[i].distance(Pixel(v.x,v.y)) }
            val candidates=physical.indices.filter { f[it].toInt()==1 && r[it].toInt()==1 &&
                dev[it]<=1.2 && camera.stream.inside(next[it],5) }
            require(candidates.size>=12)
            val mask=scope.own(Mat())
            val source=scope.image(candidates.map { Pixel(physical[it].x,physical[it].y) })
            val dest=scope.rectify(candidates.map { next[it] })
            val h=scope.own(Calib3d.findHomography(source,dest,Calib3d.RANSAC,1.6,mask,500,.995))
            require(!h.empty())
            val inliers=candidates.filterIndexed { i,_ -> mask.get(i,0)[0]>0 }
            val p=inliers.map { physical[it] }
            require(supported(p) && p.size*4>=candidates.size*3)
            val q=inliers.map { next[it] }
            val hit=solver.solve(camera,Fiducial.NATURAL,q,patch,p)
            val score=scope.own(Mat())
            Imgproc.matchTemplate(scope.appearance(gray,hit.pixels),key,score,Imgproc.TM_CCOEFF_NORMED)
            val fit=FlowFit(q.size,initial,sqrt(inliers.sumOf { dev[it]*dev[it] }/q.size),
                score.get(0,0)[0].coerceIn(-1.0,1.0))
            imagePoints=q
            physical=p
            gray.copyTo(last)
            failed=false
            hit.copy(flow=fit)
        }
    }

    override fun close() { last.release(); key.release(); failed=true }
}
