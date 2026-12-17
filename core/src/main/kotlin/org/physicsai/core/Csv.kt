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
