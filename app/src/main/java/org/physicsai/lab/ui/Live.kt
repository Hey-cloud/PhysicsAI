package org.physicsai.lab.ui

import android.Manifest
import android.hardware.Sensor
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
fun Live(hardware: Hardware, model: LabModel,guided: Boolean=false,exit: ()->Unit={}) {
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
    val pending by model.pendingTrack.collectAsStateWithLifecycle()
    val cup by model.pendingCup.collectAsStateWithLifecycle()
    var marker by rememberSaveable { mutableStateOf(false) }
    val checking by model.checkingRecovery.collectAsStateWithLifecycle()
    val failed by model.recoveryError.collectAsStateWithLifecycle()
    var confirmRemoval by remember { mutableStateOf(false) }
    PageColumn {
        Header("Live observation", "Motion tracker")
        when {
            checking -> LinearProgressIndicator(Modifier.fillMaxWidth())
            guided && pending==null && !failed && hardware.rear && granted -> GuidedMotion(model,cup,exit)
            failed -> Panel {
                Section("Recovery unavailable")
                Hint("Reopen PhysicsAI to retry. If the draft cannot be read, discard it to resume recording. This leaves saved journal entries unchanged.")
                OutlinedButton({ confirmRemoval=true }) { Text("Remove unreadable draft") }
                if (confirmRemoval) AlertDialog(onDismissRequest={ confirmRemoval=false },
                    title={ Text("Discard the recovery draft?") },
                    text={ Text("Any unsaved positions in this draft will be lost.") },
                    confirmButton={ TextButton({ confirmRemoval=false; model.forgetUnreadable() }) { Text("Discard") } },
                    dismissButton={ TextButton({ confirmRemoval=false }) { Text("Cancel") } })
            }
            pending != null -> PendingTrack(model, requireNotNull(pending))
            cup != null -> PendingCup(model,requireNotNull(cup))
            !hardware.rear && !hardware.front -> Hint("No built-in camera detected. The projectile lab and journal work offline.")
            !granted -> Panel {
                Section("Camera access")
                Hint("PhysicsAI analyzes frames locally. Save positions and results, with optional phone motion or small grayscale images. Image capture is off by default. No video or audio is recorded.")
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
            marker && hardware.rear -> PoseCamera(model) { marker=false }
            else -> key(rear) {
                CameraPanel(model, hardware, rear, if (hardware.rear && hardware.front) ({ rear = !rear }) else null) {
                    marker=true
                }
            }
        }
    }
}

@Composable
private fun CameraPanel(model: LabModel, hardware: Hardware, rear: Boolean, switch: (() -> Unit)?,marker: ()->Unit) {
    val context = LocalContext.current
    val owner = LocalLifecycleOwner.current
    val label = if (rear) "Rear" else "Front"
    var size by remember { mutableStateOf(Viewport(0, 0)) }
    val analyzer = remember(size) { CameraAnalysis(label, size, model::finishTrack) { model.checkpoint(it) } }
    var sharedClock by remember(analyzer) { mutableStateOf(false) }
    var syncRequested by remember(analyzer) { mutableStateOf(false) }
    var listening by remember(analyzer) { mutableStateOf(false) }
    var syncError by remember(analyzer) { mutableStateOf(false) }
    var gyroRequested by remember(analyzer) { mutableStateOf(false) }
    var gyroListening by remember(analyzer) { mutableStateOf(false) }
    var autoSave by remember(analyzer) { mutableStateOf(false) }
    var recover by remember(analyzer) { mutableStateOf(false) }
    var keepFrames by remember(analyzer) { mutableStateOf(false) }
    var searchOnLoss by remember(analyzer) { mutableStateOf(false) }
    var guided by remember(analyzer) { mutableStateOf(false) }
    var paired by remember(analyzer) { mutableStateOf(false) }
    var lidCenter by remember(analyzer) { mutableStateOf<Point?>(null) }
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
    var saveRuler by remember(analyzer) { mutableStateOf(false) }
    var ruler by remember(analyzer) { mutableStateOf<Ruler?>(null) }
    var measuringObject by remember(analyzer) { mutableStateOf(false) }
    var tapError by remember { mutableStateOf("") }
    var lengthError by remember { mutableStateOf("") }
    var showBounds by remember { mutableStateOf(false) }
    var scale by remember(analyzer) { mutableStateOf<Calibration?>(null) }
    val overlays = remember(analyzer,scale) { Overlays() }
    var surface by remember(analyzer) { mutableStateOf<SurfaceTool?>(null) }
    val plan = remember(overlays.scene,scale) {
        scale?.let { overlays.scene?.plan(it) }.orEmpty()
    }
    var measuring by remember(analyzer) { mutableStateOf(false) }
    var first by remember(analyzer) { mutableStateOf<Point?>(null) }
    var reference by remember { mutableStateOf("") }
    var scaleError by remember { mutableStateOf(false) }
    val frozen = feed.frozen
    val syncCapable = sharedClock && hardware.available["Accelerometer"] == true
    val gyroCapable = sharedClock && hardware.available["Gyroscope"] == true
    if (gyroRequested && gyroCapable && frozen == null) {
        LifecycleResumeEffect(analyzer) {
            val listener = hardware.sensors?.let { PhoneMotion(it, analyzer.gyroSync, Sensor.TYPE_GYROSCOPE) }
            gyroListening = listener?.start() == true
            onPauseOrDispose {
                listener?.stop()
                gyroListening = false
            }
        }
    }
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
        surface?.let { it.select(point); return }
        if (measuring) {
            val a = first
            if (a == null) first = point
            else if (a.distance(point) < (if (measuringObject) 8.0 else 24.0)) scaleError = true
            else {
                if (measuringObject) {
                    ruler = Ruler(requireNotNull(scale), a, point, label, size.width, size.height)
                } else {
                    scale = Calibration(a, point, reference.replace(',', '.').toDouble(),
                        if (showBounds) tapError.replace(',', '.').toDouble() else null,
                        if (showBounds) lengthError.replace(',', '.').toDouble() else null)
                }
                measuring = false
                measuringObject = false
                first = null
            }
        } else if (ruler == null) {
            if (paired && lidCenter == null) {
                lidCenter = point
                return
            }
            val center = lidCenter ?: point
            val mark = if (paired) point else null
            lidCenter = null
            val current = scale
            val includePhone = listening && syncRequested && sharedClock
            val includeGyro = gyroListening && gyroRequested && sharedClock
            val automatic = autoSave
            val snapshots = keepFrames
            val search = searchOnLoss
            val useGuided=guided && mark==null
            val useRecovery=recover
            executor.execute { analyzer.select(center, current, includePhone, includeGyro, automatic, snapshots, search, mark, useGuided, useRecovery) }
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
            executor.execute { analyzer.interrupt() }
            executor.shutdown()
        }
    }
    LifecycleResumeEffect(analyzer) {
        onPauseOrDispose {
            if (!executor.isShutdown) executor.execute { analyzer.interrupt() }
            scale = null
            surface?.invalidate("Camera paused. Mark the rectangle again.")
            first = null
            measuring = false
            measuringObject = false
            ruler = null
            saveRuler = false
            keepFrames = false
            searchOnLoss = false
            paired = false
            lidCenter = null
        }
    }
    LaunchedEffect(analyzer) {
        val start = SystemClock.elapsedRealtime()
        while (true) {
            delay(250)
            val current = analyzer.state.value
            val age = SystemClock.elapsedRealtime() - (current.lastFrame.takeIf { it > 0 } ?: start)
            stale = current.frozen == null && age > if (current.lastFrame == 0L) 6000L else 1200L
            if (stale) surface?.invalidate("Camera interrupted. Mark the rectangle again.")
            if (stale && current.count > 0) executor.execute { analyzer.stop("Camera stream interrupted.", false) }
        }
    }

    Box(Modifier.fillMaxWidth().wrapContentWidth().widthIn(max=506.dp).fillMaxWidth()
        .aspectRatio(1.15f).clip(RoundedCornerShape(20.dp))
        .background(Ink).onSizeChanged { size = Viewport(it.width, it.height) }) {
        AndroidView(factory = { view }, modifier = Modifier.fillMaxSize())
        val tap by rememberUpdatedState<(Point) -> Unit> { select(it) }
        Canvas(Modifier.fillMaxSize().testTag("preview")
            .semantics { contentDescription = surface?.prompt ?: "Live camera preview. Tap a feature or use Track center." }
            .pointerInput(analyzer) { detectTapGestures { tap(Point(it.x.toDouble(), it.y.toDouble())) } }) {
            surface?.let {
                if (idle) it.draw(this)
                return@Canvas
            }
            fun pos(pt: Point) = Offset(pt.x.toFloat(), pt.y.toFloat())
            if (frozen==null && !stale && error==null && ruler==null && !measuring)
                scale?.let { drawReference(overlays,it,plan) }
            lidCenter?.let { drawCircle(Apricot, 7.dp.toPx(), pos(it)) }
            if (measuring && first != null) drawCircle(Apricot, 6.dp.toPx(), pos(first!!))
            scale?.let {
                drawLine(Apricot, pos(it.first), pos(it.second), 3.dp.toPx())
                drawCircle(Apricot, 5.dp.toPx(), pos(it.first))
                drawCircle(Apricot, 5.dp.toPx(), pos(it.second))
            }
            ruler?.let {
                drawLine(Ink, pos(it.start), pos(it.end), 6.dp.toPx())
                drawLine(Mint, pos(it.start), pos(it.end), 3.dp.toPx())
                drawCircle(Mint, 5.dp.toPx(), pos(it.start))
                drawCircle(Mint, 5.dp.toPx(), pos(it.end))
            }
            if (frozen == null && !stale && ruler == null && error == null) {
                val last = feed.path.lastOrNull()
                if (last == null && !measuring) {
                    drawCircle(Color.Black, 12.dp.toPx(), center, style = Stroke(4.dp.toPx()))
                    drawCircle(Color.White, 12.dp.toPx(), center, style = Stroke(2.dp.toPx()))
                } else if (last != null) {
                    drawMotion(overlays,feed.path,feed.estimate as? Estimate.Forecast)
                    val p = pos(last.position)
                    feed.headingMark?.let {
                        drawLine(Apricot,p,pos(it),3.dp.toPx())
                        drawCircle(Apricot,6.dp.toPx(),pos(it))
                    }
                    drawCircle(Color.Black, 10.dp.toPx(), p, style = Stroke(4.dp.toPx()))
                    drawCircle(Mint, 10.dp.toPx(), p, style = Stroke(2.dp.toPx()))
                    for (possible in feed.searchCenters) {
                        drawCircle(Ink, 6.dp.toPx(), pos(possible), style = Stroke(4.dp.toPx()))
                        drawCircle(Apricot, 6.dp.toPx(), pos(possible), style = Stroke(2.dp.toPx()))
                    }
                }
            }
        }
        Text(when {
            surface!=null -> "Surface · fixed camera"
            frozen != null -> "Track stopped"
            feed.searchCenters.isNotEmpty() -> "Searching · estimated paths"
            feed.count > 0 && keepFrames -> "● Positions + frames"
            feed.count > 0 -> "● Recording positions"
            keepFrames -> "Frames enabled · tap to start"
            else -> "$label camera"
        },
            Modifier.align(Alignment.TopStart).padding(10.dp).background(Ink, RoundedCornerShape(9.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp), color = Color.White,
            style = MaterialTheme.typography.labelMedium)
    }
    surface?.let {
        error?.let { reason -> Hint(reason) }
        it.Controls(model,idle) { surface=null }
        return
    }
    Section(error ?: when {
        stale -> "No camera frames. Reopen Live or check access."
        ruler != null -> "Ruler reading"
        measuring -> if (first == null) "Tap the first endpoint." else "Tap the other endpoint."
        lidCenter != null -> "Tap the second mark on the rim."
        paired && feed.count == 0 && feed.message.startsWith("Tap a textured") -> "Tap the center of the lid or wheel."
        else -> feed.message
    })
    if (scaleError && measuring) Hint("Choose endpoints at least ${if (measuringObject) 8 else 24} preview pixels apart.")
    val reading = ruler
    // A transient frame stall should hide the drawing, without discarding an open settings panel.
    if (feed.count==0 && !measuring && reading==null && lidCenter==null && error==null) {
        OverlayPanel(model,overlays,scale != null)
        if (rear && idle && scale==null) Button(marker,Modifier.fillMaxWidth()) {
            Text("Calibrate and track in 3D")
        }
        if (scale==null && idle) OutlinedButton({ surface=SurfaceTool() },Modifier.fillMaxWidth()) {
            Text("Angled surface view")
        }
    }
    if (reading != null) {
        Panel { RulerReading(reading) }
        Button({ saveRuler = true }, Modifier.fillMaxWidth()) { Text("Save measurement") }
        OutlinedButton({ ruler = null }) { Text("Back to tracking") }
        if (saveRuler) SaveDialog(model, "Save measurement", "Ruler trial", { saveRuler = false }) { title, notes ->
            Record(title, notes, System.currentTimeMillis(), ruler = reading)
        }
    } else if (feed.count == 0) {
        if (idle && !measuring) {
            if (rear && scale != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Track two marks", Modifier.weight(1f))
                    Switch(paired, {
                        paired = it
                        lidCenter = null
                        if (it) searchOnLoss = false
                        if (it) guided = false
                    }, Modifier.semantics { contentDescription = "Track two marks" })
                }
                if (paired) {
                    Hint("For a lid or wheel, tap the center first and then a mark on the rim, at least 36 preview pixels apart. Start still. Move slowly after the line appears. Losing either mark ends the track.")
                    if (lidCenter != null) TextButton({ lidCenter = null }) { Text("Reselect center") }
                }
            }
            if (scale != null && !paired) OutlinedButton({
                measuringObject = true; measuring = true; scaleError = false
            }, Modifier.fillMaxWidth()) { Text("Measure a length") }
            if (!paired) Button({ select(Point(size.width / 2.0, size.height / 2.0)) },
                Modifier.fillMaxWidth()) { Text("Track center") }
        }
        if (switch != null && !measuring) OutlinedButton(switch) { Text("Switch camera") }
        Hint("Keep the camera fixed. Tap a distinct pattern to record positions for up to 15 seconds or 600 samples. Leaving stops the track. Return to Live to save it.")
        if (idle) Panel {
            Section("Distance scale")
            val calibrated = scale
            if (measuring) {
                TextButton({ measuring = false; measuringObject = false; first = null }) { Text("Cancel marking") }
            } else if (calibrated != null) {
                Metric("Reference", "${calibrated.metres.f(3)} m over ${calibrated.pixels.f(1)} px")
                Metric("Scale", "${(1000 * calibrated.metresPerPixel).f(3)} mm/px")
                calibrated.bounds?.let { Hint("Scale bounds ${(it.start * 1000).f(3)} to ${(it.endInclusive * 1000).f(3)} mm/px.") }
                TextButton({ scale = null; paired = false; lidCenter = null }) { Text("Remove scale") }
            } else {
                Hint("Optional. Place a known length in the motion plane, parallel to the screen. Tap its ends after entering the distance.")
                OutlinedTextField(reference, { reference = it.take(10) }, label = { Text("Reference length (m)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                val metres = reference.replace(',', '.').toDoubleOrNull()
                TextButton({ showBounds = !showBounds }) { Text(if (showBounds) "Remove error bounds" else "Add error bounds") }
                if (showBounds) {
                    Hint("Enter a maximum error for each tap (under 12 px) and for the reference length. These are your assumptions.")
                    OutlinedTextField(tapError, { tapError = it.take(10) }, label = { Text("Tap radius (px)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(lengthError, { lengthError = it.take(10) }, label = { Text("Reference error (m)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
                val dr = tapError.replace(',', '.').toDoubleOrNull()
                val dl = lengthError.replace(',', '.').toDoubleOrNull()
                val valid = !showBounds || (dr != null && dr >= 0 && dr < 12 &&
                    dl != null && dl >= 0 && metres != null && dl < metres)
                OutlinedButton({ measuring = true; scaleError = false },
                    enabled = valid && metres != null && metres in .001..1000.0) { Text("Mark endpoints") }
            }
        }
        if (idle) Panel {
            Section("Recording")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Motion-guided tracking", Modifier.weight(1f))
                Switch(guided,{ guided=it },Modifier.semantics { contentDescription="Motion-guided tracking" },enabled=!paired)
            }
            Hint(if (guided) "Experimental single point. Uses recent motion to search farther and checks the match backward. Can cost more time and still lose fast or changing targets."
                else "Standard tracking uses a fixed search area. Switch off two marks to try motion guidance.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Save on stop", Modifier.weight(1f))
                Switch(autoSave, { autoSave = it }, Modifier.semantics { contentDescription = "Automatically save tracks on stop" })
            }
            Hint("When enabled, even interrupted tracks go to Journal.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Keep recovery draft",Modifier.weight(1f))
                Switch(recover,{ recover=it },Modifier.semantics { contentDescription="Keep recovery draft" })
            }
            Hint("Optional. Keep positions, calibration and patch statistics locally about once a second until saved or discarded. Excludes images and phone readings. Open Live after a restart to recover the last completed write.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Include local frames", Modifier.weight(1f))
                Switch(keepFrames, { keepFrames = it }, Modifier.semantics { contentDescription = "Include local grayscale images" })
            }
            Hint("Optional. Capture up to two small grayscale images per second during this track. The entire preview can appear. Saved images stay in the app and are excluded from exports.")
            if (keepFrames && autoSave) Section("Frames will be saved automatically.")
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Search after loss", Modifier.weight(1f))
                Switch(searchOnLoss, { searchOnLoss = it }, Modifier.semantics { contentDescription = "Search after loss" }, enabled = !paired)
            }
            Hint("Optional. With a steady track, look for a matching patch for up to one second after loss. A possible return is stored separately. Missing points stay blank.")
            Section("Phone motion")
            if (syncCapable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Include accelerometer", Modifier.weight(1f))
                    Switch(syncRequested, { syncRequested = it; syncError = false },
                        Modifier.semantics { contentDescription = "Include phone accelerometer" })
                }
                Hint(if (syncError) "Sensor unavailable. Only positions will be saved."
                    else "Optional. Pair camera frames with phone acceleration within 25 ms. Includes gravity and never changes the target forecast.")
            }
            if (gyroCapable) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Include gyroscope", Modifier.weight(1f))
                    Switch(gyroRequested, { gyroRequested = it }, Modifier.semantics { contentDescription = "Include phone gyroscope" })
                }
                Hint(if (gyroRequested && !gyroListening) "Waiting for gyroscope." else "Phone rotation rate in rad/s, paired within 25 ms.")
            }
            if (!syncCapable && !gyroCapable) Hint("Synchronized phone data unavailable. A shared camera clock and motion sensor are required.")
        }
    } else {
        if (frozen == null) Button({ executor.execute { analyzer.stop() } }, Modifier.fillMaxWidth()) {
            Text("Stop tracking")
        }
        Panel {
            Section(if (feed.count == 1) "1 observed position" else "${feed.count} observed positions")
            val sample = feed.path.last()
            feed.firstNs?.let { Metric("Elapsed","${((sample.ns-it)*1e-9).f(2)} s") }
            feed.qualityWarning?.let { Hint(it) }
            feed.headingMark?.let {
                Metric("Marker heading", "${Math.toDegrees(markerAngle(sample.position,it)).f(1)}°")
            }
            Metric("Last x, y", "${sample.position.x.f(1)}, ${sample.position.y.f(1)} px")
            if (feed.count > 1) Metric("Patch correlation", sample.correlation.f(3))
            if (listening || gyroListening) PhoneReading(sample, listening, gyroListening)
            if (!stale) when (val estimate = feed.estimate) {
                is Estimate.Forecast -> Prediction(SavedForecast(estimate), frozen?.calibration ?: scale)
                is Estimate.Withheld -> Hint("No forecast. ${estimate.reason}")
                null -> Unit
            }
            Hint("Solid path shows observations. A dashed line projects steady motion. Correlation measures similarity only. Camera movement can invalidate the estimate.")
        }
    }
}

@Composable
fun PhoneReading(sample: Observation, showAcceleration: Boolean, showGyro: Boolean) {
    if (showGyro) {
        val g = sample.gyro
        if (g == null) Hint("No paired gyroscope reading.")
        else {
            Metric("Phone rotation", "${g.magnitude.f(3)} rad/s")
            Metric("Gyro time offset", "${((g.ns - sample.ns) * 1e-6).f(1)} ms")
        }
    }
    if (!showAcceleration) return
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
