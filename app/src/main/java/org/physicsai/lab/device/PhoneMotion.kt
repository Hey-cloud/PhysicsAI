package org.physicsai.lab.device

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.hardware.camera2.CameraCharacteristics
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraInfo
import org.physicsai.core.PhoneSample
import org.physicsai.core.SensorSync

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
fun sharesSensorClock(camera: CameraInfo?): Boolean = try {
    camera != null && Camera2CameraInfo.from(camera)
        .getCameraCharacteristic(CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE) ==
        CameraCharacteristics.SENSOR_INFO_TIMESTAMP_SOURCE_REALTIME
} catch (_: RuntimeException) {
    false
}

class PhoneMotion(private val manager: SensorManager, private val sync: SensorSync,
                  private val type: Int = Sensor.TYPE_ACCELEROMETER) : SensorEventListener {
    fun start(): Boolean {
        val sensor = manager.getDefaultSensor(type) ?: return false
        return manager.registerListener(this, sensor, SensorManager.SENSOR_DELAY_GAME)
    }

    fun stop() {
        manager.unregisterListener(this)
        sync.clear()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    override fun onSensorChanged(event: SensorEvent) {
        val v = event.values
        if (v.size >= 3) sync.add(PhoneSample(event.timestamp, v[0], v[1], v[2], event.accuracy))
    }
}
