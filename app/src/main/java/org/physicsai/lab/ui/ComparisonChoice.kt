package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.physicsai.core.*
import org.physicsai.lab.LabModel

@Composable
internal fun ComparisonChoice(model: LabModel,selected: Long?,option: Pair<TrialComparison?,String?>?,
                              busy: Boolean, choose: (Long?) -> Unit) {
    val history by model.history.collectAsStateWithLifecycle()
    val versions = remember(history) { history.filter { it.category == "Learning study" || it.category == "Imported study" } }
    if (versions.isEmpty() && selected == null) return
    var open by rememberSaveable { mutableStateOf(false) }
    Panel {
        Section("Optional second forecast")
        Hint("Choose a recorded study saved before this cup recording. Both forecasts will be locked together. The original always remains the primary result.")
        TextButton({ open = true },enabled = !busy) { Text("Choose model version") }
        if (open) AlertDialog(
            onDismissRequest = { open = false },
            title = { Text("Recorded studies") },
            text = {
                LazyColumn(Modifier.heightIn(max = 350.dp)) {
                    items(versions,key = { it.id }) { entry ->
                        TextButton({ choose(entry.id); open = false },Modifier.fillMaxWidth(),enabled = !busy) {
                            Text("${entry.category} · ${entry.title} · ${stamp(entry.createdMs)}")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton({ open = false }) { Text("Cancel") }
            }
        )
        if (selected != null) {
            TextButton({ choose(null); open = false },enabled = !busy) { Text("Use original only") }
            if (option == null) LinearProgressIndicator()
            option?.second?.let { Text(it,color = MaterialTheme.colorScheme.error) }
        }
    }
    option?.first?.let { ComparisonShares(it,null) }
}

@Composable
internal fun ComparisonShares(alternative: TrialComparison,actual: Int?) {
    Panel {
        Section("Experimental correction")
        if (alternative.imported) Hint("Imported model. The source and outcomes are unverified.")
        Hint("${alternative.modelId} · ${alternative.fit.version}")
        for ((i,p) in alternative.p.withIndex()) Metric("Face ${i+1}","${(100*p).f(2)}%")
        if (actual == null) Hint("Experimental only. This comparison is unvalidated on new rolls.")
        else {
            val score = DiceTrial.score(alternative.p,actual)
            Metric("Second Brier",score.brier.f(4))
            Metric("Second log loss",score.logLoss.f(4))
        }
    }
}
