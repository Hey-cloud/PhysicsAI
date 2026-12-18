package org.physicsai.core

import kotlin.math.*

/**
 * Local sensitivity of a single selected projection solution. Independent 0.5 px
 * noise in each observed coordinate is a scenario, never a measured camera noise.
 * Conditional on the printed geometry, intrinsics and the chosen pose branch.
 */
data class PoseSpread(val positionMm: Vec3,val rotationRad: Vec3)

object PoseSensitivity {
    const val MODEL="corner-linear/1"
    const val NOISE_PX=.5
    private val axes=listOf(Vec3(1.0,.0,.0),Vec3(.0,1.0,.0),Vec3(.0,.0,1.0))

    fun project(p: Vec3,c: CameraProfile): Point {
        require(p.z>0)
        val x=p.x/p.z
        val y=p.y/p.z
        val s=x*x+y*y
        val (k1,k2,p1,p2)=c.distortion
        val radial=1+s*(k1+s*k2)
        return Point(c.cx+c.fx*(x*radial+2*p1*x*y+p2*(s+2*x*x)),
            c.cy+c.fy*(y*radial+2*p2*x*y+p1*(s+2*y*y)))
    }

    // Rows are pixel coordinates. Columns are translation and small active
    // rotations around the printed centre, expressed in the raw camera axes.
    private fun jacobian(profile: CameraProfile,pose: Pose3,target: Fiducial): Array<DoubleArray> {
        val points=target.corners().map(pose.rotation::rotate)
        val j=Array(points.size*2) { DoubleArray(6) }
        for (k in 0..5) {
            val step=if (k<3) 1e-3 else 1e-6
            val delta=axes[k%3]*step
            val turn=Attitude.exp(delta)
            for ((i,offset) in points.withIndex()) {
                val centre=pose.position
                val a=project(centre+if (k<3) offset+delta else turn.rotate(offset),profile)
                val b=project(centre+if (k<3) offset-delta else turn.inverse().rotate(offset),profile)
                j[i*2][k]=(a.x-b.x)/(2*step)
                j[i*2+1][k]=(a.y-b.y)/(2*step)
            }
        }
        return j
    }

    // JᵀJ = LLᵀ. Columns of L⁻ᵀ scaled by the assumed noise form a
    // square root of the covariance. Reject poorly determined directions.
    private fun directions(j: Array<DoubleArray>): List<Pair<Vec3,Vec3>>? {
        val l=Array(6) { DoubleArray(6) }
        for (i in 0..5) for (k in 0..i) {
            val product=j.sumOf { it[i]*it[k] }
            val remainder=product-(0 until k).sumOf { l[i][it]*l[k][it] }
            if (i==k && (!remainder.isFinite() || remainder<=max(1e-14,product*1e-9))) return null
            l[i][k]=if (i==k) sqrt(remainder) else remainder/l[k][k]
        }
        return List(6) { k ->
            val d=DoubleArray(6)
            for (i in 5 downTo 0) {
                val rhs=if (i==k) NOISE_PX else .0
                d[i]=(rhs-(i+1..5).sumOf { l[it][i]*d[it] })/l[i][i]
            }
            Vec3(d[0],d[1],d[2]) to Vec3(d[3],d[4],d[5])
        }
    }

    fun estimate(profile: CameraProfile,target: Fiducial,frame: PoseFrame,noisePx: Double=NOISE_PX): PoseSpread? {
        require(noisePx in .05..3.0)
        val lid=frame.lid ?: return null
        if (target==Fiducial.TABLE || lid.pixels.size!=4*target.ids.size) return null
        val samples=directions(jacobian(profile,lid.pose,target))?.toMutableList() ?: return null
        val base=frame.reference?.pose
        if (base!=null) {
            val reference=directions(jacobian(profile,base,Fiducial.TABLE)) ?: return null
            val arm=lid.pose.position-base.position
            // d[Rᵀ(t_lid - t_ref)] = Rᵀ(dt_lid - dt_ref + arm × dθ_ref).
            for ((dt,dr) in reference) samples+=(arm.cross(dr)-dt) to dr*(-1.0)
        }
        val rotate=base?.rotation?.inverse() ?: Attitude.IDENTITY
        fun rms(values: List<Vec3>): Vec3 {
            val local=values.map(rotate::rotate)
            return Vec3(sqrt(local.sumOf { it.x*it.x }),sqrt(local.sumOf { it.y*it.y }),
                sqrt(local.sumOf { it.z*it.z }))
        }
        return PoseSpread(rms(samples.map { it.first })*(noisePx/NOISE_PX),rms(samples.map { it.second })*(noisePx/NOISE_PX))
    }
}
