package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class TwinTest {
    @Test fun volumeMassAndUniformCenters() {
        val cube = TwinBody(Solid.CUBE,100)
        assertEquals(.6,cube.massKg,1e-12)
        assertEquals(50.0,cube.center.z,1e-12)
        val ball = cube.copy(shape=Solid.BALL)
        assertEquals(PI/6*1e6,ball.solidVolume,1e-8)
        val tube = cube.copy(shape=Solid.CYLINDER)
        assertEquals(PI*2500*100,tube.solidVolume,1e-8)
        assertEquals(tube.solidVolume+ball.solidVolume,ball.copy(shape=Solid.CAPSULE).solidVolume,1e-8)
        val tray = cube.copy(shape=Solid.TRAY,depth=100)
        assertEquals(1e6-92*92*96,tray.solidVolume,1e-8)
        assertTrue(tray.center.z in 0.0..49.0)
        val pair = TwinScene(listOf(cube.copy(grams=1000),cube.copy(grams=3000,x=200)))
        assertEquals(SpacePoint(150.0,.0,50.0),pair.center)
    }

    @Test fun poseAndProjectInReferenceCoordinates() {
        val body = TwinBody(width=100,depth=40,x=200,y=50,turn=90)
        val reference = Calibration(Point(150.0,100.0),Point(150.0,200.0),.1)
        val corner = TwinScene(listOf(body)).plan(reference).single().first()
        assertEquals(150.0,corner.x,1e-9)
        assertEquals(320.0,corner.y,1e-9)
        assertEquals(reference.second,reference.mapPlane(100.0,0.0))
        assertEquals(-50.0,body.center.project(0.0,90.0).y,1e-8)
        assertEquals(-50.0,body.center.project(0.0,0.0).y,1e-8)
        for (kind in Solid.entries) {
            val b = body.copy(shape=kind,lift=100)
            val points = b.edges().flatten()
            assertEquals(100.0,points.minOf { it.z },1e-8)
            assertEquals(100.0+b.tall,points.maxOf { it.z },1e-8)
            assertTrue(points.all { it.project(45.0,15.0).finite })
        }
    }

    @Test fun analyticFallAndEditsDoNotMutateTemplate() {
        val b = TwinBody(lift=400)
        assertEquals(.4,.5*9.81*b.fallTime.pow(2),1e-10)
        assertEquals(300,b.duringFall(.5).lift)
        assertEquals(0,b.duringFall(1.0).lift)
        assertFails { b.duringFall(1.1) }
        val scene = TwinScene(listOf(b))
        assertEquals(scene,scene.append(b.copy(x=200)).remove(1))
        assertEquals(400,scene.bodies[0].lift)
        assertFails { scene.remove(0) }
        assertFails { TwinScene(List(7) { b }) }
        assertFails { b.copy(grams=0) }
        assertFails { b.copy(width=-1) }
    }

    @Test fun boundedSceneImportAndBackwardCompatibility() {
        val model = TwinScene(Solid.entries.map { TwinBody(it) })
        val r = Record("Template","notes",1,scene=model)
        assertEquals(model,TwinScene.read(r.encode().byteInputStream()))
        assertEquals(r,Record.read(r.encode()))
        assertEquals(model,TwinScene.decode(model.encode()))
        assertFails { r.copy(schema=6) }
        assertFails { TwinScene.read(r.encode().replace("uniform-solids/1","bad").byteInputStream()) }
        assertFails { TwinScene.read(Record("Note","",1).encode().byteInputStream()) }
    }
}
