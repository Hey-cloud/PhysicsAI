package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable
data class Vec3(val x: Double,val y: Double,val z: Double) {
    init { require(x.isFinite() && y.isFinite() && z.isFinite()) }
    operator fun plus(b: Vec3)=Vec3(x+b.x,y+b.y,z+b.z)
    operator fun minus(b: Vec3)=Vec3(x-b.x,y-b.y,z-b.z)
    operator fun times(s: Double)=Vec3(s*x,s*y,s*z)
    fun dot(b: Vec3)=x*b.x+y*b.y+z*b.z
    fun cross(b: Vec3)=Vec3(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x)
    val norm get()=sqrt(dot(this))
    companion object { val ZERO=Vec3(.0,.0,.0) }
}

/** Unit quaternion, active rotation. All angular calculations use radians. */
@Serializable
data class Attitude(val w: Double,val v: Vec3) {
    init { require(abs(w*w+v.dot(v)-1)<1e-6) }
    operator fun times(b: Attitude): Attitude {
        val a=w*b.w-v.dot(b.v)
        val vector=b.v*w+v*b.w+v.cross(b.v)
        val n=sqrt(a*a+vector.dot(vector))
        return Attitude(a/n,vector*(1/n))
    }
    fun inverse()=Attitude(w,v*(-1.0))
    fun rotate(p: Vec3)=p+v.cross(p)* (2*w)+v.cross(v.cross(p))*2.0
    fun log(): Vec3 {
        val n=v.norm
        if (n<1e-12) return Vec3.ZERO
        return v*((if (w<0) -2.0 else 2.0)*atan2(n,abs(w))/n)
    }
    fun distance(b: Attitude)=(this*b.inverse()).log().norm
    /** ZYX Euler triplet for display only. Omit at gimbal lock. */
    fun angles(): Vec3? {
        val (x,y,z)=v
        val pitch=2*(w*y-z*x)
        if (abs(pitch)>.99999) return null
        return Vec3(atan2(2*(w*x+y*z),1-2*(x*x+y*y)),asin(pitch),atan2(2*(w*z+x*y),1-2*(y*y+z*z)))
    }
    companion object {
        val IDENTITY=Attitude(1.0,Vec3.ZERO)
        fun exp(vector: Vec3): Attitude {
            val angle=vector.norm
            if (angle<1e-12) return IDENTITY
            return Attitude(cos(angle/2),vector*(sin(angle/2)/angle))
        }
    }
}

/** Target-to-parent transform. Coordinates and distances are in millimetres. */
@Serializable
data class Pose3(val position: Vec3,val rotation: Attitude) {
    fun transform(point: Vec3)=rotation.rotate(point)+position
    fun relativeTo(base: Pose3): Pose3 {
        val q=base.rotation.inverse()
        return Pose3(q.rotate(position-base.position),q*rotation)
    }
}

enum class Fiducial(val ids: List<Int>,val sideMm: Double) {
    LID(listOf(0),40.0), STRIP(listOf(2,3),30.0), TABLE(listOf(1),60.0), NATURAL(emptyList(),.0);

    val cornerCount get()=if (this==NATURAL) 4 else ids.size*4

    /** Clockwise printed corners, +X right, +Y down, +Z into the paper. */
    fun corners()=ids.flatMap { id ->
        val dx=when(id) { 2 -> -21.0; 3 -> 21.0; else -> .0 }
        val r=sideMm/2
        listOf(Vec3(dx-r,-r,.0),Vec3(dx+r,-r,.0),Vec3(dx+r,r,.0),Vec3(dx-r,r,.0))
    }
}

@Serializable
data class PoseHit(val pose: Pose3,val pixels: List<Point>,val rmsPx: Double,val rivalRmsPx: Double,
                   val shortestEdgePx: Double,
                   @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                   @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
                   val flow: FlowFit?=null) {
    init {
        require(pixels.size in setOf(4,8) && pixels.all { it.finite })
        require(rmsPx in .0..1.5 && rivalRmsPx.isFinite() && rivalRmsPx>=rmsPx)
        require(shortestEdgePx.isFinite() && shortestEdgePx>=24 && pose.position.z in 60.0..3000.0)
    }
    /** First-order perspective sensitivity, not a calibrated confidence interval. */
    val depthPerPixel get()=pose.position.z/shortestEdgePx
}

data class PoseCandidate(val pose: Pose3,val rmsPx: Double)
class AmbiguousPose : IllegalArgumentException("Two poses fit. Change the viewing angle slightly.")
object PoseGate {
    fun choose(target: Fiducial,points: List<Point>,solutions: List<PoseCandidate>,
               geometry: List<Vec3> = target.corners()): PoseHit {
        require(geometry.size==target.cornerCount && points.size==geometry.size && points.all { it.finite })
        val edge=points.chunked(4).minOf { q -> q.indices.minOf { q[it].distance(q[(it+1)%4]) } }
        require(edge>=24.0) { "Target too small or steep. Move closer or reduce tilt." }
        require(solutions.size==2 && solutions.all { it.rmsPx.isFinite() && it.rmsPx>=0 }) { "Pose candidates unavailable." }
        val (a,b)=solutions.sortedBy { it.rmsPx }
        val q=a.pose.rotation
        require(a.rmsPx<=1.5 && a.pose.position.z in 60.0..3000.0 &&
            q.rotate(Vec3(.0,.0,1.0)).z>.2 && geometry.all { a.pose.transform(it).z>0 })
            { "Poor pose fit. Flatten the print and check calibration." }
        val close=q.distance(b.pose.rotation)<Math.toRadians(5.0) &&
            (a.pose.position-b.pose.position).norm<2
        if (!close && b.rmsPx-a.rmsPx<.25) throw AmbiguousPose()
        return PoseHit(a.pose,points,a.rmsPx,b.rmsPx,edge)
    }
}
