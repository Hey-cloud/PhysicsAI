package org.physicsai.lab.device

import org.opencv.calib3d.Calib3d
import org.opencv.core.Mat
import org.opencv.core.MatOfPoint3f
import org.opencv.core.Point3
import org.opencv.objdetect.ArucoDetector
import org.opencv.objdetect.DetectorParameters
import org.opencv.objdetect.Objdetect
import org.physicsai.core.*

/** Confined to the image-analysis executor. Marker coordinates stay in native buffer pixels. */
internal class LidDetector {
    private val detector=ArucoDetector(
        Objdetect.getPredefinedDictionary(Objdetect.DICT_4X4_50),
        DetectorParameters().apply { set_cornerRefinementMethod(Objdetect.CORNER_REFINE_SUBPIX) }
    )

    fun detect(gray: Mat): Map<Int,List<Point>> {
        val ids=Mat()
        val corners=ArrayList<Mat>()
        try {
            detector.detectMarkers(gray,corners,ids)
            val byId=corners.indices.groupBy { ids.get(it,0)[0].toInt() }
            // Duplicate tags cannot establish an identity.
            return byId.filter { it.value.size==1 && it.key in 0..3 }.mapValues { (_,indices) ->
                val m=corners[indices.single()]
                List(4) { i -> val v=m.get(0,i); Point(v[0],v[1]) }
            }
        } finally {
            corners.forEach { it.release() }
            ids.release()
        }
    }

    fun solve(profile: CameraProfile,target: Fiducial,points: List<Point>,patch: LidPatch?=null,
              features: List<Vec3>?=null): PoseHit = MatScope().use { scope ->
        val geometry=patch?.geometry() ?: target.corners()
        val world=features ?: geometry
        require(points.size==world.size && points.all { profile.stream.inside(it,4) })
        val obj=scope.own(MatOfPoint3f(*world.map { Point3(it.x,it.y,it.z) }.toTypedArray()))
        val k=scope.matrix(profile)
        val d=scope.distortion(profile)
        val rotations=ArrayList<Mat>()
        val translations=ArrayList<Mat>()
        try {
            val n=Calib3d.solvePnPGeneric(obj,scope.image(points),k,d,rotations,translations,false,Calib3d.SOLVEPNP_IPPE)
            val candidates=List(n) { i ->
                val r=rotations[i]
                val t=translations[i]
                fun Mat.vec()=vector().let { Vec3(it[0],it[1],it[2]) }
                PoseCandidate(Pose3(t.vec(),Attitude.exp(r.vec())),rms(obj,points,r,t,k,d))
            }
            val outline=if (features==null) points else {
                val best=candidates.minBy { it.rmsPx }
                geometry.map { PoseSensitivity.project(best.pose.transform(it),profile) }
                    .also { require(it.all { p -> profile.stream.inside(p,4) }) }
            }
            PoseGate.choose(target,outline,candidates,geometry)
        } finally {
            rotations.forEach { it.release() }
            translations.forEach { it.release() }
        }
    }

    fun estimate(ns: Long,profile: CameraProfile,markers: Map<Int,List<Point>>,target: Fiducial,
                 table: Boolean,anchor: Pose3?,previous: PoseFrame?): PoseFrame {
        fun missing(reason: PoseLoss)=PoseFrame(ns,loss=reason)
        val pixels=target.ids.flatMap { markers[it] ?: return missing(PoseLoss.MISSING) }
        if (pixels.any { !profile.stream.inside(it,4) } || pixels.chunked(4).any { q ->
                q.indices.any { q[it].distance(q[(it+1)%4])<24 }
            }) return missing(PoseLoss.EDGE)
        val hit=try { solve(profile,target,pixels) }
        catch (_: AmbiguousPose) { return missing(PoseLoss.AMBIGUOUS) }
        catch (_: RuntimeException) { return missing(PoseLoss.FIT) }
        return reference(ns,profile,markers,hit,table,anchor,previous)
    }

    fun reference(ns: Long,profile: CameraProfile,markers: Map<Int,List<Point>>,hit: PoseHit,
                  table: Boolean,anchor: Pose3?,previous: PoseFrame?): PoseFrame {
        fun missing(reason: PoseLoss)=PoseFrame(ns,loss=reason)
        val base=if (table) {
            val points=markers[1] ?: return missing(PoseLoss.REFERENCE)
            try { solve(profile,Fiducial.TABLE,points) }
            catch (_: RuntimeException) { return missing(PoseLoss.REFERENCE) }
        } else null
        if (base!=null && anchor!=null && PoseMotion.moved(anchor,base.pose)) return missing(PoseLoss.MOVED)
        val frame=PoseFrame(ns,hit,base)
        return if (PoseMotion.jump(previous,frame)) missing(PoseLoss.JUMP) else frame
    }
}
