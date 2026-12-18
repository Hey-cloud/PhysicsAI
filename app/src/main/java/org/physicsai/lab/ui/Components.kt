package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import org.physicsai.core.Record
import org.physicsai.lab.LabModel

val Ink = Color(0xFF0D343B)
val Mint = Color(0xFF79EDD0)
val Apricot = Color(0xFFFFBA83)
fun Double.f(digits: Int = 2) = String.format(Locale.US, "%.${digits}f", this)
fun stamp(ms: Long): String = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    .format(DateTimeFormatter.ofPattern("MMM d, yyyy · HH:mm"))

@Composable
fun PageColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp), content = content)
}

@Composable
fun Header(eyebrow: String, title: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(eyebrow.uppercase(), color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun Section(title: String) = Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

@Composable
fun Hint(text: String) = Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant,
    style = MaterialTheme.typography.bodyMedium)

@Composable
fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
fun Metric(name: String, value: String) {
    Row(Modifier.fillMaxWidth().semantics(mergeDescendants=true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(name, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
    }
}

@Composable
fun SaveDialog(model: LabModel, heading: String, initialTitle: String, close: () -> Unit,
               saved: () -> Unit = close,
               create: (String, String) -> Record) {
    var title by rememberSaveable { mutableStateOf(initialTitle) }
    var notes by rememberSaveable { mutableStateOf("") }
    val saving by model.saving.collectAsStateWithLifecycle()
    AlertDialog(
        onDismissRequest = { if (!saving) close() },
        title = { Text(heading) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(title, { title = it.take(100) }, label = { Text("Experiment title") },
                    singleLine = true)
                OutlinedTextField(notes, { notes = it.take(4000) }, label = { Text("Hypothesis or notes") },
                    minLines = 3, maxLines = 6)
                Hint("Stored on this device. You can export or delete it in Journal.")
            }
        },
        confirmButton = {
            TextButton({ model.save(create(title.trim(), notes.trim()), saved) },
                enabled = title.isNotBlank() && !saving) { Text("Save") }
        },
        dismissButton = { TextButton(close, enabled = !saving) { Text("Cancel") } }
    )
}
