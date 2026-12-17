package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MechanicsLab(model: LabModel) {
    var type by rememberSaveable { mutableStateOf(Mechanism.PENDULUM) }
    val states = rememberSaveableStateHolder()
    PageColumn {
        Header("Interactive models", "Mechanics lab")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (choice in Mechanism.entries) {
                FilterChip(type == choice,{ type = choice },label = { Text(choice.label) })
            }
        }
        states.SaveableStateProvider(type.name) { MechanicsEditor(model,type) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MechanicsEditor(model: LabModel, type: Mechanism) {
    var values by rememberSaveable { mutableStateOf(type.dials.map { it.initial }.toDoubleArray()) }
    var save by rememberSaveable { mutableStateOf(false) }
    val params = remember(type,values) { type.dials.mapIndexed { i,d -> d.id to values[i] }.toMap() }
    val valid = type != Mechanism.BOUNCE || params.getValue("rebound") <= params.getValue("drop")
    val setup = if (valid) MechanicsSetup(type,params) else null
    if (setup != null) MechanicsOutput(setup)
    else Text("First rebound exceeds drop height. Check both heights before running this passive model.",
        color = MaterialTheme.colorScheme.error)
    Panel {
        Section("Experiment settings")
        Hint(type.scope)
        type.dials.forEachIndexed { i, dial ->
            fun adjust(v: Double) {
                values = values.copyOf().also { it[i] = v.coerceIn(dial.min,dial.max) }
            }
            if (dial.id == "shape") {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    rollingBodies.forEachIndexed { index,name ->
                        FilterChip(values[i] == index.toDouble(), { adjust(index.toDouble()) },label = { Text(name) })
                    }
                }
            } else {
                SliderField(dial.label,dial.unit,values[i].toFloat(),dial.min.toFloat()..dial.max.toFloat(),
                    dial.precision) { adjust(round(it.toDouble()*dial.precision)/dial.precision) }
            }
        }
        OutlinedButton({ values = type.dials.map { it.initial }.toDoubleArray() },Modifier.fillMaxWidth()) {
            Text("Reset ${type.label.lowercase()}")
        }
    }
    Button({ save = true },Modifier.fillMaxWidth(),enabled = valid) { Text("Save mechanics trial") }
    if (save && setup != null) SaveDialog(model,"Save mechanics trial","${type.label} trial",
        { save = false }) { title,notes -> Record(title,notes,System.currentTimeMillis(),mechanics = setup) }
}

@Composable
fun MechanicsReplay(setup: MechanicsSetup) {
    Section("${setup.kind.label} replay")
    MechanicsOutput(setup)
    Panel {
        Section("Recorded inputs")
        for (dial in setup.kind.dials) {
            val v = setup[dial.id]
            Metric(dial.label, if (dial.id == "shape") rollingBodies[v.toInt()] else "${v.f()} ${dial.unit}")
        }
        Hint(setup.kind.scope)
        Hint(setup.model)
    }
}

@Composable
private fun MechanicsOutput(setup: MechanicsSetup) {
    val run by produceState<MechanicsResult?>(null,setup) {
        value = withContext(Dispatchers.Default) { setup.simulate() }
    }
    val ready = run?.takeIf { it.setup == setup }
    // Keep slider positions stable while the background recalculation is running.
    val display = run
    if (display == null) LinearProgressIndicator(Modifier.fillMaxWidth())
    else {
        if (ready == null) LinearProgressIndicator(Modifier.fillMaxWidth())
        key(display.setup) { MechanicsPlayer(display) }
        Panel {
            Section(display.finding)
            for (r in display.readings) Metric(r.name,"${r.value.readable()} ${r.unit}")
            when (display.setup.kind) {
                Mechanism.STACK -> Hint("The dot marks the combined center of mass. The line shows gravity. The margin is the distance to the downhill edge along the base. This idealization cannot certify a real structure.")
                Mechanism.BOUNCE -> Hint("The trace shows up to 15 s. Rebounds below 0.1 mm are treated as rest.")
                Mechanism.SLIDE -> Hint("These estimates depend on your test values. Surface changes can alter the result.")
                else -> Unit
            }
        }
    }
}

private fun Double.readable() = if (abs(this) in 1e-10..0.0005) f(6) else f(3)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MechanicsPlayer(run: MechanicsResult) {
    val kind = run.setup.kind
    val isTilt = kind == Mechanism.STACK
    var index by rememberSaveable { mutableIntStateOf(0) }
    var playing by remember { mutableStateOf(false) }
    val last = run.frames.lastIndex
    val frame = run.frames[index.coerceIn(0,last)]
    val duration = run.frames.last().at
    val playSeconds = if (isTilt) 5.0 else duration.coerceIn(2.0,16.0)
    LaunchedEffect(playing) {
        if (playing && last > 0) {
            val begin = withFrameNanos { it }
            val from = index
            while (index < last) {
                val elapsed = (withFrameNanos { it } - begin) * 1e-9
                index = min(last,from+(elapsed/playSeconds*last).roundToInt())
            }
            playing = false
        }
    }
    Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("${kind.label}  /  ${if (isTilt) "Static sweep" else "Simulation"}",color = Mint,
                style = MaterialTheme.typography.labelLarge)
            Text(if (isTilt) "Tilt  ${Math.toDegrees(frame.at).f(1)}°"
                else "${frame.at.readable()} s  /  ${duration.readable()} s", style = MaterialTheme.typography.titleLarge)
            MechanicsDiagram(run,frame)
            Text("${kind.trace}  ${frame.position.readable()} ${kind.unit}",color = Apricot)
            MechanicsPlot(run,index.coerceIn(0,last))
            if (last == 0) Text("No tilt interval to play.",color = Mint)
            else Slider(index.toFloat(), { playing = false; index = it.roundToInt() },
                valueRange = 0f..last.toFloat(),
                modifier = Modifier.semantics { contentDescription = "Mechanics timeline" },
                colors = SliderDefaults.colors(thumbColor = Apricot,activeTrackColor = Mint))
            if (last > 0) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ if (index >= last) index = 0; playing = !playing },
                    colors = ButtonDefaults.buttonColors(containerColor = Mint,contentColor = Ink)) {
                    Text(if (playing) "Pause" else if (index == last) "Replay" else "Play")
                }
                TextButton({ playing = false; index = 0 }) { Text("Start",color = Color.White) }
                TextButton({ playing = false; index = last }) { Text("End",color = Color.White) }
            }
            if (!isTilt && playSeconds != duration) Text("Playback · ${(duration/playSeconds).readable()}×",color = Mint)
            if (kind == Mechanism.TANK) {
                val water = run.setup.flow(frame.position)
                Text("Volume above outlet  ${water.litres.readable()} L")
                Text("Outflow  ${water.outflow.readable()} L/s")
                Text("Jet speed  ${water.jet.readable()} m/s")
                Text("Jet range  ${water.range.readable()} m")
            } else frame.speed?.let { Text("Velocity  ${it.readable()} ${kind.speedUnit}") }
            frame.spin?.let { Text("Spin  ${it.readable()} rad/s") }
            frame.energy?.let { Text("Mechanical energy  ${it.readable()} J") }
        }
    }
}
