package org.physicsai.lab.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.*
import java.util.concurrent.Executors
import kotlinx.coroutines.delay
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import org.physicsai.lab.device.*

@Composable
fun Live(hardware: Hardware, model: LabModel) {
    val context = LocalContext.current
    fun permitted() = context.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(permitted()) }
    var denied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        granted = it
        denied = !it
    }
    LifecycleResumeEffect(Unit) {
        granted = permitted()
        onPauseOrDispose { }
    }
    var rear by rememberSaveable { mutableStateOf(hardware.rear) }
    PageColumn {
        Header("Live observation", "Motion tracker")
        when {
            !hardware.rear && !hardware.front -> Hint("No built-in camera detected. The projectile lab and journal work offline.")
            !granted -> Panel {
                Section("Camera access")
                Hint("PhysicsAI analyzes frames locally. You can save positions, results and optional phone motion. No photos, video or audio are stored.")
                Button({ permission.launch(Manifest.permission.CAMERA) }, Modifier.fillMaxWidth()) {
                    Text("Allow camera")
                }
                if (denied) {
                    Hint("Access denied. You can still use Lab and Journal. To enable tracking, open Permissions and allow Camera.")
                    OutlinedButton({
                        context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            "package:${context.packageName}".toUri()))
                    }) { Text("Open app settings") }
                }
            }
            else -> key(rear) {
                CameraPanel(model, hardware, rear, if (hardware.rear && hardware.front) ({ rear = !rear }) else null)
            }
        }
    }
}

