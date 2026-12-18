package org.physicsai.core

import org.junit.Assert.*
import org.junit.Test

class PlaneMapTest {
    private val rectangle = listOf(Point(10.0,20.0),Point(410.0,20.0),Point(410.0,220.0),Point(10.0,220.0))
    private val map = requireNotNull(PlaneMap.fit(200,100,rectangle))

    @Test fun knownPerspectiveProjectionAndInverse() {
        // Synthetic pinhole geometry with a receding horizontal plane.
        fun camera(p: Point): Point {
            val z = 300+p.y
            return Point(400+400*p.x/z,200+30000/z)
        }
        val corners = listOf(Point(-200.0,100.0),Point(200.0,100.0),Point(200.0,-100.0),Point(-200.0,-100.0))
        val plane = requireNotNull(PlaneMap.fit(400,200,corners.map(::camera)))
        for (i in -10..10) for (j in -10..10) {
            val mm = Point(i*20.0,j*10.0)
            assertEquals(0.0,camera(mm).distance(plane.pixel(mm)!!),1e-9)
            assertEquals(0.0,mm.distance(plane.surface(camera(mm))!!),1e-9)
        }
        val a = plane.surface(camera(Point(25.0,10.0)))!!
        val b = plane.surface(camera(Point(-5.0,50.0)))!!
        assertEquals(50.0,a.distance(b),1e-9)
    }

    @Test fun neverExtrapolateOrInventEdges() {
        assertNull(map.surface(Point(0.0,50.0)))
        assertNull(map.surface(Point(Double.NaN,10.0)))
        assertNull(map.pixel(Point(100.01,0.0)))
        assertEquals(Point(210.0,120.0),map.pixel(Point(.0,.0)))
        assertEquals(22,map.grid().size)
        val scene = TwinScene(listOf(TwinBody(width=300,depth=40),TwinBody(x=400)))
        val edges = map.outlines(scene)
        assertEquals(2,edges.size)
        edges.forEach { (a,b) -> assertEquals(400.0,a.distance(b),1e-9) }
        Solid.entries.forEach { shape ->
            val turned = TwinBody(shape=shape,width=90,turn=25,x=98)
            val parts = map.outlines(TwinScene(listOf(turned)))
            assertTrue(parts.isNotEmpty())
            assertTrue(parts.all { (a,b) -> map.surface(a)!=null && map.surface(b)!=null })
        }
    }

    @Test fun rejectUnstableAndFoldedRegions() {
        val (a,b,c,d) = rectangle
        for (bad in listOf(listOf(a,b,c),listOf(a,a,c,d),listOf(a,c,b,d),listOf(d,c,b,a),
            listOf(a,b,Point(20.0,21.0),d),listOf(a,Point(Double.NaN,.0),c,d),
            listOf(a,Point(45.0,20.0),c,d))) assertNull(PlaneMap.fit(200,100,bad))
        assertNull(PlaneMap.fit(0,100,rectangle))
    }
}
