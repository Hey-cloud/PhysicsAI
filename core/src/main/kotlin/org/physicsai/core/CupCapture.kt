package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlin.math.*

@Serializable
enum class PoseLoss(val label: String) {
    MISSING("Lid target missing or incomplete"),
    TEXTURE("Lost lid texture. Select it again."),
    REFERENCE("Table target missing or ambiguous"),
    MOVED("Camera or table target moved"),
    AMBIGUOUS("Indistinguishable pose candidates"),
    EDGE("Target cropped or too small"),
    FIT("Pose outside fit limits"),
    JUMP("Implausible motion"),
    TIMING("Frame timing interrupted")
}

@Serializable
data class PoseFrame(val ns: Long,val lid: PoseHit?=null,val reference: PoseHit?=null,val loss: PoseLoss?=null) {
    init {
        require(ns>=0 && (lid==null)==(loss!=null))
        require(reference==null || (lid!=null && reference.pixels.size==4))
    }
    val estimate get()=lid?.pose?.let { pose -> reference?.let { pose.relativeTo(it.pose) } ?: pose }
}

@Serializable
data class CupCapture(val target: Fiducial,val table: Boolean,val startMs: Long,
                      val frames: List<PoseFrame>,val stop: String,val model: String=MODEL,
                      @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                      @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
                      val patch: LidPatch?=null,
                      @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
                      @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
                      val durationLimitSec: Int?=null) {
    init {
        require(target!=Fiducial.TABLE && startMs>0 && frames.size in 1..LIMIT)
        require(durationLimitSec==null || durationLimitSec in DURATIONS)
        require((target==Fiducial.NATURAL)==(patch!=null))
        require(model==if (patch==null) MODEL else LidPatch.MODEL)
        require(stop.isNotBlank() && stop.length<=120)
        require(frames.zipWithNext().all { (a,b) -> b.ns>a.ns })
        require(frames.all { it.lid==null || ((it.reference!=null)==table && it.lid.pixels.size==target.cornerCount &&
            (it.lid.flow!=null)==(patch!=null) && it.reference?.flow==null) })
    }
    val accepted get()=frames.count { it.lid!=null }
    val gaps get()=frames.zipWithNext().count { (a,b) -> b.ns-a.ns>PoseMotion.MAX_GAP }
    companion object {
        const val LIMIT=7200
        val DURATIONS=listOf(7,15,30,60)
        const val MODEL="lid-ippe/1"
    }
}

@Serializable
data class CameraStudy(val profile: CameraProfile,val capture: CupCapture?=null,val recheckPx: Double?=null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val trial: SpatialTrial?=null) {
    init {
        require(recheckPx==null || recheckPx in .0..1.5)
        trial?.forecast?.let {
            val run=requireNotNull(capture)
            require(it.calibration==profile.id && it.firstNs==run.frames.first().ns && it.lastNs==run.frames.last().ns)
            require(it.generatedMs>=run.startMs)
        }
        require(capture?.patch?.corners?.all { profile.stream.inside(it,4) }!=false)
        require(capture==null || capture.frames.all { frame ->
            listOfNotNull(frame.lid,frame.reference).all { hit -> hit.pixels.all { profile.stream.inside(it,4) } }
        })
    }
}

data class PoseRates(val filtered: Pose3,val velocity: Vec3,val acceleration: Vec3,
                     val angularVelocity: Vec3,val angularAcceleration: Vec3,
                     val count: Int,val span: Double,val rmsMm: Double,val rmsRad: Double)

/** Causal, nonuniform local polynomial. Rotation vectors are relative to the newest
 * orientation in the parent frame. Reset at every gap, rejected point or large turn. */
object PoseMotion {
    const val MAX_GAP=150_000_000L
    private const val WINDOW=350_000_000L
    const val MODEL="pose-quadratic/1"

    fun moved(anchor: Pose3,current: Pose3) =
        (current.position-anchor.position).norm>15.0 || current.rotation.distance(anchor.rotation)>Math.toRadians(5.0)

    fun jump(before: PoseFrame?,current: PoseFrame): Boolean {
        val a=before?.estimate ?: return false
        val b=current.estimate ?: return false
        val ns=current.ns-before.ns
        if (ns !in 1..MAX_GAP) return false
        val dt=ns*1e-9
        return (a.position-b.position).norm>12+4000*dt || a.rotation.distance(b.rotation)>.15+15*dt
    }

    private data class Curve(val at: Vec3,val v: Vec3,val a: Vec3,val rms: Double)

    private fun fit(t: List<Double>,x: List<Vec3>,span: Double): Curve? {
        val n=t.size.toDouble()
        val m=t.average()
        val s=t.map { it-m }
        val xx=s.sumOf { it*it }
        val mean2=xx/n
        val skew=s.sumOf { it*it*it }/xx
        val q=s.map { it*it-mean2-skew*it }
        val qq=q.sumOf { it*it }
        if (xx<.01 || qq<.005) return null
        val a=x.reduce(Vec3::plus)*(1/n)
        fun coefficient(basis: List<Double>,div: Double)=x.indices.fold(Vec3.ZERO) { sum,i ->
            sum+(x[i]-a)*basis[i]
        }*(1/div)
        val b=coefficient(s,xx)
        val c=coefficient(q,qq)
        val residual=sqrt(x.indices.sumOf { (x[it]-(a+b*s[it]+c*q[it])).norm.pow(2) }/n)
        return Curve(a-b*m+c*(m*m-mean2+skew*m),(b-c*(2*m+skew))*(1/span),c*(2/(span*span)),residual)
    }

    fun estimate(frames: List<PoseFrame>,index: Int=frames.lastIndex): PoseRates? {
        val last=frames.getOrNull(index) ?: return null
        val pose=last.estimate ?: return null
        var first=index
        while (first>0) {
            val sample=frames[first-1]
            val old=sample.estimate ?: break
            if (last.ns-sample.ns>WINDOW || frames[first].ns-sample.ns !in 1..MAX_GAP ||
                old.rotation.distance(pose.rotation)>1.0 || jump(sample,frames[first])) break
            first--
        }
        val duration=last.ns-frames[first].ns
        if (index-first<6 || duration<160_000_000L) return null
        val rows=frames.subList(first,index+1)
        val t=rows.map { (it.ns-last.ns).toDouble()/duration }
        val poses=rows.map { requireNotNull(it.estimate) }
        val span=duration*1e-9
        val p=fit(t,poses.map { it.position },span) ?: return null
        val r=fit(t,poses.map { (it.rotation*pose.rotation.inverse()).log() },span) ?: return null
        if (p.rms>6 || r.rms>.065 || p.v.norm>4000 || r.v.norm>15) return null
        return PoseRates(Pose3(p.at,Attitude.exp(r.at)*pose.rotation),p.v,p.a,r.v,r.a,
            rows.size,span,p.rms,r.rms)
    }
}
