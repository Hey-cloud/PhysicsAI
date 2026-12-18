package org.physicsai.lab.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.physicsai.lab.device.CalibrationKit

@Composable
internal fun PatternButton() {
    val resolver=LocalContext.current.contentResolver
    val scope=rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    val save=rememberLauncherForActivityResult(CreateDocument("application/pdf")) { uri ->
        if (uri!=null) scope.launch {
            busy=true
            try {
                withContext(Dispatchers.IO) {
                    checkNotNull(resolver.openOutputStream(uri,"wt")).use { CalibrationKit.write(it) }
                }
                message="Saved. Print both A4 pages at actual size and verify the 100 mm line."
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { message="Could not create the pattern. Try another local folder." }
            finally { busy=false }
        }
    }
    OutlinedButton({ save.launch("PhysicsAI-calibration.pdf") },Modifier.fillMaxWidth(),enabled=!busy) {
        Text("Save printable camera kit")
    }
    if (message.isNotEmpty()) Hint(message)
}
