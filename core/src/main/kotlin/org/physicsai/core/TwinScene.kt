package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*
import kotlinx.serialization.json.*
import java.io.InputStream

enum class Solid(val label: String) {
    BOX("Box"), CUBE("Cube"), BALL("Sphere"), CYLINDER("Cylinder"), CAPSULE("Capsule"), TRAY("Open tray");
    val round get() = this in listOf(BALL,CYLINDER,CAPSULE)
}
enum class MaterialPreset(val label: String, val density: Double) {
    FOAM("Foam",80.0), WOOD("Wood",600.0), POLYMER("Plastic",1100.0), METAL("Metal",2700.0)
}

data class SpacePoint(val x: Double,val y: Double,val z: Double)

@Serializable
data class TwinBody(
    val shape: Solid = Solid.BOX,
    val width: Int = 120, val depth: Int = 80, val height: Int = 100,
    val x: Int = 0, val y: Int = 0, val lift: Int = 0, val turn: Int = 0,
    val material: MaterialPreset = MaterialPreset.WOOD, val grams: Int? = null,
    val parent: Int? = null
) {
    init {
        require(listOf(width,depth,height).all { it in 20..600 })
        require(x in -500..500 && y in -500..500 && lift in 0..600 && turn in -180..180)
        require(grams == null || grams in 1..20000)
    }
    // Distances in mm. Capsule height control is the straight section between its two hemispheres.
    val radius get() = width/2.0
    val span get() = if (shape.round || shape==Solid.CUBE) width else depth
    val tall get() = when (shape) {
        Solid.CUBE, Solid.BALL -> width
        Solid.CAPSULE -> width+height
        else -> height
    }
    val cavity get() = if (shape == Solid.TRAY) (width-8.0)*(depth-8.0)*(height-4.0) else 0.0
    val solidVolume get() = when (shape) {
        Solid.CYLINDER -> PI*radius*radius*tall
        Solid.BALL -> 4*PI*radius.pow(3)/3
        Solid.CAPSULE -> PI*radius*radius*(height+4*radius/3)
        else -> width.toDouble()*span*tall - cavity
    }
    val massKg get() = grams?.div(1000.0) ?: material.density*solidVolume*1e-9
    val centerHeight get() = lift+tall/2.0-2*cavity/solidVolume
    val center get() = SpacePoint(x.toDouble(),y.toDouble(),centerHeight)
    val fallTime get() = sqrt(2*lift*.001/9.81)
    fun duringFall(fraction: Double): TwinBody {
        require(fraction in 0.0..1.0)
        return copy(lift=(lift*(1-fraction*fraction)).roundToInt())
    }

    private fun at(dx: Double, dy: Double, z: Double): SpacePoint {
        val a = Math.toRadians(turn.toDouble())
        return SpacePoint(x+dx*cos(a)-dy*sin(a), y+dx*sin(a)+dy*cos(a), lift+z)
    }
    private fun rectangle(inset: Double,z: Double): List<SpacePoint> {
        val a = width*.5-inset
        val b = span*.5-inset
        return listOf(at(-a,-b,z),at(a,-b,z),at(a,b,z),at(-a,b,z),at(-a,-b,z))
    }
    private fun ring(z: Double) = (0..40).map { i ->
        val a = i*PI/20
        at(radius*cos(a),radius*sin(a),z)
    }
    fun footprint() = if (shape.round) ring(0.0) else rectangle(0.0,0.0)

    /** Ordered line strips for an orthographic wireframe. */
    fun edges(): List<List<SpacePoint>> = buildList {
        val h = tall.toDouble()
        if (!shape.round) {
            fun wall(inset: Double, bottom: Double) {
                val base = rectangle(inset,bottom)
                val top = rectangle(inset,h)
                add(base)
                add(top)
                repeat(4) { add(listOf(base[it],top[it])) }
            }
            wall(0.0,0.0)
            if (shape == Solid.TRAY) wall(4.0,4.0)
        } else if (shape == Solid.CYLINDER) {
            val low = ring(0.0)
            val high = ring(h)
            add(low)
            add(high)
            for (i in 0..30 step 10) add(listOf(low[i],high[i]))
        } else {
            add(ring(radius))
            if (shape == Solid.CAPSULE) add(ring(h-radius))
            repeat(4) { j ->
                val phi = j*PI/4
                add(buildList {
                    for (side in 0..1) for (k in 0..20) {
                        val a = PI*(side+k/20.0)
                        val r = radius*cos(a)
                        add(at(r*cos(phi),r*sin(phi),(if (side==0) h-radius else radius)+radius*sin(a)))
                    }
                    add(first())
                })
            }
        }
    }
}

