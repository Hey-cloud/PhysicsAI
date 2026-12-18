package org.physicsai.core

import kotlinx.serialization.Serializable
import java.security.MessageDigest

/** Provenance of a derived cup path. Camera and civil clocks remain distinct. */
@Serializable
data class DiceObservation(
    val firstNs: Long, val lastNs: Long, val width: Int, val height: Int, val camera: String,
    val tracker: String, val calibration: Calibration, val gate: String = CupPath.GATE
) {
    init {
        require(firstNs>=0 && lastNs>firstNs && width>0 && height>0 && gate==CupPath.GATE)
    }
    // Identifier of this line calibration, never a device or user ID.
    val scaleId: String get() {
        val data = listOf(camera,width,height,calibration.first.x,calibration.first.y,
            calibration.second.x,calibration.second.y,calibration.metres,calibration.tapRadiusPx,
            calibration.lengthToleranceM).joinToString("|")
        val digest = MessageDigest.getInstance("SHA-256").digest(data.encodeToByteArray())
        return "line/1-" + digest.take(8).joinToString("") { (it.toInt() and 255).toString(16).padStart(2,'0') }
    }
    companion object {
        fun from(t: Track) = DiceObservation(t.samples.first().ns,t.samples.last().ns,t.widthPx,t.heightPx,
            t.camera,t.tracker,requireNotNull(t.calibration))
    }
}
