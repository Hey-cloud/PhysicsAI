package org.physicsai.core

import kotlin.test.*
import kotlin.math.*

class PoseTest {
    private val stream=CameraStream("Synthetic",640,480,0,1.0,listOf(0,0,640,480),
        listOf(1f,0f,0f,0f,1f,0f,0f,0f,1f))
    private val camera=CameraProfile(stream,100,600.0,600.0,320.0,240.0,List(5){.0},.3,
        List(10){.3},listOf(.4,.5),.25)
    private val corners=listOf(Point(100.0,100.0),Point(160.0,100.0),Point(160.0,160.0),Point(100.0,160.0))
    private fun hit(pose: Pose3)=PoseHit(pose,corners,.2,1.2,60.0)
    private fun zAxis(angle: Double)=Attitude.exp(Vec3(.0,.0,angle))

    @Test fun quaternionTransformsAndWorldCoordinates() {
        val origin=Pose3(Vec3(20.0,0.0,500.0),zAxis(PI/2))
        val local=Vec3(80.0,20.0,-50.0)
        val lid=Pose3(origin.transform(local),zAxis(PI))
        assertTrue((lid.position-Vec3(.0,80.0,450.0)).norm<1e-8)
        val estimate=PoseFrame(1,hit(lid),hit(origin)).estimate!!
        assertTrue((estimate.position-local).norm<1e-8)
        assertEquals(PI/2,estimate.rotation.angles()!!.z,1e-8)
        assertNull(Attitude.exp(Vec3(.0,PI/2,.0)).angles())
        assertTrue(PoseMotion.moved(origin,origin.copy(rotation=zAxis(PI/2+.1))))
        assertTrue(PoseMotion.moved(origin,origin.copy(position=Vec3(20.0,.0,520.0))))
    }

    @Test fun rejectWeakProjectionAndSeparatedAmbiguousRotations() {
        val a=PoseCandidate(Pose3(Vec3(.0,.0,500.0),Attitude.IDENTITY),.32)
        val b=PoseCandidate(a.pose.copy(rotation=Attitude.exp(Vec3(.3,.0,.0))),.4)
        fun pick(vararg candidates: PoseCandidate)=PoseGate.choose(Fiducial.LID,corners,candidates.toList())
        assertFailsWith<AmbiguousPose> { pick(a,b) }
        assertFails { pick(a) }
        assertFails { pick(a.copy(rmsPx=2.0),b.copy(rmsPx=3.0)) }
        assertFails { pick(a.copy(pose=a.pose.copy(position=Vec3(.0,.0,-100.0))),b) }
        assertEquals(a.pose,pick(b.copy(rmsPx=.9),a).pose)
        assertFails { PoseGate.choose(Fiducial.STRIP,corners,listOf(a,b)) }
        assertFails { PoseGate.choose(Fiducial.LID,List(4){corners[0]},listOf(a,b)) }
    }

    @Test fun timeAwareQuadraticFitHandlesWrapDropoutsAndIrregularIntervals() {
        val rows=listOf(0,21,46,85,122,149,183,237,264,300).map { millis ->
            val s=millis/1000.0
            val pose=Pose3(Vec3(12+s*40+100*s*s,5.0,400+s*30),zAxis(3.0+s+.2*s*s))
            PoseFrame(millis*1_000_000L,hit(pose))
        }
        val motion=assertNotNull(PoseMotion.estimate(rows))
        assertEquals(100.0,motion.velocity.x,1e-7)
        assertEquals(30.0,motion.velocity.z,1e-7)
        assertEquals(200.0,motion.acceleration.x,1e-7)
        assertEquals(1.12,motion.angularVelocity.z,1e-7)
        assertEquals(.4,motion.angularAcceleration.z,1e-7)
        assertTrue(motion.rmsMm<1e-6)
        assertNull(PoseMotion.estimate(rows.take(5)))
        assertNull(PoseMotion.estimate(rows+rows.last().copy(ns=600_000_000L)))
        assertNull(PoseMotion.estimate(rows.mapIndexed { i,f -> if (i==7) PoseFrame(f.ns,loss=PoseLoss.MISSING) else f }))
    }

    @Test fun rejectProfileChangesDegenerateBoardsAndUnsupportedRecords() {
        assertNotEquals(stream,stream.copy(zoom=2.0))
        assertNotEquals(stream,stream.copy(crop=listOf(5,0,635,480)))
        assertNotEquals(stream,stream.copy(rotation=90))
        assertFails { camera.copy(fitRms=1.1) }
        assertFails { camera.copy(checkErrors=listOf(.2,2.0)) }
        assertFails { camera.copy(distortion=listOf(-1.4,.0,.0,.0,.0)) }
        val p=List(48) { i -> Point(120.0+i%8*30,100.0+i/8*30) }
        assertNull(Checker.issue(stream,emptyList(),p))
        assertNotNull(Checker.issue(stream,listOf(p),p.reversed()))
        assertFails { Checker.checkTraining(stream,List(10){p}) }
        val row=PoseFrame(10,hit(Pose3(Vec3(.0,.0,400.0),Attitude.IDENTITY)))
        val run=CupCapture(Fiducial.LID,false,20,listOf(row,PoseFrame(50,loss=PoseLoss.EDGE)),"Stopped")
        val record=Record("Synthetic","",1,schema=10,cameraStudy=CameraStudy(camera,run))
        assertEquals(record,Record.read(record.encode()))
        assertEquals("3D cup track",record.category)
        assertEquals(1,run.accepted)
        assertFails { run.copy(frames=listOf(row,row)) }
        assertFails { run.copy(table=true) }
        assertFails { record.copy(schema=9) }
        assertFails { record.copy(shot=Shot(Launch(2.0,30.0,1.0,9.81))) }
    }

