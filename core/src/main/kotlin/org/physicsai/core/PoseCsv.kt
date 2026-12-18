package org.physicsai.core

/** Numeric and fixed enum/model fields only. Rejected frames retain their timestamps. */
fun CameraStudy.writePoseCsv(out: Appendable) {
    val run=requireNotNull(capture)
    val axes=listOf("x","y","z")
    val poseNames=axes.map { "${it}_mm" }+listOf("qw","qx","qy","qz")
    val rates=listOf("v" to "mm_s","a" to "mm_s2","omega" to "rad_s","alpha" to "rad_s2")
        .flatMap { (name,units) -> axes.map { "${name}_${it}_$units" } }
    val names=listOf("profile","pose_model","rate_model","target","coordinates","camera_ns","elapsed_s",
        "loss","lid_rms_px","rival_rms_px","edge_px","reference_rms_px")+
        poseNames+poseNames.map { "filtered_$it" }+rates+listOf("fit_n","span_s","fit_mm","fit_rad",
            "sensitivity_model","assumed_corner_sd_px")+axes.map { "local_sd_${it}_mm" }+
        axes.map { "local_sd_${it}_rad" }
    out.appendLine(names.joinToString(","))
    fun vec(v: Vec3?)=listOf(v?.x,v?.y,v?.z)
    fun pose(p: Pose3?)=vec(p?.position)+p?.rotation?.w+vec(p?.rotation?.v)
    run.frames.forEachIndexed { i,f ->
        val m=PoseMotion.estimate(run.frames,i)
        val spread=PoseSensitivity.estimate(profile,run.target,f)
        val row=listOf(profile.id,run.model,PoseMotion.MODEL,run.target,if (run.table) "table" else "camera",
            f.ns,(f.ns-run.frames.first().ns)*1e-9,f.loss,f.lid?.rmsPx,f.lid?.rivalRmsPx,
            f.lid?.shortestEdgePx,f.reference?.rmsPx)+pose(f.estimate)+pose(m?.filtered)+
            vec(m?.velocity)+vec(m?.acceleration)+vec(m?.angularVelocity)+vec(m?.angularAcceleration)+
            listOf(m?.count,m?.span,m?.rmsMm,m?.rmsRad,PoseSensitivity.MODEL,PoseSensitivity.NOISE_PX)+
            vec(spread?.positionMm)+vec(spread?.rotationRad)
        out.appendLine(row.joinToString(",") { it?.toString().orEmpty() })
    }
}
