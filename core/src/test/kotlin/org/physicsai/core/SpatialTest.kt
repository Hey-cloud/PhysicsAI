package org.physicsai.core

import kotlin.math.*
import kotlin.test.*

class SpatialTest {
    private val camera=CameraProfile(CameraStream("Synthetic",640,480,0,1.0,listOf(0,0,640,480),
        listOf(1f,0f,0f,0f,1f,0f,0f,0f,1f)),100,600.0,600.0,320.0,240.0,List(5){.0},.3,
        List(10){.3},listOf(.4,.5),.25)
    private val rig=CupRig(geometryMm=.0,placementMm=.0,materialSpread=.0,scalePercent=.0,tiltDeg=.0)
    private val setup=SpatialSetup(rig,DiePose(5,1,3),draws=16)
    private val zero=Vec3.ZERO
    private val home=Pose3(zero,Attitude.IDENTITY)
    private val body=DieBody(16.0,80.0,60.0,5.0,setup.pose,false,true,.3,.35)

    private fun study(move: Boolean=false,steps: Int=40): CameraStudy {
        val frames=List(steps+1) { i ->
            val s=if (move && i in 10..30) sin((i-10)*PI/20).pow(2) else .0
            val p=Pose3(Vec3(30*s,-18*s,450.0-50*s),Attitude.exp(Vec3(.42*s,-.4*s,.2*s)))
            val pixels=Fiducial.LID.corners().map { PoseSensitivity.project(p.transform(it),camera) }
            PoseFrame(i*30_000_000L,PoseHit(p,pixels,.1,.6,40.0))
        }
        return CameraStudy(camera,CupCapture(Fiducial.LID,false,1,frames,"Stopped by user"))
    }

    @Test fun mountTransformsVelocityAndBothRotationalAccelerationTerms() {
        val state=PhysicalState(1,Axes.CAMERA,home,zero,Vec3(.0,.0,2.0),zero,Vec3(.0,.0,3.0),
            Evidence("camera","test",.1,null,.5,null))
        val floor=state.atFloor(rig.copy(offsetXmm=50.0))
        assertEquals(.05,floor.pose!!.position.x,1e-10)
        assertEquals(.1,floor.velocity!!.y,1e-10)
        assertEquals(-.2,floor.acceleration!!.x,1e-10)
        assertEquals(.15,floor.acceleration!!.y,1e-10)
        assertEquals(.0,floor.inStart(floor.pose!!).pose!!.position.norm,1e-10)
        val observed=study().stateAt(10,rig,false)
        assertEquals(.512,observed.pose!!.position.z,1e-10)
        val spread=observed.evidence.localSpread!!.metres.z
        assertEquals(2*spread,study().stateAt(10,rig.copy(cornerSigmaPx=1.0),false).evidence.localSpread!!.metres.z,1e-10)
    }

    @Test fun interpolationAndRotatingContactSpeed() {
        val a=Waypoint(.0,Pose3(zero,Attitude.exp(Vec3(.0,.0,3.0))))
        val b=Waypoint(.05,Pose3(Vec3(.1,.0,.0),Attitude.exp(Vec3(.0,.0,-3.0))))
        val p=a.between(b,.5)
        assertEquals(.05,p.position.x,1e-10)
        assertEquals(PI,p.rotation.log().norm,1e-10)
        val wall=MovingWalls(home,Vec3(.0,.0,.1),Vec3(2.0,.0,.0))
        assertEquals(.3,wall.velocityAt(Vec3(.0,.1,.0)).z,1e-10)
    }

    @Test fun freeFallAndLegacyLevelContacts() {
        val wall=MovingWalls(home,zero,zero)
        val a=Cube(body,.0,.0,.0).apply { z=.046 }
        repeat(36) { assertTrue(a.spatial(1.0/720,wall)) }
        assertEquals(.046-4.905*.05*.05,a.z,1e-10)
        assertEquals(-9.81*.05,a.vz,1e-10)
        val b=Cube(body,.0,.0,.0).apply { z=.046 }
        repeat(36) { b.advance(1.0/720,.0,.0,.0,.0) }
        repeat(1500) {
            assertTrue(a.spatial(1.0/720,wall))
            assertTrue(b.advance(1.0/720,.0,.0,.0,.0))
        }
        assertTrue(a.settled && b.settled)
        assertEquals(b.upperFace,a.upperFace)
        assertEquals(.008,a.z,1e-9)
        assertEquals(.008,b.z,.0001)
    }

