package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

/** Native unrotated Y plane, not PreviewView coordinates. No hardware serial. */
@Serializable
data class CameraStream(
    val lens: String, val width: Int, val height: Int, val rotation: Int, val zoom: Double,
    val crop: List<Int>, val sensorToImage: List<Float>
) {
    init {
        require(lens.isNotBlank() && lens.length<=80 && width in 160..8192 && height in 120..8192)
        require(rotation in setOf(0,90,180,270) && zoom in .1..100.0)
        require(crop.size==4 && crop[0] in 0 until crop[2] && crop[1] in 0 until crop[3])
        require(crop[2]<=width && crop[3]<=height)
        require(sensorToImage.size==9 && sensorToImage.all { it.isFinite() })
        require(abs(sensorToImage[0]*sensorToImage[4]-sensorToImage[3]*sensorToImage[1])>1e-10)
    }
    fun inside(p: Point, margin: Int=0) = p.x>=crop[0]+margin && p.y>=crop[1]+margin &&
        p.x<crop[2]-margin && p.y<crop[3]-margin
}

/** Brown–Conrady camera with fixed zero k3. Intrinsics are in raw buffer pixels. */
@Serializable
data class CameraProfile(
    val stream: CameraStream, val createdMs: Long,
    val fx: Double, val fy: Double, val cx: Double, val cy: Double,
    val distortion: List<Double>, val fitRms: Double, val fitErrors: List<Double>,
    val checkErrors: List<Double>, val coverage: Double,
    val model: String = MODEL
) {
    init {
        require(model==MODEL && createdMs>0)
        val size=max(stream.width,stream.height).toDouble()
        require(fx in size*.25..size*4 && fy in size*.25..size*4 && fx/fy in .90..1.10)
        require(cx/stream.width in .25.. .75 && cy/stream.height in .25.. .75)
        require(distortion.size==5 && distortion.last()==.0)
        val (k1,k2,p1,p2)=distortion
        require(abs(k1)<=1.5 && abs(k2)<=2.0 && abs(p1)<=.05 && abs(p2)<=.05)
        // Reject radial folds inside the visible image.
        val r2=(max(cx,stream.width-cx)/fx).pow(2)+(max(cy,stream.height-cy)/fy).pow(2)
        for (i in 0..32) {
            val s=r2*i/32
            require(1+3*k1*s+5*k2*s*s>.1)
        }
        require(fitRms in .0..1.0 && coverage in .12..1.0)
        require(fitErrors.size in 10..18 && fitErrors.all { it in .0..1.6 })
        require(checkErrors.size==2 && checkErrors.all { it in .0..1.5 })
    }
    val id get() = "rear-$createdMs"
    val worstCheck get() = checkErrors.max()
    companion object { const val MODEL = "checker-8x6/1" }
}

/** Diverse complete board views, followed by two views reserved solely for checking. */
object Checker {
    const val COLS=8
    const val ROWS=6
    const val SIDE_MM=20
    const val REQUIRED=12
    const val LIMIT=20

    fun issue(stream: CameraStream, frames: List<List<Point>>, points: List<Point>): String? {
        if (frames.size>=LIMIT) return "View limit reached. Solve or reset."
        if (points.size!=COLS*ROWS || points.any { !stream.inside(it,6) })
            return "Show all 9 × 7 squares and their white border."
        if ((0 until ROWS).any { r -> (1 until COLS).any { c ->
                val i=r*COLS+c
                points[i].distance(points[i-1])<8
            }} || (COLS until points.size).any { points[it].distance(points[it-COLS])<8 })
            return "Squares are too small. Move the board closer."
        val threshold=min(stream.width,stream.height)*.045
        if (frames.any { old ->
            fun distance(reverse: Boolean) = points.indices.sumOf {
                old[it].distance(points[if (reverse) points.lastIndex-it else it]).pow(2)
            }/points.size
            min(distance(false),distance(true))<threshold*threshold
        }) return "Similar view already kept. Shift the board or change its tilt."
        return null
    }

    fun coverage(stream: CameraStream, frames: List<List<Point>>): Double {
        val p=frames.flatten()
        if (p.isEmpty()) return .0
        return (p.maxOf { it.x }-p.minOf { it.x })*(p.maxOf { it.y }-p.minOf { it.y })/
            (stream.width.toDouble()*stream.height)
    }

    fun canRecheck(stream: CameraStream,p: List<Point>): Boolean {
        if (issue(stream,emptyList(),p)!=null || coverage(stream,listOf(p))<.06) return false
        fun tilted(a: Double,b: Double)=max(a,b)>1.06*min(a,b)
        return tilted(p[0].distance(p[40]),p[7].distance(p[47])) ||
            tilted(p[0].distance(p[7]),p[40].distance(p[47]))
    }

    fun checkTraining(stream: CameraStream, training: List<List<Point>>) {
        require(training.size in 10..18)
        require(coverage(stream,training)>=.12) { "Move the board toward different image corners." }
        fun ratio(a: Double,b: Double)=max(a,b)/min(a,b)
        val across=training.count { p -> ratio(p[0].distance(p[40]),p[7].distance(p[47]))>1.06 }
        val down=training.count { p -> ratio(p[0].distance(p[7]),p[40].distance(p[47]))>1.06 }
        require(across>=2 && down>=2) { "Add tilted views around both board axes, then two new check views." }
    }
}
