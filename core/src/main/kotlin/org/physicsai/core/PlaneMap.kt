package org.physicsai.core

import kotlin.math.abs

/** Homography of a stationary rectangle. Corners run clockwise in y-down preview
 * pixels from top left. Scene millimetres are centred, +x right, +y up.
 * No depth, intrinsics or camera pose are inferred. */
class PlaneMap private constructor(
    val width: Int, val depth: Int, private val origin: Point,
    private val col: Point, private val row: Point, private val g: Double, private val h: Double
) {
    companion object {
        fun fit(width: Int, depth: Int, corners: List<Point>): PlaneMap? {
            if (width !in 10..10000 || depth !in 10..10000 || corners.size != 4 ||
                corners.any { it.x !in 0.0..65536.0 || it.y !in 0.0..65536.0 }) return null
            for (i in corners.indices) {
                val a = corners[i]
                val b = corners[(i+1)%4]
                val c = corners[(i+2)%4]
                val turn = (b-a) cross (c-b)
                // Reject tiny, folded and near-collinear patches before division.
                if (a.distance(b) < 32 || turn < 1024 || turn < .12*a.distance(b)*b.distance(c)) return null
            }
            val (a,b,c,d) = corners
            val u = b-c
            val v = d-c
            val k = (a-b)-(d-c)
            val det = u cross v
            val g = (k cross v)/det
            val h = (u cross k)/det
            // The denominator is affine. Its extrema on the rectangle occur at corners.
            val weights = listOf(1.0,1+g,1+h,1+g+h)
            if (weights.min() <= 0 || weights.max() > 8*weights.min()) return null
            return PlaneMap(width,depth,a,b*(1+g)-a,d*(1+h)-a,g,h)
        }
    }

    fun pixel(mm: Point): Point? {
        val u = .5+mm.x/width
        val v = .5-mm.y/depth
        if (u !in 0.0..1.0 || v !in 0.0..1.0) return null
        return (origin+col*u+row*v)*(1/(1+u*g+v*h))
    }

    fun surface(px: Point): Point? {
        if (!px.finite) return null
        val a = col-px*g
        val b = row-px*h
        val det = a cross b
        if (abs(det)<1e-9) return null
        val u = ((px-origin) cross b)/det
        val v = (a cross (px-origin))/det
        if (u !in -1e-9..1.000000001 || v !in -1e-9..1.000000001) return null
        return Point((u.coerceIn(0.0,1.0)-.5)*width,(.5-v.coerceIn(0.0,1.0))*depth)
    }

    /** Intersect each segment with the reference in scene coordinates before projecting.
     * Joining the remaining vertices instead would create spurious diagonals. */
    private fun clip(a: Point,b: Point): Pair<Point,Point>? {
        var low = 0.0
        var high = 1.0
        val delta = b-a
        fun limit(start: Double, step: Double, half: Double): Boolean {
            if (step == 0.0) return abs(start) <= half
            val p = (-half-start)/step
            val q = (half-start)/step
            low = maxOf(low,minOf(p,q))
            high = minOf(high,maxOf(p,q))
            return low < high
        }
        val x = width*.5
        val y = depth*.5
        if (!limit(a.x,delta.x,x) || !limit(a.y,delta.y,y)) return null
        fun endpoint(p: Point) = checkNotNull(pixel(Point(p.x.coerceIn(-x,x),p.y.coerceIn(-y,y))))
        return endpoint(a+delta*low) to endpoint(a+delta*high)
    }

    fun outlines(scene: TwinScene): List<Pair<Point,Point>> = scene.bodies.flatMap { body ->
        body.footprint().map { Point(it.x,it.y) }.zipWithNext().mapNotNull { (a,b) -> clip(a,b) }
    }

    fun grid() = buildList {
        val x = width*.5
        val y = depth*.5
        for (i in -5..5) {
            val dx = i*x/5
            val dy = i*y/5
            add(checkNotNull(clip(Point(-x,dy),Point(x,dy))))
            add(checkNotNull(clip(Point(dx,-y),Point(dx,y))))
        }
    }
}

private operator fun Point.plus(p: Point) = Point(x+p.x,y+p.y)
private operator fun Point.minus(p: Point) = Point(x-p.x,y-p.y)
private operator fun Point.times(factor: Double) = Point(x*factor,y*factor)
private infix fun Point.cross(p: Point) = x*p.y-y*p.x