    @Test fun projectionSensitivityAgreesWithAnalyticScaleAndGrowsWithDepth() {
        fun pose(z: Double)=hit(Pose3(Vec3(.0,.0,z),Attitude.IDENTITY))
        fun at(z: Double,base: PoseHit?=null)=assertNotNull(PoseSensitivity.estimate(camera,Fiducial.LID,
            PoseFrame(1,pose(z),base)))
        // Square facing the camera. For z, sum of squared derivatives of
        // eight coordinates = 8*(f*halfSide/z²)². Other columns are orthogonal to it.
        val expected=.5*400*400/(sqrt(8.0)*600*20)
        assertEquals(expected,at(400.0).positionMm.z,1e-6)
        assertEquals(expected*4,at(800.0).positionMm.z,1e-5)
        assertEquals(at(400.0).rotationRad.x,at(400.0).rotationRad.y,1e-6)
        assertTrue(at(400.0,pose(500.0)).positionMm.z>expected)
        assertNull(PoseSensitivity.estimate(camera,Fiducial.LID,PoseFrame(1,loss=PoseLoss.MISSING)))
        val c=camera.copy(distortion=listOf(.02,-.1,.01,-.02,.0))
        val p=PoseSensitivity.project(Vec3(100.0,50.0,500.0),c)
        assertEquals(320+600*(.2*1.00075+.0004-.0026),p.x,1e-7)
        assertEquals(240+600*(.1*1.00075+.0007-.0008),p.y,1e-7)
    }

    @Test fun fullTableAndStripCaptureSurvivesProtectedExportWithoutChangingOldRecordKeys() {
        assertFalse(Record("Legacy","",1).encode().contains("cameraStudy"))
        val q=Attitude.exp(Vec3(.42,.13,.08))
        fun observation(x: Double,target: Fiducial): PoseHit {
            val pose=Pose3(Vec3(x,.0,510.123456789),q)
            val pixels=target.corners().map { PoseSensitivity.project(pose.transform(it),camera) }
            return PoseHit(pose,pixels,.2234,2.12345,29.123456789)
        }
        val table=observation(-80.123456789,Fiducial.TABLE)
        val frames=List(CupCapture.LIMIT) { i ->
            PoseFrame(1_200_000_000_000L+i*33_333_333L,observation(30+sin(i*.01),Fiducial.STRIP),table)
        }
        val study=CameraStudy(camera,CupCapture(Fiducial.STRIP,true,1,frames,"Limit"),.22)
        val record=Record("Synthetic","A".repeat(4000),1,schema=10,cameraStudy=study)
        val key=java.util.UUID.randomUUID().toString()
        val bytes=ProtectedExport.seal(record,key.toCharArray())
        val preview=ProtectedExport.open(bytes.inputStream(),key.toCharArray())
        assertEquals(record,Record.read(preview.json))
    }

    @Test fun motionExportKeepsHolesAndRecomputesOnlySupportedRates() {
        val frames=List(9) { i ->
            val t=i*30_000_000L
            if (i==7) PoseFrame(t,loss=PoseLoss.MISSING)
            else PoseFrame(t,hit(Pose3(Vec3(i*3.0,.0,400.0),zAxis(.01*i))))
        }
        val study=CameraStudy(camera,CupCapture(Fiducial.LID,false,10,frames,"Stopped"),.42)
        val csv=buildString { study.writePoseCsv(this) }
        val folder=java.io.File("build/reports/example").apply { mkdirs() }
        java.io.File(folder,"synthetic-pose.csv").writeText(csv)
        val rows=csv.trimEnd().lines().map { it.split(',') }
        assertEquals(10,rows.size)
        assertTrue(rows.all { it.size==rows.first().size })
        fun get(i: Int,column: String)=rows[i+1][rows.first().indexOf(column)]
        assertEquals(100.0,get(6,"v_x_mm_s").toDouble(),1e-7)
        assertEquals("MISSING",get(7,"loss"))
        assertEquals("",get(7,"x_mm"))
        assertEquals("",get(8,"filtered_x_mm"))
        assertEquals("24.0",get(8,"x_mm"))
        assertFails { study.copy(recheckPx=2.0) }
        assertFails { CameraStudy(camera).writePoseCsv(StringBuilder()) }
    }
}
