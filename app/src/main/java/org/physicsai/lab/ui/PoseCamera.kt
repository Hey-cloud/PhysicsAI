package org.physicsai.lab.ui

import android.os.SystemClock
import androidx.activity.compose.BackHandler
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.CameraSelector
import androidx.camera.core.ZoomState
import androidx.camera.view.CameraController
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Observer
import androidx.lifecycle.compose.*
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import org.physicsai.lab.device.*
import java.util.concurrent.Executors

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
@Composable
internal fun PoseCamera(model: LabModel,exit: ()->Unit) {
    val context=LocalContext.current
    val owner=LocalLifecycleOwner.current
    val processor=remember(owner) { PoseAnalysis(model::finishCup) }
    val worker=remember(processor) { Executors.newSingleThreadExecutor() }
    val preview=remember(processor) {
        PreviewView(context).apply {
            implementationMode=PreviewView.ImplementationMode.COMPATIBLE
            scaleType=PreviewView.ScaleType.FILL_CENTER
        }
    }
    var error by remember(processor) { mutableStateOf(false) }
    var stale by remember(processor) { mutableStateOf(false) }
    val state by processor.state.collectAsStateWithLifecycle()
    fun send(action: PoseAnalysis.()->Unit) {
        if (!worker.isShutdown) worker.execute { processor.action() }
    }
    DisposableEffect(processor) {
        val controller=LifecycleCameraController(context)
        var active=true
        var observer: Observer<ZoomState>?=null
        try {
            controller.cameraSelector=CameraSelector.DEFAULT_BACK_CAMERA
            controller.setEnabledUseCases(CameraController.IMAGE_ANALYSIS)
            controller.isPinchToZoomEnabled=false
            controller.isTapToFocusEnabled=false
            controller.setImageAnalysisAnalyzer(worker,processor)
            controller.bindToLifecycle(owner)
            preview.controller=controller
            val init=controller.initializationFuture
            init.addListener({
                if (active) try {
                    init.get()
                    val info=requireNotNull(controller.cameraInfo)
                    val lens=Camera2CameraInfo.from(info).cameraId
                    val watch=Observer<ZoomState> { zoom ->
                        processor.lensState=LensState(lens,zoom.zoomRatio.toDouble())
                    }
                    observer=watch
                    info.zoomState.observe(owner,watch)
                } catch (_: Exception) { error=true }
            },ContextCompat.getMainExecutor(context))
        } catch (_: RuntimeException) { error=true }
        onDispose {
            active=false
            observer?.let { controller.cameraInfo?.zoomState?.removeObserver(it) }
            preview.controller=null
            controller.clearImageAnalysisAnalyzer()
            controller.unbind()
            send { interrupt() }
            worker.shutdown()
        }
    }
    LifecycleResumeEffect(processor) {
        onPauseOrDispose { send { interrupt() } }
    }
    LaunchedEffect(processor) {
        val opened=SystemClock.elapsedRealtime()
        while (true) {
            delay(200)
            val now=SystemClock.elapsedRealtime()
            val s=processor.state.value
            stale=if (s.lastFrame==0L) now-opened>7000 else now-s.lastFrame>900
            if (stale && s.recording) send { interrupt("Camera stream interrupted.") }
        }
    }
    BackHandler { if (state.recording) send { stop() } else exit() }
    Section("3D cup tracking · experimental")
    val ready=state.stream!=null && !stale && !error && !state.busy
    val profile=state.profile
    val image: @Composable (Float)->Unit = { ratio ->
        Box(Modifier.fillMaxWidth().aspectRatio(ratio)
            .clip(RoundedCornerShape(20.dp)).background(Ink)) {
            AndroidView(factory={ preview },modifier=Modifier.fillMaxSize())
            Canvas(Modifier.fillMaxSize().semantics { contentDescription="Rear camera and detected marker outlines" }) {
                if (!stale) for (shape in state.overlay) {
                    val color=if (state.frame?.loss==null) Mint else Apricot
                    fun at(i: Int)=Offset(shape[i].x.toFloat(),shape[i].y.toFloat())
                    for (i in shape.indices) drawLine(color,at(i),at((i+1)%shape.size),3.dp.toPx())
                    if (shape.isNotEmpty()) drawCircle(color,5.dp.toPx(),at(0))
                }
            }
        }
    }
    val controls: @Composable ()->Unit = {
        Text(when {
            error -> "Rear camera unavailable. Return to Live and check access."
            state.busy -> state.message
            stale -> "No recent frames. Reopen the camera if this persists."
            else -> state.message
        },style=MaterialTheme.typography.titleMedium)
        if (profile==null) {
            Button({ send { take() } },Modifier.fillMaxWidth(),enabled=ready && state.views<Checker.LIMIT) {
                Text("Capture board view · ${state.views} / ${Checker.REQUIRED} minimum")
            }
            if (state.busy) LinearProgressIndicator(Modifier.fillMaxWidth())
        } else if (state.recording) {
            Button({ send { stop() } },Modifier.fillMaxWidth()) { Text("Stop and review") }
            Hint("${state.accepted} of ${state.count} frames accepted · up to 240 frames or 20 s")
        } else {
            Button({ send { start() } },Modifier.fillMaxWidth(),enabled=ready && state.frame?.lid!=null) {
                Text("Record 3D motion")
            }
        }
    }
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (maxWidth>=540.dp) {
            Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                Box(Modifier.weight(1f)) { image(4f/3f) }
                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(12.dp)) { controls() }
            }
        } else Column(verticalArrangement=Arrangement.spacedBy(16.dp)) {
            image(1.18f)
            controls()
        }
    }
    if (profile==null) {
        CalibrationControls(model,state,ready,{ send { take(it) } },{ send { solve() } },
            { send { undo() } },{ send { reset() } })
    } else {
        if (!state.recording) {
            SaveCameraStudy(model,CameraStudy(profile,recheckPx=state.verifyPx)) {}
            TargetChoices(state) { target,table -> send { mode(target,table) } }
        }
        if (ready && state.frame?.lid!=null) {
            PoseReading(requireNotNull(state.frame),state.rates,state.table,state.spread)
        } else if (ready) Hint("Show all target edges and keep them sharp. If two poses fit, tilt the camera slightly before recording.")
        if (!state.recording) {
            ProfileReadings(profile,state.verifyPx)
            OutlinedButton({ send { reset() } },Modifier.fillMaxWidth()) { Text("Start calibration again") }
        }
    }
    if (!state.recording) OutlinedButton(exit,Modifier.fillMaxWidth()) { Text("Back to planar tracking") }
}

