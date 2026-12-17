package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.round

private val configSaver = Saver<Arena, String>({ it.snapshot() }, { Arena.restore(it) })

@Composable
private fun PreparedTrial(config: Arena, content: @Composable (Trial, Boolean) -> Unit) {
    var trial by remember { mutableStateOf<Trial?>(null) }
    var error by remember(config) { mutableStateOf(false) }
    LaunchedEffect(config) {
        try {
            trial = withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                DiskLab.simulate(config) { context.ensureActive() }
            }
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: IllegalStateException) {
            error = true
        }
    }
    val ready = trial
    when {
        error -> Hint("The solver could not resolve this configuration. Try smaller speeds or a finer time step.")
        ready == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        else -> content(ready, ready.config == config)
    }
}

@Composable
fun CollisionLab(model: LabModel) {
    var config by rememberSaveable(stateSaver = configSaver) { mutableStateOf(Arena()) }
    var save by rememberSaveable { mutableStateOf(false) }
    var editingA by rememberSaveable { mutableStateOf(true) }
    var seed by rememberSaveable { mutableStateOf("42") }
    var reference by remember { mutableStateOf<Trial?>(null) }
    PageColumn {
        Header("Rigid bodies · 2D", "Collision lab")
        PreparedTrial(config) { trial, current ->
            DiskPlayer(trial, reference, current)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({ save = true }, Modifier.weight(1f), enabled = current) { Text("Save trial") }
                OutlinedButton({ reference = if (reference == null) trial else null },
                    Modifier.weight(1f), enabled = current) {
                    Text(if (reference == null) "Pin reference" else "Unpin")
                }
            }
            if (save && current) SaveDialog(model, "Save trial", "Collision trial", { save = false }) { title, notes ->
                Record(title, notes, System.currentTimeMillis(), collision = SavedTrial(trial))
            }
        }
        Panel {
            Section("Starting conditions")
            Hint("Choose a preset, or generate a repeatable trial from an integer seed.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ config = Arena() }) { Text("Head-on") }
                OutlinedButton({ config = Arena.bounce() }) { Text("Drop") }
            }
            OutlinedTextField(seed, { seed = it.filter(Char::isDigit).take(9) },
                label = { Text("Trial seed") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button({ seed.toIntOrNull()?.let { config = Arena.seeded(it) } }, enabled = seed.toIntOrNull() != null) {
                Text("Generate from seed")
            }
            config.seed?.let { Hint("Active seed $it. Changing a parameter makes a custom trial.") }
        }
        Panel {
            Section("Contact and gravity")
            Hint("Restitution sets the fraction of approach speed recovered along the impact normal. Friction can transfer motion into spin.")
            Parameter("Restitution", "", config.restitution, 0f..1f) { config = config.copy(restitution = it, seed = null) }
            Parameter("Friction", "", config.friction, 0f..1f) { config = config.copy(friction = it, seed = null) }
            Parameter("Gravity", "m/s²", config.gravity, 0f..20f) { config = config.copy(gravity = it, seed = null) }
            Section("Steps per second")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(60, 120, 240).forEach { hz ->
                    FilterChip(config.hz == hz, { config = config.copy(hz = hz, seed = null) },
                        label = { Text(hz.toString()) })
                }
            }
            SliderField("Duration", "s", config.seconds.toFloat(), 1f..12f, 1) {
                config = config.copy(seconds = it.toInt(), seed = null)
            }
        }
        Panel {
            Section("Edit a disk")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(editingA, { editingA = true }, label = { Text("Disk A") })
                FilterChip(!editingA, { editingA = false }, label = { Text("Disk B") })
            }
            Hint("Initial positions stay on opposite sides to avoid overlap. Right, up and counterclockwise are positive.")
            val disk = if (editingA) config.a else config.b
            fun update(next: Disk) {
                config = if (editingA) config.copy(a = next, seed = null) else config.copy(b = next, seed = null)
            }
            Parameter("Mass", "kg", disk.mass, .25f..5f) { update(disk.copy(mass = it)) }
            Parameter("Radius", "m", disk.radius, .25f.. .75f) { update(disk.copy(radius = it)) }
            Parameter("Start x", "m", disk.x, if (editingA) .75f..4.2f else 5.8f..9.25f) { update(disk.copy(x = it)) }
            Parameter("Start y", "m", disk.y, .75f..5.25f) { update(disk.copy(y = it)) }
            Parameter("Velocity x", "m/s", disk.vx, -8f..8f) { update(disk.copy(vx = it)) }
            Parameter("Velocity y", "m/s", disk.vy, -8f..8f) { update(disk.copy(vy = it)) }
            Parameter("Spin", "rad/s", disk.spin, -16f..16f) { update(disk.copy(spin = it)) }
        }
        Hint("Ideal solid disks in a closed 10 × 6 m box. No drag or rolling resistance. Short substeps approximate contact times. Under gravity, approaches below 0.20 m/s settle without bouncing. The impact list omits those soft contacts.")
    }
}

@Composable
private fun Parameter(name: String, unit: String, value: Double, range: ClosedFloatingPointRange<Float>, change: (Double) -> Unit) {
    SliderField(name, unit, value.toFloat(), range, 100) { change(round(it.toDouble() * 100) / 100) }
}

@Composable
fun CollisionReview(saved: SavedTrial) {
    val config = saved.config
    Panel {
        Section("Saved collision trial")
        Metric("Impacts", saved.impacts.toString())
        Metric("First disk contact", saved.firstDiskContactSec?.let { "${it.f(4)} s" } ?: "None recorded")
        Metric("Initial energy", "${saved.initialEnergyJ.f(3)} J")
        Metric("Final energy", "${saved.endEnergyJ.f(3)} J")
        Hint(config.model)
    }
    if (config.model == Arena.MODEL) {
        Section("Collision replay")
        PreparedTrial(config) { trial, current ->
            if (current && SavedTrial(trial) != saved) Hint("This replay differs from the stored summary. Original values are shown above.")
            DiskPlayer(trial, null, current)
        }
    } else Hint("This model version cannot be replayed by this build.")
    Panel {
        Section("Original settings")
        Metric("Restitution", config.restitution.f())
        Metric("Friction", config.friction.f())
        Metric("Gravity", "${config.gravity.f()} m/s²")
        Metric("Time step", "1/${config.hz} s")
        Metric("Duration", "${config.seconds} s")
        config.seed?.let { Metric("Seed", it.toString()) }
        listOf("A" to config.a, "B" to config.b).forEach { (name, disk) ->
            Section("Disk $name")
            Metric("Mass / radius", "${disk.mass.f()} kg / ${disk.radius.f()} m")
            Metric("Start x, y", "${disk.x.f()}, ${disk.y.f()} m")
            Metric("vx, vy", "${disk.vx.f()}, ${disk.vy.f()} m/s")
            Metric("Spin", "${disk.spin.f()} rad/s")
        }
    }
}
