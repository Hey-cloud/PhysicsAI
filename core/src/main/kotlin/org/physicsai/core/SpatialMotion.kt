package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

/** Measured dimensions are entered in mm. Offsets point from the tracked
 * rectangle centre to the centre of the INSIDE floor in target axes. */
@Serializable
data class CupRig(
    val round: Boolean=true, val widthMm: Double=80.0, val heightMm: Double=60.0,
    val wallMm: Double=2.0, val offsetXmm: Double=0.0, val offsetYmm: Double=0.0,
    val floorDepthMm: Double=62.0, val rollDeg: Double=0.0,val pitchDeg: Double=0.0,val yawDeg: Double=0.0,
    val edgeMm: Double=16.0,val massG: Double=5.0,
    val friction: Double=.35,val restitution: Double=.3,
    val geometryMm: Double=.25,val materialSpread: Double=.05,
    val placementMm: Double=1.0,val scalePercent: Double=.5,val tiltDeg: Double=.5,
    val cornerSigmaPx: Double=.5
) {
    init {
        require(widthMm in 55.0..160.0 && heightMm in 50.0..160.0 && wallMm in .0..20.0)
        require(offsetXmm in -100.0..100.0 && offsetYmm in -100.0..100.0 && floorDepthMm in .0..220.0)
        require(listOf(rollDeg,pitchDeg,yawDeg).all { it in -180.0..180.0 })
        require(edgeMm in 12.0..25.0 && massG in 1.0..30.0)
        require(friction in .0..1.0 && restitution in .0.. .85 && materialSpread in .0.. .25)
        require(geometryMm in .0..1.0 && placementMm in .0..5.0 && scalePercent in .0..3.0 &&
            tiltDeg in .0..2.0 && cornerSigmaPx in .05..3.0)
        require(widthMm-geometryMm>sqrt(2.0)*(edgeMm+geometryMm+6.0))
    }
    val arm get()=Vec3(offsetXmm,offsetYmm,floorDepthMm)*.001
    val mount get()=Attitude.exp(Vec3(.0,.0,Math.toRadians(yawDeg)))*
        Attitude.exp(Vec3(.0,Math.toRadians(pitchDeg),.0))*
        Attitude.exp(Vec3(PI+Math.toRadians(rollDeg),.0,.0))
}

enum class Axes { CAMERA, TABLE, START }
data class Evidence(val calibration: String,val tracker: String,val imageRmsPx: Double?,val loss: PoseLoss?,
                    val cornerSigmaPx: Double,val localSpread: SpatialSpread?)
data class SpatialSpread(val metres: Vec3,val radians: Vec3)

/** SI. Null pose explicitly represents a rejected observation. Derivatives may
 * independently be absent when the local temporal fit is unsupported. */
data class PhysicalState(val ns: Long,val axes: Axes,val pose: Pose3?,val velocity: Vec3?,
    val omega: Vec3?,val acceleration: Vec3?,val alpha: Vec3?,val evidence: Evidence) {
    val valid get()=pose!=null && evidence.loss==null

    fun atFloor(rig: CupRig): PhysicalState {
        val marker=pose ?: return this
        val arm=marker.rotation.rotate(rig.arm)
        val v=if (velocity!=null && omega!=null) velocity+omega.cross(arm) else null
        val a=if (acceleration!=null && alpha!=null && omega!=null)
            acceleration+alpha.cross(arm)+omega.cross(omega.cross(arm)) else null
        return copy(pose=Pose3(marker.position+arm,marker.rotation*rig.mount),velocity=v,acceleration=a)
    }

    fun inStart(start: Pose3): PhysicalState {
        val r=start.rotation.inverse()
        return copy(axes=Axes.START,pose=pose?.relativeTo(start),velocity=velocity?.let(r::rotate),
            omega=omega?.let(r::rotate),acceleration=acceleration?.let(r::rotate),alpha=alpha?.let(r::rotate))
    }
}

fun CameraStudy.stateAt(index: Int,rig: CupRig,filtered: Boolean): PhysicalState {
    val run=requireNotNull(capture)
    val f=run.frames[index]
    val m=PoseMotion.estimate(run.frames,index)
    val marker=if (filtered) m?.filtered else f.estimate
    val spread=PoseSensitivity.estimate(profile,run.target,f,rig.cornerSigmaPx)
    return PhysicalState(f.ns,if (run.table) Axes.TABLE else Axes.CAMERA,
        marker?.let { Pose3(it.position*.001,it.rotation) },m?.velocity?.times(.001),m?.angularVelocity,
        m?.acceleration?.times(.001),m?.angularAcceleration,
        Evidence(profile.id,run.model,f.lid?.rmsPx,f.loss,rig.cornerSigmaPx,
            spread?.let { SpatialSpread(it.positionMm*.001,it.rotationRad) })).atFloor(rig)
}

