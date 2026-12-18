package org.physicsai.core

import kotlinx.serialization.Serializable

/** Image statistics, not a physical exposure reading or a calibrated blur classifier. */
@Serializable
data class PatchQuality(val meanY: Double,val extremeFraction: Double,val gradientRms: Double) {
    init { require(meanY in .0..255.0 && extremeFraction in .0..1.0 && gradientRms in .0..255.0) }

    fun warning(reference: PatchQuality): String? = when {
        extremeFraction>=.40 -> "Many dark or bright pixels. Check lighting and contrast."
        gradientRms<reference.gradientRms*.55 -> "Edge strength dropped. Check focus, motion blur or contrast."
        else -> null
    }

    companion object {
        fun read(f: Luma,m: Match): PatchQuality {
            var sum=0
            var extreme=0
            var energy=0
            for (j in -8..8) for (i in -8..8) {
                val x=m.x+i
                val y=m.y+j
                val v=f[x,y]
                sum+=v
                if (v<=16 || v>=235) extreme++
                if (i> -8) { val d=v-f[x-1,y]; energy+=d*d }
                if (j> -8) { val d=v-f[x,y-1]; energy+=d*d }
            }
            return PatchQuality(sum/289.0,extreme/289.0,kotlin.math.sqrt(energy/544.0))
        }
    }
}
