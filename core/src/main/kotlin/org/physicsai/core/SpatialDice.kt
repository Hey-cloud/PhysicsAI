package org.physicsai.core

import java.util.Random
import kotlinx.serialization.Serializable
import kotlin.math.*

internal class MovingWalls(pose: Pose3,val velocity: Vec3,val omega: Vec3) {
    val origin=pose.position
    val xAxis=pose.rotation.rotate(Vec3(1.0,.0,.0))
    val yAxis=pose.rotation.rotate(Vec3(.0,1.0,.0))
    val zAxis=pose.rotation.rotate(Vec3(.0,.0,1.0))
    val still=velocity.dot(velocity)<1e-10 && omega.dot(omega)<1e-10
    fun velocityAt(point: Vec3)=velocity+omega.cross(point-origin)
}

@Serializable
data class SpatialSetup(val rig: CupRig,val pose: DiePose,val draws: Int=32,val hz: Int=720,
                        val seed: Int=42,val filtered: Boolean=true,
                        val startMm: Double=2.0,val yawDeg: Double=5.0,
                        val speedMmSec: Double=0.0,val spinRadSec: Double=0.0) {
    init {
        require(draws in listOf(16,32,64,128,256) && hz in setOf(720,1440))
        require(startMm in .0..3.0 && yawDeg in .0..45.0 && speedMmSec in .0..100.0 && spinRadSec in .0..5.0)
    }
}

@Serializable
data class SpatialForecast(
    val setup: SpatialSetup,val calibration: String,val firstNs: Long,val lastNs: Long,
    val settled: List<Int>,val unsettled: Int,val numerical: Int,val containment: Int,
    val generatedMs: Long,val model: String=MODEL,val trajectory: String=SpatialPath.MODEL,
    val comparison: StepComparison?=null
) {
    init {
        require(model==MODEL && trajectory==SpatialPath.MODEL && generatedMs>0 && lastNs>firstNs && firstNs>=0)
        require(settled.size==6 && (settled+listOf(unsettled,numerical,containment)).all { it in 0..setup.draws })
        require(resolved+unsettled+numerical+containment==setup.draws)
        require(comparison==null || (comparison.hz!=setup.hz && comparison.draws==setup.draws &&
            comparison.generatedMs>=generatedMs))
    }
    val resolved get()=settled.sum()
    val probabilities get()=if (resolved*5<4*setup.draws) null else settled.map { (it+.5)/(resolved+3.0) }
    val leader get()=if (probabilities!=null && settled.count { it==settled.max() }==1)
        settled.indexOf(settled.max())+1 else null
    val entropy get()=probabilities?.sumOf { -it*log2(it) }
    fun compare(other: SpatialForecast): SpatialForecast {
        require(calibration==other.calibration && firstNs==other.firstNs && lastNs==other.lastNs)
        require(setup.hz!=other.setup.hz && setup.copy(hz=other.setup.hz)==other.setup)
        return copy(comparison=StepComparison(other.setup.hz,other.settled,other.unsettled,
            other.numerical,other.containment,other.generatedMs))
    }
    companion object { const val MODEL="cube-spatial/1" }
}

@Serializable
data class StepComparison(val hz: Int,val settled: List<Int>,val unsettled: Int,val numerical: Int,
                          val containment: Int,val generatedMs: Long) {
    val draws get()=settled.sum()+unsettled+numerical+containment
    init {
        require(hz in setOf(720,1440) && settled.size==6 && generatedMs>0)
        require((settled+listOf(unsettled,numerical,containment)).all { it in 0..256 })
    }
    fun distance(primary: SpatialForecast): Double? {
        val p=primary.probabilities ?: return null
        val n=settled.sum()
        if (n*5<draws*4) return null
        return p.indices.sumOf { abs(p[it]-(settled[it]+.5)/(n+3.0)) }/2
    }
}

@Serializable
data class SpatialTrial(val forecast: SpatialForecast,val lockedMs: Long,val result: Int?=null,val revealedMs: Long?=null) {
    init {
        require(lockedMs>=(forecast.comparison?.generatedMs ?: forecast.generatedMs) && (result==null)==(revealedMs==null))
        require(result==null || result in 1..6 && requireNotNull(revealedMs)>=lockedMs)
    }
    fun reveal(face: Int,now: Long): SpatialTrial {
        check(result==null)
        return copy(result=face,revealedMs=now)
    }
    val score get()=result?.let { face -> forecast.probabilities?.let { DiceTrial.score(it,face) } }
}

