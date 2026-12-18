package org.physicsai.lab.ui

import android.hardware.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.platform.LocalContext
import org.physicsai.lab.R
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import org.physicsai.lab.LabModel
import org.physicsai.lab.data.ThemeChoice
import org.physicsai.lab.device.Hardware
import kotlin.math.sqrt

@Composable
fun Setup(hardware: Hardware, choice: ThemeChoice, model: LabModel) {
    PageColumn {
        Header("Preferences", "Setup")
        Panel {
            Section("Appearance")
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ThemeChoice.entries.forEach {
                    FilterChip(choice == it, { model.setTheme(it) }, label = { Text(it.name) })
                }
            }
        }
        Panel {
            Section("Device capabilities")
            fun available(flag: Boolean) = if (flag) "Detected" else "Unavailable"
            Metric("Rear camera", available(hardware.rear))
            Metric("Front camera", available(hardware.front))
            hardware.available.forEach { (name, present) -> Metric(name, available(present)) }
            Hint("Detection shows what Android reports. Camera access is requested only in Live.")
        }
        hardware.sensors?.let { manager ->
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)?.let { Accelerometer(manager, it) }
        }
        Panel {
            Section("Camera calibration")
            Hint("Print a checkerboard and coded lid targets for the experimental rear camera tool in Live. Use A4 at actual size.")
            PatternButton()
            var license by remember { mutableStateOf(false) }
            TextButton({ license=true }) { Text("OpenCV license") }
            if (license) {
                val resources=LocalContext.current.resources
                val terms=remember(resources) {
                    resources.openRawResource(R.raw.opencv_license).bufferedReader().use { it.readText() }
                }
                AlertDialog(onDismissRequest={ license=false },title={ Text("OpenCV 4.12.0") },
                    text={ Text(terms,Modifier.verticalScroll(rememberScrollState())) },
                    confirmButton={ TextButton({ license=false }) { Text("Close") } })
            }
        }
        Panel {
            Section("Privacy")
            Hint("Live keeps images only if you enable local frames and save a track. Journal data stays in app storage until deleted or uninstalled. Standard JSON and CSV exports are unencrypted.")
            Hint("In Journal, open an entry and choose Export encrypted copy. Open a .paix file here to recover its JSON.")
            ProtectedButton()
        }
    }
}

@Composable
private fun Accelerometer(manager: SensorManager, sensor: Sensor) {
    var reading by remember { mutableStateOf<String?>(null) }
    LifecycleResumeEffect(sensor) {
        val listener = object : SensorEventListener {
            override fun onAccuracyChanged(s: Sensor?, accuracy: Int) = Unit
            override fun onSensorChanged(e: SensorEvent) {
                val a = e.values
                reading = if (a.size >= 3 && a.take(3).all { it.isFinite() } && e.accuracy != SensorManager.SENSOR_STATUS_UNRELIABLE) {
                    val norm = sqrt(a.take(3).sumOf { it.toDouble() * it })
                    "${norm.f()} m/s²"
                } else "Unreliable"
            }
        }
        if (!manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_NORMAL)) reading = "Unavailable"
        onPauseOrDispose {
            manager.unregisterListener(listener)
            reading = null
        }
    }
    Panel {
        Section("Phone accelerometer")
        Metric("Live magnitude", reading ?: "Waiting for data…")
        Hint("Includes gravity. This reading describes the phone. It is never used to estimate an external target’s movement.")
    }
}
