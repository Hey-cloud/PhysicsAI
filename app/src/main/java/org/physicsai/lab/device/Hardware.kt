package org.physicsai.lab.device

import android.content.Context
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager

class Hardware(context: Context) {
    private val pm = context.packageManager
    // Separate front/rear capability reporting. Live can use either lens.
    @SuppressLint("UnsupportedChromeOsCameraSystemFeature")
    val rear = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA)
    val front = pm.hasSystemFeature(PackageManager.FEATURE_CAMERA_FRONT)
    val sensors = context.getSystemService(SensorManager::class.java)
    val available = listOf(
        "Accelerometer" to Sensor.TYPE_ACCELEROMETER, "Gyroscope" to Sensor.TYPE_GYROSCOPE,
        "Magnetometer" to Sensor.TYPE_MAGNETIC_FIELD, "Gravity" to Sensor.TYPE_GRAVITY,
        "Rotation vector" to Sensor.TYPE_ROTATION_VECTOR
    ).associate { (label, type) -> label to (sensors?.getDefaultSensor(type) != null) }
}
