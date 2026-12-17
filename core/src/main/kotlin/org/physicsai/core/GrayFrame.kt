package org.physicsai.core

import java.util.Base64
import kotlinx.serialization.Serializable

/** Small, local-only luma sample linked to an accepted camera position. */
@Serializable
data class GrayFrame(
    val sampleIndex: Int,
    val width: Int,
    val height: Int,
    private val luma64: String
) {
    init {
        require(sampleIndex in 0..599 && width in 1..SIDE && height in 1..SIDE)
        require(luma64.length == ((width * height + 2) / 3) * 4)
    }
    fun bytes() = Base64.getDecoder().decode(luma64).also { require(it.size == width * height) }
    override fun toString() = "GrayFrame($sampleIndex, $width x $height)"

    companion object {
        const val SIDE = 128
        const val LIMIT = 31
        const val PERIOD_NS = 500_000_000L
        fun from(index: Int, width: Int, height: Int, data: ByteArray): GrayFrame {
            require(width in 1..SIDE && height in 1..SIDE && data.size == width * height)
            return GrayFrame(index, width, height, Base64.getEncoder().encodeToString(data))
        }
    }
}
