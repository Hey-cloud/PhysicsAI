package org.physicsai.lab.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import kotlinx.coroutines.*
import org.physicsai.core.ProtectedExport
import org.physicsai.core.Record
import org.physicsai.lab.data.ProtectedFiles

/** Null entry opens an existing file. Keep secrets outside saved-state bundles. */
@Composable
internal fun ProtectedButton(entry: Record? = null) {
    var open by remember(entry) { mutableStateOf(false) }
    var input by remember { mutableStateOf<Uri?>(null) }
    val select = rememberLauncherForActivityResult(OpenDocument()) {
        if (it!=null) { input=it; open=true }
    }
    val exporting = entry!=null
    val label = if (exporting) "Export encrypted copy" else "Open encrypted copy"
    OutlinedButton({
        if (exporting) open=true else select.launch(arrayOf("*/*"))
    },Modifier.fillMaxWidth()) { Text(label) }
    if (open) ProtectedDialog(label,entry,input) { open=false; input=null }
}

@Composable
private fun ProtectedDialog(label: String, entry: Record?, source: Uri?, close: ()->Unit) {
    val context = LocalContext.current
    val files = remember(context) { ProtectedFiles(context.contentResolver) }
    val scope = rememberCoroutineScope()
    var phrase by remember { mutableStateOf("") }
    var confirmation by remember { mutableStateOf("") }
    var preview by remember { mutableStateOf<ProtectedExport.Preview?>(null) }
    var sealed by remember { mutableStateOf<ByteArray?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var saved by remember { mutableStateOf(false) }
    val exporting = entry!=null
    val ready = preview!=null || sealed!=null
    val valid = ProtectedExport.valid(phrase) && (!exporting || phrase==confirmation)

    fun perform(message: String, work: suspend ()->Unit) {
        busy=true
        status=""
        scope.launch {
            try { work() }
            catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { status=message }
            finally { busy=false }
        }
    }
    val save = rememberLauncherForActivityResult(
        CreateDocument(if (exporting) "application/octet-stream" else "application/json")
    ) { uri ->
        if (uri!=null && ready) perform("Could not finish writing. Check free space and use a new file.") {
            require(uri!=source)
            val bytes = sealed ?: requireNotNull(preview).json.encodeToByteArray()
            try { files.write(uri,bytes) } finally { if (!exporting) bytes.fill(0) }
            saved=true
            status=if (exporting) "Encrypted file saved." else "Unencrypted JSON saved."
        }
    }

    AlertDialog(onDismissRequest=close,
        properties=DialogProperties(securePolicy=SecureFlagPolicy.SecureOn),
        title={ Text(label) },text={
            Column(Modifier.verticalScroll(rememberScrollState()),verticalArrangement=Arrangement.spacedBy(10.dp)) {
                val unlocked = preview
                when {
                    saved -> Unit
                    unlocked!=null -> {
                        Section(unlocked.title)
                        Hint("File date · ${stamp(unlocked.createdMs)} · schema ${unlocked.schema}")
                        if (unlocked.notes.isNotBlank()) Text(unlocked.notes)
                        Hint("This preview does not verify who created the file. Saving a JSON copy exposes all exported details to the selected provider. Your journal remains unchanged.")
                    }
                    sealed!=null -> Hint("Your encrypted copy is ready. Choose a local folder to keep it on this device.")
                    busy -> Unit
                    else -> {
                        Hint(if (exporting) "Includes the title, notes and data from this entry. Camera images are excluded. Use a unique passphrase of 12 to 128 characters. A forgotten passphrase cannot be recovered."
                            else "Enter the passphrase for this PhysicsAI .paix file. You can view its notes and recover a JSON copy without importing it into your journal.")
                        @Composable
                        fun field(name:String, value:String, change:(String)->Unit) {
                            OutlinedTextField(value,{ if (it.length<=128) change(it) },Modifier.fillMaxWidth(),
                                label={ Text(name) },singleLine=true,
                                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Password,autoCorrectEnabled=false),
                                visualTransformation=PasswordVisualTransformation())
                        }
                        field("Passphrase",phrase) { phrase=it }
                        if (exporting) {
                            field("Repeat passphrase",confirmation) { confirmation=it }
                            if (confirmation.isNotEmpty() && confirmation!=phrase) Hint("Passphrases differ.")
                        }
                        if (phrase.isNotEmpty() && !ProtectedExport.valid(phrase)) Hint("Use 12 to 128 characters with some non-space text.")
                    }
                }
                if (busy) LinearProgressIndicator(Modifier.fillMaxWidth())
                if (status.isNotBlank()) Text(status,Modifier.semantics { liveRegion=LiveRegionMode.Polite })
            }
        },
        confirmButton={
            if (!saved) TextButton({
                if (ready) save.launch(if (exporting) "experiment.paix" else "experiment.json")
                else {
                    val secret=phrase.toCharArray()
                    phrase=""
                    confirmation=""
                    perform(if (exporting) "Unable to encrypt this entry. Maximum JSON size is 512 KiB."
                        else "Could not open this file. Check the passphrase, file version and contents.") {
                        try {
                            if (entry!=null) sealed=files.encrypt(entry,secret)
                            else preview=files.unlock(requireNotNull(source),secret)
                        } finally { secret.fill('\u0000') }
                    }
                }
            },enabled=!busy && (ready || valid)) {
                Text(when {
                    ready && exporting -> "Save encrypted file"
                    ready -> "Save unencrypted JSON"
                    exporting -> "Encrypt"
                    else -> "Unlock"
                })
            }
        },
        dismissButton={ TextButton(close) { Text(if (ready || saved) "Close" else "Cancel") } })
}
