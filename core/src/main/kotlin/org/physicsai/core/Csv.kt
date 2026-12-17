package org.physicsai.core

/** Recomputed prior only. No later coordinates or updated weights are mixed into earlier rows. */
fun GapResult.Prediction.writeGapCsv(out: Appendable) {
    out.append("gap_s,in_view_fraction,radius90_px,estimate_x_px,estimate_y_px")
    for (mode in PathMode.entries) {
        val name = mode.name.lowercase()
        out.append(",${name}_x_px,${name}_y_px")
    }
    out.append("\r\n")
    for (cloud in history) {
        out.append("${cloud.seconds},${cloud.inView},${cloud.radius90},")
        if (cloud.reason != null) out.append(",")
        else out.append("${cloud.center.x},${cloud.center.y}")
        for (p in cloud.centers) out.append(",${p.x},${p.y}")
        out.append("\r\n")
    }
}

/** Numeric observations only. Keep user text out of spreadsheet cells. */
fun Track.observationCsv(): String = buildString {
    append("sample,elapsed_ns,x_px,y_px,correlation,metres_per_px,")
    append("phone_offset_ns,phone_x_m_s2,phone_y_m_s2,phone_z_m_s2,phone_accuracy")
    if (gyroSync) append(",gyro_offset_ns,gyro_x_rad_s,gyro_y_rad_s,gyro_z_rad_s,gyro_accuracy")
    if (marks.isNotEmpty()) append(",mark_x_px,mark_y_px,mark_correlation")
    append("\r\n")
    val origin = samples.first().ns
    samples.forEachIndexed { i, s ->
        val phone = s.phone
        val fields = listOf<Number?>(
            i + 1, s.ns - origin, s.position.x, s.position.y, s.correlation,
            calibration?.metresPerPixel,
            phone?.let { it.ns - s.ns }, phone?.x, phone?.y, phone?.z, phone?.accuracy
        )
        append(fields.joinToString(",") { it?.toString().orEmpty() })
        if (gyroSync) {
            val g = s.gyro
            append(if (g == null) ",,,,," else ",${g.ns - s.ns},${g.x},${g.y},${g.z},${g.accuracy}")
        }
        marks.getOrNull(i)?.let { append(",${it.position.x},${it.position.y},${it.correlation}") }
        append("\r\n")
    }
}

/** Recomputed trajectory at output steps, with counts of impacts resolved within each step. */
fun Trial.writeCsv(output: Appendable) {
    val indices = config.disks.indices
    output.append("step,time_s,")
    for (i in indices) {
        val prefix = 'a' + i
        for (field in listOf("x_m", "y_m", "vx_m_s", "vy_m_s", "angle_rad", "spin_rad_s"))
            output.append("${prefix}_$field,")
    }
    output.append("energy_j,disk_impacts,wall_impacts\r\n")
    var event = 0
    for ((index, state) in frames.withIndex()) {
        var diskCount = 0
        var wallCount = 0
        while (event < impacts.size && impacts[event].frame == index) {
            if (impacts[event++].contact == Contact.DISKS) diskCount++ else wallCount++
        }
        output.append("$index,${index.toDouble() / config.hz},")
        for (i in indices) {
            val body = state[i]
            output.append("${body.x},${body.y},${body.vx},${body.vy},${body.angle},${body.spin},")
        }
        output.append("${state.energy(config)},$diskCount,$wallCount\r\n")
    }
}
