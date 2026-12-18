package org.physicsai.lab.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.camera.core.CameraSelector
import androidx.camera.view.LifecycleCameraController
import androidx.camera.view.PreviewView
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import org.physicsai.lab.device.PipReader

/** User-initiated inspection of a visible face. No pixels leave this dialog. */
@Composable
internal fun PipScan(label: String,accept: (Int)->Unit) {
    val context=LocalContext.current
    if (ContextCompat.checkSelfPermission(context,Manifest.permission.CAMERA)!=PackageManager.PERMISSION_GRANTED) return
    var open by remember { mutableStateOf(false) }
    TextButton({ open=true }) { Text("Scan $label") }
    if (!open) return
    val owner=LocalLifecycleOwner.current
    val preview=remember(owner) { PreviewView(context).apply {
        implementationMode=PreviewView.ImplementationMode.COMPATIBLE
        scaleType=PreviewView.ScaleType.FILL_CENTER
        contentDescription="Rear camera for visible $label"
    } }
    var error by remember { mutableStateOf("") }
    var candidates by remember { mutableStateOf(emptySet<Int>()) }
    var busy by remember { mutableStateOf(false) }
    val scope=rememberCoroutineScope()
    DisposableEffect(owner,preview) {
        val controller=LifecycleCameraController(context)
        try {
            controller.cameraSelector=CameraSelector.DEFAULT_BACK_CAMERA
            controller.setEnabledUseCases(0)
            controller.bindToLifecycle(owner)
            preview.controller=controller
        } catch (_: RuntimeException) { error="Camera unavailable. Enter the face manually." }
        onDispose { preview.controller=null; controller.unbind() }
    }
    AlertDialog(onDismissRequest={ open=false },title={ Text("Read $label · experimental") },text={
        Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Hint("Show one full face with contrasting round pips against a plain background. Keep its outline clear. Move the phone only before calibration or after locking.")
            AndroidView(factory={ preview },modifier=Modifier.fillMaxWidth().aspectRatio(1f))
            Button({
                candidates=emptySet()
                error=""
                busy=true
                scope.launch {
                    try {
                        val frame=checkNotNull(preview.bitmap)
                        val found=withContext(Dispatchers.Default) { PipReader.read(frame) }
                        candidates=found
                        if (found.isEmpty()) error="No reliable pattern. Change angle or lighting, or enter by hand."
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { error="No frame available. Wait for the preview and try again." }
                    finally { busy=false }
                }
            },enabled=!busy) { Text("Count visible pips") }
            if (busy) LinearProgressIndicator()
            if (error.isNotEmpty()) Text(error)
            if (candidates.isNotEmpty()) {
                Hint("Check the suggestion against the visible face. You can correct it before confirming.")
                candidates.forEach { n ->
                    OutlinedButton({ accept(n); open=false }) { Text("Use $n for $label") }
                }
            }
        }
    },confirmButton={ TextButton({ open=false }) { Text("Return to manual entry") } })
}
