package org.physicsai.core

import kotlinx.serialization.Serializable

/** The measured rectangle is on the lid, with +X along the user's first edge. */
@Serializable
data class LidPatch(val widthMm: Double,val depthMm: Double,val corners: List<Point>) {
    init {
        require(widthMm in 20.0..200.0 && depthMm in 20.0..200.0)
        require(corners.size==4 && corners.all { it.finite })
        for (i in corners.indices) {
            val a=corners[i]
            val b=corners[(i+1)%4]
            val c=corners[(i+2)%4]
            require(a.distance(b)>=48) { "Each edge needs at least 48 image pixels." }
            require((b.x-a.x)*(c.y-b.y)-(b.y-a.y)*(c.x-b.x)>1200) {
                "Select four clockwise corners without crossing edges."
            }
        }
    }
    fun geometry()=listOf(-1 to -1,1 to -1,1 to 1,-1 to 1).map { (x,y) ->
        Vec3(widthMm*x/2,depthMm*y/2,.0)
    }
    companion object { const val MODEL="texture-lk-ippe/1" }
}

@Serializable
data class FlowFit(val inliers: Int,val initial: Int,val backwardRmsPx: Double,val appearance: Double) {
    init {
        require(initial in 12..96 && inliers in 12..initial && inliers*3>=initial)
        require(backwardRmsPx in .0..1.21 && appearance in .62..1.0)
    }
}

val CameraStudy.schema get()=if (capture?.patch!=null || trial!=null || capture?.durationLimitSec!=null ||
    (capture?.frames?.size ?: 0)>240) 11 else 10
