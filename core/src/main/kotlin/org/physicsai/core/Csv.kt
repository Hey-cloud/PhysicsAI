package org.physicsai.core

/** Numeric observations only. Keep user text out of spreadsheet cells. */
fun Track.observationCsv(): String = buildString {
    append("sample,elapsed_ns,x_px,y_px,correlation,metres_per_px,")
    append("phone_offset_ns,phone_x_m_s2,phone_y_m_s2,phone_z_m_s2,phone_accuracy")
    if (gyroSync) append(",gyro_offset_ns,gyro_x_rad_s,gyro_y_rad_s,gyro_z_rad_s,gyro_accuracy")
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
        append("\r\n")
    }
}

/** Recomputed trajectory at output steps, with counts of impacts resolved within each step. */
fun Trial.writeCsv(output: Appendable) {
    output.append("step,time_s,a_x_m,a_y_m,a_vx_m_s,a_vy_m_s,a_angle_rad,a_spin_rad_s,")
    output.append("b_x_m,b_y_m,b_vx_m_s,b_vy_m_s,b_angle_rad,b_spin_rad_s,energy_j,disk_impacts,wall_impacts\r\n")
    var event = 0
    for ((index, state) in frames.withIndex()) {
        var diskCount = 0
        var wallCount = 0
        while (event < impacts.size && impacts[event].frame == index) {
            if (impacts[event++].contact == Contact.DISKS) diskCount++ else wallCount++
        }
        output.append("$index,${index.toDouble() / config.hz},")
        for (body in listOf(state.a, state.b)) {
            output.append("${body.x},${body.y},${body.vx},${body.vy},${body.angle},${body.spin},")
        }
        output.append("${state.energy(config)},$diskCount,$wallCount\r\n")
    }
}