@Composable
private fun CalibrationControls(model: LabModel,s: MarkerFeed,ready: Boolean,
                                take: (CameraProfile?)->Unit,solve: ()->Unit,undo: ()->Unit,reset: ()->Unit) {
    val history by model.history.collectAsStateWithLifecycle()
    val entries=history.filter { it.category=="Camera calibration" }
    var choose by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    var issue by remember { mutableStateOf("") }
    if (s.views>0) {
        Button(solve,Modifier.fillMaxWidth(),enabled=ready && s.views>=Checker.REQUIRED) { Text("Calculate calibration") }
        Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton(undo,enabled=ready) { Text("Undo view") }
            TextButton(reset,enabled=ready) { Text("Reset views") }
        }
    }
    if (entries.isNotEmpty() && s.views==0) {
        OutlinedButton({ choose=!choose },Modifier.fillMaxWidth()) { Text("Recheck saved calibration") }
        if (choose) {
            Hint("Show the checkerboard at a clear angle. Choose a saved profile to check it on the next frame.")
            entries.forEach { item ->
                TextButton({
                    scope.launch {
                        issue=""
                        try {
                            val profile=requireNotNull(model.read(item.id)?.cameraStudy?.profile)
                            take(profile)
                        } catch (cancel: CancellationException) { throw cancel }
                        catch (_: Exception) { issue="Cannot open this profile. Try a new calibration." }
                    }
                },enabled=ready) { Text("${item.title} · ${stamp(item.createdMs)}") }
            }
            if (issue.isNotEmpty()) Hint(issue)
        }
    }
    Panel {
        Section(when (s.views) {
            0 -> "1  ·  Prepare the board"
            in 1..4 -> "2  ·  Cover the image"
            in 5..9 -> "3  ·  Tilt in both directions"
            else -> "4  ·  Two independent checks"
        })
        Hint(when (s.views) {
            0 -> "Use the first page of the camera kit. Print A4 at 100%, verify the ruler and mount the sheet flat. Fix the rear camera. Hold the whole grid still and tap Capture."
            in 1..4 -> "Move the board toward each corner and vary the distance. Keep all edges and the white border visible."
            in 5..9 -> "Tilt the board 20–35° toward the left, right, top and bottom. Stop moving before each capture."
            else -> "The last two views are held out to check the fit. Use new angles and distances. After 12 views, calculate or add up to 20 views."
        })
        if (s.views==0) PatternButton()
        s.stream?.let { Hint("Rear · ${it.width} × ${it.height} · ${it.rotation}° · ${it.zoom.f(2)}× zoom") }
        Hint("Leaving the camera clears unsaved calibration. Only detected points are processed. No calibration photos are stored.")
    }
}

@Composable
private fun TargetChoices(s: MarkerFeed,mode: (Fiducial,Boolean)->Unit) {
    Panel {
        Section("Mount the lid target")
        Hint("Use page 2 at actual size. Attach the print flat and centred. The estimate follows the printed centre. Depth is measured along the optical axis.")
        listOf(Fiducial.LID,Fiducial.STRIP).forEach { target ->
            FilterChip(s.target==target,{ mode(target,s.table) },label={
                Text(if (target==Fiducial.LID) "Single · ID 0 · 40 mm" else "Strip · IDs 2 and 3")
            })
        }
        FilterChip(s.table,{ mode(s.target,!s.table) },label={ Text("Use table reference · ID 1") })
        Hint(if (s.table) "Secure the 60 mm table marker and keep it in view. The table sets the axes. Movement of either camera or reference can interrupt measurement."
            else "Camera coordinates. Keep the phone fixed. Camera motion can look like cup motion.")
        Hint("This tool measures a lid. The planar dice solver cannot use these tracks.")
    }
}