@Composable
private fun CameraPanel(model: LabModel, hardware: Hardware, rear: Boolean, switch: (() -> Unit)?) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val label = if (rear) "Rear" else "Front"
    var size by remember { mutableStateOf(Viewport(0, 0)) }
    val analyzer = remember(size) { CameraAnalysis(label, size) }
    var sharedClock by remember(analyzer) { mutableStateOf(false) }
    var syncRequested by remember(analyzer) { mutableStateOf(false) }
    var listening by remember(analyzer) { mutableStateOf(false) }
    var syncError by remember(analyzer) { mutableStateOf(false) }
    val executor = remember(analyzer) { Executors.newSingleThreadExecutor() }
    val view = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }
    val feed by analyzer.state.collectAsStateWithLifecycle()
    var error by remember { mutableStateOf<String?>(null) }
    var stale by remember(analyzer) { mutableStateOf(false) }
    var save by remember(analyzer) { mutableStateOf(false) }
    var scale by remember(analyzer) { mutableStateOf<Calibration?>(null) }
    var measuring by remember(analyzer) { mutableStateOf(false) }
    var first by remember(analyzer) { mutableStateOf<Point?>(null) }
    var reference by remember { mutableStateOf("") }
    var scaleError by remember { mutableStateOf(false) }
    val frozen = feed.frozen
    val syncCapable = sharedClock && hardware.available["Accelerometer"] == true
    if (syncRequested && syncCapable && frozen == null) {
        LifecycleResumeEffect(analyzer) {
            val listener = hardware.sensors?.let { PhoneMotion(it, analyzer.sensorSync) }
            listening = listener?.start() == true
            syncError = !listening
            onPauseOrDispose {
                listener?.stop()
                listening = false
            }
        }
    }
    val idle = feed.count == 0 && feed.lastFrame > 0 && !stale && error == null
    fun select(point: Point) {
        if (!idle) return
        if (measuring) {
            val a = first
            if (a == null) first = point
            else if (a.distance(point) < 24) scaleError = true
            else {
                scale = Calibration(a, point, reference.replace(',', '.').toDouble())
                measuring = false
                first = null
            }
        } else {
            val current = scale
            val includePhone = listening && syncRequested && sharedClock
            executor.execute { analyzer.select(point, current, includePhone) }
        }
    }
    DisposableEffect(analyzer, owner) {
        var active = true
        val controller = LifecycleCameraController(context)
        if (size.width > 0) {
            try {
                controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
                controller.cameraSelector = if (rear) CameraSelector.DEFAULT_BACK_CAMERA else CameraSelector.DEFAULT_FRONT_CAMERA
                controller.isPinchToZoomEnabled = false
                controller.isTapToFocusEnabled = false
                controller.setImageAnalysisAnalyzer(executor, analyzer)
                controller.bindToLifecycle(owner)
                view.controller = controller
                val init = controller.initializationFuture
                init.addListener({
                    if (active) try {
                        init.get()
                        sharedClock = sharesSensorClock(controller.cameraInfo)
                    } catch (_: Exception) { error = "Camera unavailable. Check access or try another lens." }
                }, ContextCompat.getMainExecutor(context))
            } catch (_: RuntimeException) {
                error = "Camera could not start. Check access or try another lens."
            }
        }
        onDispose {
            active = false
            view.controller = null
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            executor.shutdown()
        }
    }
    LifecycleResumeEffect(analyzer) {
        onPauseOrDispose {
            if (!executor.isShutdown) executor.execute { analyzer.stop("Observation interrupted.", false) }
            scale = null
            first = null
            measuring = false
        }
    }
    LaunchedEffect(analyzer) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            delay(250)
            val current = analyzer.state.value
            val age = SystemClock.elapsedRealtime() - (current.lastFrame.takeIf { it > 0 } ?: start)
            stale = current.frozen == null && age > if (current.lastFrame == 0L) 6000L else 1200L
            if (stale && current.count > 0) executor.execute { analyzer.stop("Camera stream interrupted.", false) }
        }
    }

    Box(Modifier.fillMaxWidth().heightIn(max = 440.dp).aspectRatio(1.15f).clip(RoundedCornerShape(20.dp))
        .background(Ink).onSizeChanged { size = Viewport(it.width, it.height) }) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        val tap by rememberUpdatedState<(Point) -> Unit> { select(it) }
        Canvas(Modifier.fillMaxSize().testTag("preview")
            .semantics { contentDescription = "Live camera preview. Tap a feature or use Track center." }
            .pointerInput(analyzer) { detectTapGestures { tap(Point(it.x.toDouble(), it.y.toDouble())) } }) {
            fun pos(pt: Point) = Offset(pt.x.toFloat(), pt.y.toFloat())
            if (measuring && first != null) drawCircle(Apricot, 6.dp.toPx(), pos(first!!))
            scale?.let {
                drawLine(Apricot, pos(it.first), pos(it.second), 3.dp.toPx())
                drawCircle(Apricot, 5.dp.toPx(), pos(it.first))
                drawCircle(Apricot, 5.dp.toPx(), pos(it.second))
            }
            if (frozen == null && !stale) {
                val last = feed.path.lastOrNull()
                if (last == null && !measuring) {
                    drawCircle(Color.Black, 12.dp.toPx(), center, style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, 12.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                } else if (last != null) {
                    feed.path.zipWithNext().forEach { (a, b) ->
                        drawLine(Mint, pos(a.position), pos(b.position), 3.dp.toPx())
                    }
                    val p = pos(last.position)
                    drawCircle(Color.Black, 10.dp.toPx(), p, style = Stroke(4.dp.toPx()))
                    drawCircle(Mint, 10.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    (feed.estimate as? Estimate.Forecast)?.let {
                        drawLine(Apricot, p, pos(it.at), 3.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 7f)))
                        drawCircle(Apricot, 4.dp.toPx(), pos(it.at))
                    }
                }
            }
        }
        Text(if (frozen != null) "Track stopped · preview live" else if (feed.count > 0) "● Recording positions" else "$label camera",
            Modifier.align(Alignment.TopStart).padding(10.dp).background(Ink, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp), color = Color.White,
            style = MaterialTheme.typography.labelMedium)
    }
    Section(error ?: when {
        stale -> "No camera frames. Reopen Live or check access."
        measuring -> if (first == null) "Tap the first endpoint." else "Tap the other endpoint."
        else -> feed.message
    })
    if (scaleError && measuring) Hint("Choose endpoints at least 24 preview pixels apart.")
    if (feed.count == 0) {
        if (idle && !measuring) {
            Button({ select(Point(size.width / 2.0, size.height / 2.0)) },
                Modifier.fillMaxWidth()) { Text("Track center") }
        }
        if (switch != null && !measuring) OutlinedButton(switch) { Text("Switch camera") }
        Hint("Keep the camera fixed. Tap a distinct pattern to record positions for up to 15 seconds or 600 samples. Stop and save before leaving this screen.")
        if (idle) Panel {
            Section("Distance scale")
            val calibrated = scale
            if (calibrated != null) {
                Metric("Reference", "${calibrated.metres.f(3)} m over ${calibrated.pixels.f(1)} px")
                TextButton({ scale = null }) { Text("Remove scale") }
            } else if (measuring) {
                TextButton({ measuring = false; first = null }) { Text("Cancel calibration") }
            } else {
                Hint("Optional. Place a known length in the motion plane, parallel to the screen. Tap its ends after entering the distance.")
                OutlinedTextField(reference, { reference = it.take(10) }, label = { Text("Reference length (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                val metres = reference.replace(',', '.').toDoubleOrNull()
                OutlinedButton({ measuring = true; scaleError = false },
                    enabled = metres != null && metres in .001..1000.0) { Text("Mark endpoints") }
            }
        }
        if (idle) Panel {
            Section("Phone motion")
            if (syncCapable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Include accelerometer", Modifier.weight(1f))
                    Switch(syncRequested, { syncRequested = it; syncError = false },
                        Modifier.semantics { contentDescription = "Include phone accelerometer" })
                }
                Hint(if (syncError) "Sensor unavailable. Only positions will be saved."
                    else "Optional. Pair camera frames with phone acceleration within 25 ms. Includes gravity and never changes the target forecast.")
            } else Hint("Synchronized phone data unavailable. A shared camera clock and accelerometer are required.")
        }
    } else {
        if (frozen == null) Button({ executor.execute { analyzer.stop() } }, Modifier.fillMaxWidth()) {
            Text("Stop tracking")
        } else {
            Button({ save = true }, Modifier.fillMaxWidth()) { Text("Save track") }
            OutlinedButton({ executor.execute { analyzer.reset() } }, Modifier.fillMaxWidth()) { Text("Discard and restart") }
        }
        Panel {
            Section(if (feed.count == 1) "1 observed position" else "${feed.count} observed positions")
            val sample = feed.path.last()
            Metric("Last x, y", "${sample.position.x.f(1)}, ${sample.position.y.f(1)} px")
            if (feed.count > 1) Metric("Patch correlation", sample.correlation.f(3))
            if (frozen?.phoneSync ?: listening) PhoneReading(sample)
            if (!stale) when (val estimate = feed.estimate) {
                is Estimate.Forecast -> Prediction(SavedForecast(estimate), frozen?.calibration ?: scale)
                is Estimate.Withheld -> Hint("No forecast. ${estimate.reason}")
                null -> Unit
            }
            Hint("Solid path shows observations. A dashed line projects steady motion. Correlation measures similarity only. Camera movement can invalidate the estimate.")
        }
        if (save && frozen != null) SaveDialog(model, "Save track", "Motion trial", { save = false }) { title, notes ->
            Record(title, notes, System.currentTimeMillis(), track = frozen)
        }
    }
}

@Composable
fun PhoneReading(sample: Observation) {
    val phone = sample.phone
    if (phone == null) Hint("No paired phone reading for this sample.")
    else {
        Metric("Phone incl. gravity", "${phone.magnitude.f()} m/s²")
        Metric("Sensor time offset", "${((phone.ns - sample.ns) * 1e-6).f(1)} ms")
    }
}

@Composable
fun Prediction(f: SavedForecast, calibration: Calibration?) {
    val speed = kotlin.math.hypot(f.vx, f.vy)
    Section("Forecast · +${f.horizonS.f()} s")
    Metric("Projected x, y", "${f.at.x.f(1)}, ${f.at.y.f(1)} px")
    Metric("Fitted speed", "${speed.f(1)} px/s")
    if (calibration != null) {
        Metric("Planar estimate", "${(speed * calibration.metresPerPixel).f(3)} m/s")
        Hint("Scale assumes fixed depth and camera. Perspective and endpoint errors are unquantified.")
    }
    Metric("RMS fit error", "${f.rmsPx.f()} px")
    Hint("Fit error describes spread in ${f.count} past positions over ${f.spanS.f()} s. Future error is unknown.")
}