data class Waypoint(val seconds: Double,val floor: Pose3) {
    /** Constant segment translation and shortest-arc quaternion interpolation. */
    fun between(next: Waypoint,f: Double): Pose3 {
        require(f in .0..1.0 && next.seconds>seconds)
        val delta=(next.floor.rotation*floor.rotation.inverse()).log()
        return Pose3(floor.position+(next.floor.position-floor.position)*f,Attitude.exp(delta*f)*floor.rotation)
    }
}

/** Fixed camera or fixed table. Initial inside floor defines an upright world.
 * No future or missing frames are invented. */
class SpatialPath private constructor(val points: List<Waypoint>,val calibration: String,
                                     val firstNs: Long,val lastNs: Long,val filtered: Boolean) {
    val duration get()=points.last().seconds
    companion object {
        const val MODEL="cup-spatial/1"
        fun measured(study: CameraStudy,rig: CupRig,filtered: Boolean=true): SpatialPath {
            val run=requireNotNull(study.capture)
            val frames=run.frames
            require(run.stop in listOf("Stopped by user","Duration reached","Stillness detected")) {
                "The recording was interrupted. Record again and stop normally."
            }
            require(frames.last().ns-frames.first().ns in 800_000_000L..60_100_000_000L) {
                "Record at least 0.8 s with a stationary start and finish."
            }
            require(frames.all { it.estimate!=null }) { "Tracking loss. Record again without missing or ambiguous poses." }
            require(frames.zipWithNext().all { (a,b) -> b.ns-a.ns in 2_000_000L..100_000_000L }) {
                "Timing gap or invalid sampling. Keep intervals between 2 and 100 ms."
            }
            val raw=frames.map { f ->
                val m=requireNotNull(f.estimate)
                Pose3(m.position*.001+m.rotation.rotate(rig.arm),m.rotation*rig.mount)
            }
            val initial=raw.first()
            val up=Vec3(.0,.0,1.0)
            if (run.table) require(initial.rotation.rotate(up).z < -cos(Math.toRadians(4.0))) {
                "Check the mount and start with the floor level on the table."
            }
            fun quiet(a: Pose3,b: Pose3)=(a.position-b.position).norm<=.006 && a.rotation.distance(b.rotation)<=.065
            val start=frames.indexOfFirst { it.ns-frames.first().ns>=200_000_000L }
            val end=frames.indexOfLast { frames.last().ns-it.ns>=200_000_000L }
            require((0..start).all { quiet(initial,raw[it]) } && (end..raw.lastIndex).all { quiet(raw.last(),raw[it]) }) {
                "Hold still for at least 0.25 s at each end. Check vibration and focus."
            }
            require((initial.rotation.inverse()*raw.last().rotation).rotate(up).z>=cos(Math.toRadians(5.0))) {
                "Return the closed container upright before stopping."
            }
            val points=raw.indices.map { i ->
                val a=raw[i]
                if (i>0) {
                    val dt=(frames[i].ns-frames[i-1].ns)*1e-9
                    require((a.position-raw[i-1].position).norm<=2.5*dt &&
                        a.rotation.distance(raw[i-1].rotation)<=min(.48,12*dt)) {
                        "Motion too rapid or noisy for the observed sampling rate."
                    }
                }
                // Optional, bounded three-point smoothing on irregular times. Never
                // smooth across a gap, a sharp turn or a large translational residual.
                val smoothed=if (filtered && i in 1 until raw.lastIndex) {
                    val dt=frames[i+1].ns-frames[i-1].ns
                    val f=(frames[i].ns-frames[i-1].ns).toDouble()/dt
                    val mid=Waypoint(.0,raw[i-1]).between(Waypoint(1.0,raw[i+1]),f)
                    if ((a.position-mid.position).norm<=.004 && a.rotation.distance(mid.rotation)<.045)
                        Waypoint(.0,a).between(Waypoint(1.0,mid),.5) else a
                } else a
                Waypoint((frames[i].ns-frames.first().ns)*1e-9,smoothed.relativeTo(initial))
            }
            return SpatialPath(points,study.profile.id,frames.first().ns,frames.last().ns,filtered)
        }
    }
}
