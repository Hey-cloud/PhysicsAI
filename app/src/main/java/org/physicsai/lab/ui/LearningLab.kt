package org.physicsai.lab.ui

import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import org.physicsai.lab.LearningSession

@Composable
fun LearningLab(model: LabModel,total: Int,close: () -> Unit,review: (Long) -> Unit) {
    val session = viewModel<LearningSession>()
    val state by session.state.collectAsStateWithLifecycle()
    val activity = LocalActivity.current
    val history by model.history.collectAsStateWithLifecycle()
    val resolver = LocalContext.current.contentResolver
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) {
        if (it != null) session.openFile(resolver,it)
    }
    val previous = remember(history) { history.filter { it.category in setOf("Learning study","Example study","Imported study","Imported example") } }
    DisposableEffect(session) {
        onDispose { if (activity?.isChangingConfigurations != true) session.clear() }
    }
    val pool = state.pool
    val study = state.study
    var save by rememberSaveable { mutableStateOf(false) }
    key(pool?.synthetic,study?.versionId,state.pending != null,state.error) {
        PageColumn {
            TextButton(close) { Text("Back to journal") }
            Header("Offline experiments","Learning lab")
            if (state.working != null) {
                Section(requireNotNull(state.working))
                LinearProgressIndicator(Modifier.fillMaxWidth())
                OutlinedButton(session::clear) { Text("Cancel") }
            } else if (state.pending != null) {
                val incoming = requireNotNull(state.pending)
                Panel {
                    Section("Check imported study")
                    Metric("File claims",if (incoming.synthetic) "Synthetic example" else "Recorded trials")
                    Metric("Rows",incoming.rows.size.toString())
                    Hint("Refit the three candidates locally from this file. This checks the saved weights and validation scores. It cannot verify the labels or who made the file.")
                    Button(session::verify,Modifier.fillMaxWidth()) { Text("Refit and verify") }
                    TextButton(session::clear) { Text("Discard import") }
                }
            } else if (study != null) {
                if (state.imported) ImportNotice()
                StudyReport(study)
                Hint("Saving keeps a separate copy of the selected numeric features, face labels, split and fitted weights. Deleting a source entry later will not erase this copy.")
                Button({ save = true },Modifier.fillMaxWidth()) { Text("Save study") }
                if (!state.imported) OutlinedButton({ session.select(state.cohort) },Modifier.fillMaxWidth()) { Text("Review dataset") }
                TextButton(session::clear) { Text("Clear workspace") }
            } else if (pool != null) {
                SourcePanel(pool.synthetic)
                DatasetPanel(pool,state.cohort,session)
                TextButton(session::clear) { Text("Choose another dataset") }
            } else {
                state.error?.let { Text(it,color = MaterialTheme.colorScheme.error) }
                Surface(color = Ink,contentColor = Color.White,shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.padding(18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Does a correction help?",color = Mint,style = MaterialTheme.typography.titleLarge)
                        Text("Fit a model to earlier dice outcomes. Compare it with the original probabilities on later trials the model has never seen.")
                        Text("Local only  ·  No change to live forecasts",color = Apricot)
                    }
                }
                Panel {
                    Section("Choose a dataset")
                    Metric("Journal entries",total.toString())
                    Metric("Dice locks",history.count { it.category == "Dice" }.toString())
                    Hint("Load up to 500 recent locks for review. Practice is excluded. Nothing trains until you choose Train and evaluate. No images or phone readings are used.")
                    Button({ session.load(model,false) },Modifier.fillMaxWidth()) { Text("Load recorded trials") }
                    OutlinedButton({ session.load(model,true) },Modifier.fillMaxWidth()) { Text("Try synthetic example") }
                    Hint("The example generates artificial scores and outcomes so you can explore the workflow without a recording.")
                    OutlinedButton({ file.launch(arrayOf("application/json","text/plain")) },Modifier.fillMaxWidth()) {
                        Text("Import study JSON")
                    }
                    Hint("Select a trusted study export up to 512 KiB. Only the derived study is read. You choose whether to refit and save a new copy.")
                }
                if (previous.isNotEmpty()) Panel {
                    Section("Saved versions")
                    for (entry in previous.take(6)) {
                        TextButton({ review(entry.id) }) { Text("${entry.category} · ${entry.title}") }
                    }
                    Hint("Find older versions by searching Journal for study.")
                }
            }
            if (pool != null) state.error?.let { Text(it,color = MaterialTheme.colorScheme.error) }
        }
    }
    if (save && study != null) SaveDialog(model,"Save study",
        (if (study.synthetic) "Example study" else "Learning study")+" · "+study.versionId.take(8),
        { save = false },saved = { save = false; session.clear(); close() }) { title,notes ->
        Record(title,notes,System.currentTimeMillis(),study = study,importedStudy=state.imported)
    }
}