/** One correlated calibration and placement draw per path. No independent
 * per-frame jitter, hidden-face observations or popularity resampling. */
internal class SpatialEnsemble(private val setup: SpatialSetup) {
    private class Particle(val cube: Cube,val armError: Vec3,val basis: Attitude,val scale: Double) {
        var valid=true
        var pose=Pose3(Vec3.ZERO,Attitude.IDENTITY)
        fun map(p: Pose3): Pose3 {
            val inv=basis.inverse()
            return Pose3(inv.rotate(p.position*scale+p.rotation.rotate(armError)-armError),
                inv*p.rotation*basis)
        }
    }
    private val random=Random(setup.seed.toLong())
    private fun draw(limit: Double)=(2*random.nextDouble()-1)*limit
    private fun vector(limit: Double)=Vec3(draw(limit),draw(limit),draw(limit))
    private val particles=List(setup.draws) {
        val r=setup.rig
        val body=DieBody(r.edgeMm+draw(r.geometryMm),r.widthMm+draw(r.geometryMm),
            r.heightMm+draw(r.geometryMm),r.massG,setup.pose,r.round,true,
            (r.restitution+draw(r.materialSpread)).coerceIn(.0,.85),
            (r.friction+draw(r.materialSpread)).coerceIn(.0,1.0))
        val cube=Cube(body,draw(setup.startMm)*.001,draw(setup.startMm)*.001,Math.toRadians(draw(setup.yawDeg)))
        cube.vx=draw(setup.speedMmSec)*.001
        cube.vy=draw(setup.speedMmSec)*.001
        cube.wz=draw(setup.spinRadSec)
        Particle(cube,vector(r.placementMm*.001),Attitude.exp(vector(Math.toRadians(r.tiltDeg))),
            1+draw(r.scalePercent)*.01)
    }
    private var elapsed=.0
    fun advance(next: Waypoint,check: ()->Unit={}) {
        val span=next.seconds-elapsed
        require(span>0 && span<=.100001)
        val steps=ceil(span*setup.hz).toInt()
        val dt=span/steps
        for (part in particles) {
            if (!part.valid) continue
            check()
            val end=part.map(next.floor)
            val start=part.pose
            val speed=(end.position-start.position)*(1/span)
            val rotation=(end.rotation*start.rotation.inverse()).log()
            val omega=rotation*(1/span)
            val increment=Attitude.exp(omega*dt)
            var q=start.rotation
            for (i in 1..steps) {
                q=if (i==steps) end.rotation else increment*q
                val p=if (i==steps) end.position else start.position+speed*(i*dt)
                if (!part.cube.spatial(dt,MovingWalls(Pose3(p,q),speed,omega))) {
                    part.valid=false
                    break
                }
            }
            part.pose=end
        }
        elapsed=next.seconds
    }

    fun finish(path: SpatialPath,now: ()->Long): SpatialForecast {
        val counts=IntArray(6)
        var numerical=0
        var containment=0
        var unsettled=0
        for (p in particles) when {
            p.cube.containmentFailed -> containment++
            !p.valid -> numerical++
            !p.cube.settled -> unsettled++
            else -> counts[p.cube.upperFace-1]++
        }
        return SpatialForecast(setup,path.calibration,path.firstNs,path.lastNs,counts.toList(),
            unsettled,numerical,containment,now())
    }
}

object SpatialDice {
    fun run(study: CameraStudy,setup: SpatialSetup,progress: (Float)->Unit={},
            check: ()->Unit={},now: ()->Long=System::currentTimeMillis): SpatialForecast {
        require(study.trial==null)
        val path=SpatialPath.measured(study,setup.rig,setup.filtered)
        val ensemble=SpatialEnsemble(setup)
        val last=path.points.last()
        val total=path.points.lastIndex+40
        for (i in 1..total) {
            check()
            // After the observed stop, hold the enclosure fixed for a stated two seconds.
            val point=if (i<=path.points.lastIndex) path.points[i]
                else last.copy(seconds=last.seconds+(i-path.points.lastIndex)*.05)
            ensemble.advance(point,check)
            if (i%4==0 || i==total) progress(i.toFloat()/total)
        }
        return ensemble.finish(path,now)
    }
}
