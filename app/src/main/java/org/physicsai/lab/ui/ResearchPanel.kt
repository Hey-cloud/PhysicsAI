package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlinx.coroutines.*
import org.physicsai.core.*

@Composable
internal fun ResearchButton(entry: Record) {
    // Keep the question history local to this open experiment, outside saved activity state.
    var open by remember(entry) { mutableStateOf(false) }
    OutlinedButton({ open=true },Modifier.fillMaxWidth()) { Text("Research assistant") }
    if (open) Dialog(onDismissRequest={open=false},properties=DialogProperties(usePlatformDefaultWidth=false)) {
        Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.background) {
            val brief by produceState<ResearchBrief?>(null,entry) {
                value = withContext(Dispatchers.Default) { entry.researchBrief() }
            }
            Column(Modifier.fillMaxSize().safeDrawingPadding().imePadding()) {
                Row(Modifier.fillMaxWidth().padding(horizontal=18.dp),verticalAlignment=Alignment.CenterVertically) {
                    Text("Research assistant",Modifier.weight(1f),style=MaterialTheme.typography.titleMedium)
                    TextButton({open=false}) { Text("Close assistant") }
                }
                val ready=brief
                if (ready==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else Conversation(ready,OfflineResearch)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Conversation(brief: ResearchBrief,provider: ResearchProvider) {
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var draft by remember { mutableStateOf("") }
    var working by remember { mutableStateOf(false) }
    var scenario by remember { mutableStateOf<Launch?>(null) }
    var mechanics by remember { mutableStateOf<MechanicsSetup?>(null) }
    val turns = remember { mutableStateListOf<Pair<String,Reply>>() }
    val scroll = rememberScrollState()
    fun ask(question: String) {
        val input = question.trim()
        if (working || input.isBlank()) return
        focus.clearFocus()
        draft=""
        working=true
        val active = scenario
        val experiment = mechanics
        scope.launch {
            try {
                val reply = withContext(Dispatchers.Default) { provider.answer(brief,input,active,experiment) }
                reply.scenario?.let { scenario=it }
                reply.mechanics?.let { mechanics=it }
                turns.add(0,input to reply)
                if (turns.size>10) turns.removeAt(turns.lastIndex)
                scroll.scrollTo(0)
            } finally { working=false }
        }
    }
    Column(Modifier.fillMaxWidth().verticalScroll(scroll).padding(horizontal=20.dp,vertical=8.dp),
        verticalArrangement=Arrangement.spacedBy(14.dp)) {
        Surface(color=Ink,contentColor=Color.White,shape=RoundedCornerShape(20.dp)) {
            Column(Modifier.padding(16.dp).semantics { liveRegion=LiveRegionMode.Polite },
                verticalArrangement=Arrangement.spacedBy(8.dp)) {
                Text("ON DEVICE   /   ${brief.source}",color=Mint,style=MaterialTheme.typography.labelMedium)
                val turn = turns.firstOrNull()
                if (turn!=null) Text(turn.first,color=Apricot)
                Text(turn?.second?.heading ?: "Experiment summary",style=MaterialTheme.typography.titleLarge)
                Text(turn?.second?.text ?: brief.result)
                (scenario ?: brief.launch)?.let { Trajectory(it,.62f,Modifier.height(100.dp)) }
            }
        }
        if (working) LinearProgressIndicator(Modifier.fillMaxWidth())
        turns.firstOrNull()?.second?.sweep?.let { key(it) { SweepPlot(it) } }
        OutlinedTextField(draft,{draft=it.take(240)},Modifier.fillMaxWidth(),label={ Text("Ask a short question") },
            maxLines=3,enabled=!working)
        Button({ask(draft)},Modifier.fillMaxWidth(),enabled=draft.isNotBlank() && !working) { Text("Ask") }
        (mechanics ?: brief.mechanics)?.let { setup ->
            Hint("Try a different value below or sweep one input across its range. Changes stay in this conversation.")
            if (turns.isNotEmpty()) TextButton({ mechanics=null; turns.clear(); draft="" },enabled=!working) { Text("Reset scenario") }
            var chosen by remember { mutableStateOf(setup.kind.dials.first()) }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                setup.kind.dials.forEach { dial ->
                    FilterChip(chosen==dial,{ chosen=dial },label={ Text(dial.id) })
                }
            }
            Metric(chosen.label,chosen.display(setup[chosen.id]))
            Hint(chosen.instruction())
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                OutlinedButton({
                    draft="${chosen.id} ${setup[chosen.id]} ${chosen.unit}".trim()
                },enabled=!working) { Text("Fill in question") }
                OutlinedButton({ ask("sweep ${chosen.id}") },enabled=!working) { Text("Sweep ${chosen.id}") }
            }
        }
        if (brief.launch!=null) {
            Hint("Change one input at a time. Try speed 15 m/s, angle 30 degrees, height 2 m or gravity 1.62 m/s². Changes carry into your next question.")
            if (scenario!=null) TextButton({ scenario=null; turns.clear(); draft="" },enabled=!working) { Text("Reset scenario") }
        }
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Question.entries.forEach { topic ->
                OutlinedButton({ask(topic.prompt)},enabled=!working) { Text(topic.prompt) }
            }
        }
        Hint("${provider.model} · A local text classifier matches questions to experiment tools. It handles the topics above and uses the app’s calculations. It cannot browse or answer general questions.")
        Hint("The latest ten questions stay in memory while this panel is open. Closing or rotating clears this conversation. Titles, notes and camera images are excluded.")
        if (turns.size>1) {
            Section("Earlier questions")
            for ((question,response) in turns.drop(1)) Panel {
                Section(question)
                Text(response.text)
            }
        }
    }
}