@Serializable
data class TwinScene(val bodies: List<TwinBody>,val model: String = "uniform-solids/1") {
    init {
        require(model == "uniform-solids/1" && bodies.size in 1..6)
        // Earlier indices only. Even imported groups cannot contain a cycle.
        bodies.forEachIndexed { i,b -> require(b.parent == null || b.parent in 0 until i) }
    }
    fun encode() = Json.encodeToString(serializer(),this)
    companion object {
        fun decode(text: String) = Json.decodeFromString(serializer(),text)
        fun read(input: InputStream,check: ()->Unit = {}): TwinScene {
            val doc = StudyExchange.boundedDocument(input,check)
            val schema = doc.getValue("schema").jsonPrimitive.int
            require(schema in 7..9)
            val data = doc.getValue("scene").jsonObject
            require(data.getValue("bodies").jsonArray.size in 1..6)
            require(data.getValue("model").jsonPrimitive.content == "uniform-solids/1")
            return Json.decodeFromJsonElement(serializer(),data).also { scene ->
                require(schema>=8 || scene.bodies.all { it.parent==null })
            }
        }
    }
    val totalKg get() = bodies.sumOf { it.massKg }
    val center: SpacePoint get() {
        fun mean(f: (SpacePoint)->Double) = bodies.sumOf { f(it.center)*it.massKg }/totalKg
        return SpacePoint(mean { it.x },mean { it.y },mean { it.z })
    }
    fun replace(index: Int,body: TwinBody) = copy(bodies=bodies.toMutableList().also { it[index]=body })
    fun append(body: TwinBody) = copy(bodies=bodies+body)
    fun remove(index: Int): TwinScene {
        val ancestor = bodies[index].parent
        return copy(bodies=bodies.mapIndexedNotNull { i,b ->
            when {
                i==index -> null
                b.parent==index -> b.copy(parent=ancestor)
                b.parent!=null && b.parent>index -> b.copy(parent=b.parent-1)
                else -> b
            }
        })
    }

    fun branch(index: Int): Set<Int> {
        require(index in bodies.indices)
        val members = mutableSetOf(index)
        bodies.forEachIndexed { i,b -> if (b.parent in members) members.add(i) }
        return members
    }

    /** Quarter turns about the selected center preserve all mm offsets exactly.
     * Reject the entire edit if even one member would leave the workspace. */
    fun moveBranch(index: Int, dx: Int, dy: Int, dz: Int, quarters: Int): TwinScene? {
        require(quarters in -2..2)
        if (dx !in -1000..1000 || dy !in -1000..1000 || dz !in -600..600) return null
        val members = branch(index)
        val root = bodies[index]
        val moved = bodies.mapIndexed { i,b ->
            if (i !in members) return@mapIndexed b
            var x = b.x-root.x
            var y = b.y-root.y
            repeat(quarters.mod(4)) { val old=x; x=-y; y=old }
            x += root.x+dx
            y += root.y+dy
            val lift = b.lift+dz
            if (x !in -500..500 || y !in -500..500 || lift !in 0..600) return null
            val turn = if (quarters==0) b.turn else (b.turn+quarters*90+180).mod(360)-180
            b.copy(x=x,y=y,lift=lift,turn=turn)
        }
        return copy(bodies=moved)
    }

    /** Plan view anchored by a real reference. Heights cannot be inferred from this overlay. */
    fun plan(scale: Calibration): List<List<Point>> = bodies.map { body ->
        body.footprint().map { scale.mapPlane(it.x,it.y) }
    }
}

fun Calibration.mapPlane(xMm: Double,yMm: Double): Point {
    val dx = (second.x-first.x)/(1000*metres)
    val dy = (second.y-first.y)/(1000*metres)
    return Point(first.x+xMm*dx+yMm*dy,first.y+xMm*dy-yMm*dx)
}

fun SpacePoint.project(azimuth: Double,elevation: Double): Point {
    val a = Math.toRadians(azimuth)
    val e = Math.toRadians(elevation)
    return Point(x*cos(a)-y*sin(a),-(x*sin(a)+y*cos(a))*sin(e)-z*cos(e))
}
