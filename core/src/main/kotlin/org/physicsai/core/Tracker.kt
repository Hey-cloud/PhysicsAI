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
class Tracker : PointTracker {
    override val id = "zncc17/1"
    override fun start(f: Luma,x: Int,y: Int,ns: Long) = select(f,x,y)
    override fun follow(f: Luma,ns: Long) = next(f)
    private val template = DoubleArray(SIDE * SIDE)
    private var previous: Match? = null
    private var energy = 0.0
    private var selected = false
    override fun clear() {
        selected=false
        previous=null
        template.fill(0.0)
        scores.fill(0.0)
    }
    private fun inside(f: Luma, x: Int, y: Int) =
        x in RADIUS until f.width - RADIUS && y in RADIUS until f.height - RADIUS

    fun select(f: Luma, x: Int, y: Int): Match? {
        previous = null
        selected = false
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
        selected = true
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

    private val scores = DoubleArray(2 * (SEARCH * 2 + 1) * (SEARCH * 2 + 1))
    fun next(f: Luma): Match? {
        return search(f,previous ?: return null,0,0)
    }

    /** Search both the last location and optional motion projection. A competing peak
     * in either window vetoes the match. Overlap is evaluated once. */
    internal fun search(f: Luma,p: Match,dx: Int,dy: Int): Match? {
        if (!selected) return null
        previous = null // A failed match requires a new selection.
        var best = -1.0
        var bx = 0
        var by = 0
        var k = 0
        val windows = if (dx==0 && dy==0) 1 else 2
        for (w in 0 until windows) for (y in p.y+w*dy-SEARCH..p.y+w*dy+SEARCH)
            for (x in p.x+w*dx-SEARCH..p.x+w*dx+SEARCH) {
            if (w==1 && abs(x-p.x)<=SEARCH && abs(y-p.y)<=SEARCH) continue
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
        for (w in 0 until windows) for (y in p.y+w*dy-SEARCH..p.y+w*dy+SEARCH)
            for (x in p.x+w*dx-SEARCH..p.x+w*dx+SEARCH) {
            if (w==1 && abs(x-p.x)<=SEARCH && abs(y-p.y)<=SEARCH) continue
            val score = scores[k++]
            if ((abs(x - bx) > 4 || abs(y - by) > 4) && score > best - 0.06) return null
        }
        return Match(bx, by, best).also { previous = it }
    }

    /** Strict local search around projected alternatives. It never restarts the measured trajectory. */
    override fun candidate(f: Luma, centers: List<Point>): Match? {
        if (!selected || centers.size !in 1..4) return null
        var best: Match? = null
        val peaks = ArrayList<Match>()
        for (center in centers) {
            if (!center.finite || center.x !in 0.0..f.width.toDouble() || center.y !in 0.0..f.height.toDouble()) continue
            val cx = center.x.roundToInt()
            val cy = center.y.roundToInt()
            for (y in cy - 9..cy + 9) for (x in cx - 9..cx + 9) {
                if (!inside(f, x, y)) continue
                val score = correlation(f, x, y)
                if (score < .84) continue
                val m = Match(x, y, score)
                peaks += m
                if (score > (best?.score ?: -1.0)) best = m
            }
        }
        val peak = best ?: return null
        if (peak.score < .92 || peaks.any {
                (abs(it.x - peak.x) > 4 || abs(it.y - peak.y) > 4) && it.score >= peak.score - .08
            }) return null
        return peak
    }

    companion object {
        private const val SIDE = 17
        private const val RADIUS = SIDE / 2
        private const val SEARCH = 16
    }
}