    @Test fun gravityStaysVerticalWhileContainerRollsOntoItsSide() {
        val wall=MovingWalls(Pose3(zero,Attitude.exp(Vec3(PI/2,.0,.0))),zero,zero)
        val a=Cube(body,.0,-.03,.0).apply { z=.0 }
        repeat(1200) { assertTrue(a.spatial(1.0/720,wall)) }
        assertEquals(-.032,a.z,.0005)
        assertEquals(-.03,a.y,.002)
    }

    @Test fun completeAccountingReproduciblePredictionAndOneReveal() {
        for (round in listOf(false,true)) {
            val c=setup.copy(rig=rig.copy(round=round))
            val fixed=SpatialDice.run(study(),c,now={2L})
            assertEquals(16,fixed.settled[4])
            assertEquals(5,fixed.leader)
            val alternative=SpatialDice.run(study(),c.copy(hz=1440),now={3L})
            assertEquals(fixed.settled,alternative.settled)
            val paired=fixed.compare(alternative)
            assertEquals(.0,paired.comparison!!.distance(fixed)!!,1e-12)
            assertFails { SpatialTrial(paired,2L) }
            assertFails { fixed.compare(alternative.copy(setup=alternative.setup.copy(seed=1))) }
            val s=study(true)
            val out=SpatialDice.run(s,c,now={2L})
            assertEquals(out,SpatialDice.run(s,c,now={2L}))
            assertEquals(16,out.resolved+out.unsettled+out.containment+out.numerical)
            val trial=SpatialTrial(out,3L)
            assertFails { trial.reveal(3,2L) }
            val scored=trial.reveal(3,4L)
            assertFails { scored.reveal(4,5L) }
            val record=Record("Synthetic","",1,schema=11,cameraStudy=s.copy(trial=scored))
            assertEquals(record,Record.read(record.encode()))
            assertFails { SpatialDice.run(record.cameraStudy!!,c) }
            assertNull(out.copy(settled=List(6){0},unsettled=16,numerical=0,containment=0).probabilities)
        }
    }

    @Test fun highAxisMotionUsesAllCoordinatesAndAutoCancellation() {
        val source=study(true)
        val path=SpatialPath.measured(source,rig,false)
        val mid=path.points[20].floor
        assertTrue(listOf(mid.rotation.v.x,mid.rotation.v.y,mid.rotation.v.z).all { abs(it)>.05 })
        assertTrue(listOf(mid.position.x,mid.position.y,mid.position.z).all { abs(it)>.001 })
        val stationary=SpatialPath.measured(study(),rig)
        assertTrue(stationary.points.all { it.floor.position.norm<1e-9 })
        val poses=source.capture!!.frames
        val tilted=poses.mapIndexed { i,f ->
            if (i<30) f else f.copy(lid=f.lid!!.copy(pose=f.lid!!.pose.copy(rotation=Attitude.exp(Vec3(.2,.0,.0)))))
        }
        assertFails { SpatialPath.measured(source.copy(capture=source.capture!!.copy(frames=tilted)),rig) }
        val irregular=poses.mapIndexed { i,f -> f.copy(ns=f.ns+(i%2)*8_000_000L) }
        val jitter=source.copy(capture=source.capture!!.copy(frames=irregular))
        assertEquals(1.2,SpatialPath.measured(jitter,rig).duration,1e-8)
        val steps=mutableListOf<Float>()
        SpatialDice.run(jitter,setup,progress=steps::add)
        assertEquals(1f,steps.last())
    }

    @Test fun rejectLossBadClockMotionAndInterruptedCaptures() {
        val s=study()
        val cap=s.capture!!
        fun reject(c:CupCapture)=assertFails { SpatialPath.measured(s.copy(capture=c),rig) }
        reject(cap.copy(stop="Paused"))
        reject(cap.copy(frames=cap.frames.filterIndexed { i,_ -> i !in 10..15 }))
        reject(cap.copy(frames=cap.frames.mapIndexed { i,p -> if(i==10) PoseFrame(p.ns,loss=PoseLoss.MISSING) else p }))
        reject(cap.copy(frames=cap.frames.mapIndexed { i,p ->
            if(i==30) p.copy(lid=p.lid!!.copy(pose=home.copy(position=Vec3(200.0,.0,450.0)))) else p
        }))
        assertFailsWith<IllegalStateException> { SpatialDice.run(s,setup,check={ error("cancel") }) }
        assertTrue(SpatialPath.measured(study(steps=235),rig).duration>=7)
    }
}