@Composable
internal fun ImportNotice() {
    Section("Imported study · fit reproduced")
    Hint("The supplied data reproduced these weights locally. The source and outcomes remain unverified. This copy stays separate from local training trials.")
}

@Composable
internal fun SourcePanel(example: Boolean) {
    if (example) {
        Section("Synthetic example")
        Hint("Generated scores and simulated labels only. These results say nothing about real dice or camera accuracy.")
    } else {
        Section("Recorded cup trials")
        Hint("Includes user-reported outcomes. The app cannot verify when the die was uncovered.")
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DatasetPanel(pool: TrainingPool,cohort: Cohort,session: LearningSession) {
    val rows = remember(pool,cohort) { pool.rows.filter { cohort.accepts(it.inputs) } }
    val size = rows.size
    if (!pool.synthetic) Panel {
        Section("Eligibility check")
        val audit = pool.audit
        Metric("Locks examined",(pool.rows.size+audit.excluded).toString())
        Metric("Eligible",pool.rows.size.toString())
        Metric("Practice",audit.practice.toString())
        Metric("Missing outcome",audit.pending.toString())
        Metric("Forecast withheld",audit.withheld.toString())
        Metric("Overlapping or invalid times",audit.chronology.toString())
        Metric("Duplicate",audit.duplicate.toString())
        Metric("Unreadable",audit.unreadable.toString())
        Hint("Finish each outcome before starting the next recording. Lock before revealing. A recording can appear only once.")
    }
    Panel {
        Section("Select trials")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (choice in Cohort.entries) FilterChip(cohort == choice,{ session.select(choice) },
                label = { Text(choice.title) })
        }
        Metric("Selected trials",size.toString())
        if (size >= LearningStudy.MIN) {
            val training = rows.take(size*3/5)
            Section("Training outcome counts")
            FaceCounts((1..6).map { f -> training.count { it.actual == f } })
            val unique = training.map { it.actual }.distinct().size
            if (unique < 6) Hint("Some faces are absent. This sample cannot represent all outcomes.")
        }
    }
    Panel {
        Section("Oldest to newest")
        if (size >= LearningStudy.MIN) {
            Metric("Training",((3*size)/5).toString())
            Metric("Validation",(size*4/5-size*3/5).toString())
            Metric("Held-out test",(size-size*4/5).toString())
            Hint("Earlier trials fit the correction. Validation selects its strength. Only the final group is scored in the report. Reusing these scores to choose settings can bias future comparisons.")
            Hint("The model uses original probabilities, starting face, vessel, peak speed and duration. Training runs only on this device.")
            Button(session::train,Modifier.fillMaxWidth()) { Text("Train and evaluate") }
        } else {
            Hint("Need ${LearningStudy.MIN-size} more eligible trials to reach 30. This minimum allows a split. It does not guarantee enough evidence.")
            if (!pool.synthetic) Hint("Use Lab → Dice → Cup track. Record an outcome for each lock before the next trial.")
        }
    }
}
