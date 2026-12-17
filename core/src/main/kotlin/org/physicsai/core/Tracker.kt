package org.physicsai.core

import java.nio.ByteBuffer
import kotlin.math.*

/** Borrowed Y plane. Valid only until the caller closes the camera frame. */
class Luma(val width: Int, val height: Int, private val stride: Int, private val data: ByteBuffer) {
    private val start = data.position()
    init {
        require(width > 0 && height > 0 && stride >= width)
        require(data.remaining() >= stride.toLong() * (height - 1) + width)
    }
    operator fun get(x: Int, y: Int) = data.get(start + y * stride + x).toInt() and 255
}

data class Match(val x: Int, val y: Int, val score: Double)

/** Single-threaded, fixed-template normalized cross-correlation. No frame retained. */
class Tracker {
    private val template = DoubleArray(SIDE * SIDE)
    private var previous: Match? = null
    private var energy = 0.0
    private fun inside(f: Luma, x: Int, y: Int) =
        x in RADIUS until f.width - RADIUS && y in RADIUS until f.height - RADIUS

    fun select(f: Luma, x: Int, y: Int): Match? {
        previous = null
        if (!inside(f, x, y)) return null
        var k = 0
        for (j in -RADIUS..RADIUS) for (i in -RADIUS..RADIUS)
            template[k++] = f[x + i, y + j].toDouble()
        val mean = template.average()
        energy = 0.0
        for (i in template.indices) {
            template[i] -= mean
            energy += template[i] * template[i]
        }
        if (energy < template.size * 64.0) return null
        return Match(x, y, 1.0).also { previous = it }
    }

    private fun correlation(f: Luma, x: Int, y: Int): Double {
        var sum = 0
        var squares = 0
        var cross = 0.0
        var k = 0
        for (j in -RADIUS..RADIUS) for (i in -RADIUS..RADIUS) {
            val v = f[x + i, y + j]
            sum += v
            squares += v * v
            cross += template[k++] * v
        }
        val spread = squares - sum.toDouble() * sum / template.size
        return if (spread < template.size * 16.0) -1.0
        else (cross / sqrt(energy * spread)).coerceIn(-1.0, 1.0)
    }

    private val scores = DoubleArray((SEARCH * 2 + 1) * (SEARCH * 2 + 1))
    fun next(f: Luma): Match? {
        val p = previous ?: return null
        previous = null // A failed match requires a new selection.
        var best = -1.0
        var bx = 0
        var by = 0
        var k = 0
        for (y in p.y - SEARCH..p.y + SEARCH) for (x in p.x - SEARCH..p.x + SEARCH) {
            val score = if (inside(f, x, y)) correlation(f, x, y) else -1.0
            scores[k++] = score
            if (score > best) {
                best = score
                bx = x
                by = y
            }
        }
        if (best < Motion.MIN_MATCH) return null
        k = 0
        for (y in p.y - SEARCH..p.y + SEARCH) for (x in p.x - SEARCH..p.x + SEARCH) {
            val score = scores[k++]
            if ((abs(x - bx) > 4 || abs(y - by) > 4) && score > best - 0.06) return null
        }
        return Match(bx, by, best).also { previous = it }
    }

    companion object {
        private const val SIDE = 17
        private const val RADIUS = SIDE / 2
        private const val SEARCH = 16
    }
}
