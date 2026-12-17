package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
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
    var selected by rememberSaveable { mutableIntStateOf(0) }
    var rejected by remember(config) { mutableStateOf(false) }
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
                OutlinedButton({ config = Arena(); selected = 0 }) { Text("Head-on") }
                OutlinedButton({ config = Arena.bounce(); selected = 0 }) { Text("Drop") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ config = Arena.relay(); selected = 0 }) { Text("Relay") }
                OutlinedButton({ config = Arena.stack(); selected = 0 }) { Text("Stack") }
            }
            Hint("Relay passes motion through five disks. Stack strikes a column under gravity.")
            OutlinedTextField(seed, { seed = it.filter(Char::isDigit).take(9) },
                label = { Text("Trial seed") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number))
            Button({ seed.toIntOrNull()?.let { config = Arena.seeded(it); selected = 0 } }, enabled = seed.toIntOrNull() != null) {
                Text("Generate from seed")
            }
            config.seed?.let { Hint("Active seed $it. Changing a parameter makes a custom trial.") }
        }
        Panel {
            Section("Contact and gravity")
            Hint("Restitution sets the fraction of approach speed recovered along the impact normal. Friction can transfer motion into spin.")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ config = config.copy(restitution = 1.0, friction = 0.0, seed = null) }) { Text("Elastic") }
                OutlinedButton({ config = config.copy(restitution = .1, friction = .7, seed = null) }) { Text("Grippy") }
            }
            Hint("These are idealized contact presets for every surface.")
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
            Section("Contact resolution")
            Hint("More substeps refine impact timing. More passes help resolve stacked contacts and cost extra computation.")
            Choice("Minimum substeps", listOf(4, 8, 16), config.minSteps) { config = config.copy(minSteps = it, seed = null) }
            Choice("Maximum passes", listOf(8, 16, 32), config.passes) { config = config.copy(passes = it, seed = null) }
        }
        Panel {
            Section("Edit a disk")
            val disks = config.disks
            val index = selected.coerceIn(disks.indices)
            val disk = disks[index]
            val letter = 'A' + index
            fun edit(change: (Disk) -> Disk) {
                val next = config.edit(index, change)
                rejected = next == null
                if (next != null) config = next
            }
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                disks.indices.forEach { i ->
                    FilterChip(index == i, { selected = i; rejected = false }, label = { Text("Disk ${'A' + i}") })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({
                    config.addDisk()?.let { config = it; selected = it.disks.lastIndex }
                }, enabled = disks.size < Arena.MAX_DISKS) { Text("Add disk") }
                OutlinedButton({
                    config = config.copy(extra = config.extra.dropLast(1), seed = null)
                    selected = index.coerceAtMost(config.disks.lastIndex)
                }, enabled = disks.size > 2) { Text("Remove last") }
            }
            Section("Place disk $letter")
            Hint("Tap the starting area or use the position sliders. Right, up and counterclockwise are positive.")
            Canvas(Modifier.fillMaxWidth().aspectRatio(10f / 6).background(Ink)
                .pointerInput(config, index) {
                    detectTapGestures { p ->
                        edit { it.copy(x = round(p.x * 1000.0 / size.width) / 100,
                            y = round((1.0 - p.y / size.height) * 600) / 100) }
                    }
                }) {
                disks.forEachIndexed { i, d ->
                    val point = androidx.compose.ui.geometry.Offset((d.x * size.width / 10).toFloat(),
                        ((6 - d.y) * size.height / 6).toFloat())
                    val r = (d.radius * size.width / 10).toFloat()
                    drawCircle(diskColor(i), r, point)
                    if (i == index) drawCircle(androidx.compose.ui.graphics.Color.White, r + 3.dp.toPx(), point,
                        style = androidx.compose.ui.graphics.drawscope.Stroke(2.dp.toPx()))
                }
            }
            if (rejected) Text("Move the disk clear of walls and other disks first.", color = MaterialTheme.colorScheme.error)
            Parameter("Start x", "m", disk.x, .25f..9.75f) { edit { d -> d.copy(x = it) } }
            Parameter("Start y", "m", disk.y, .25f..5.75f) { edit { d -> d.copy(y = it) } }
            Parameter("Mass", "kg", disk.mass, .25f..5f) { edit { d -> d.copy(mass = it) } }
            Parameter("Radius", "m", disk.radius, .25f.. .75f) { edit { d -> d.copy(radius = it) } }
            Parameter("Velocity x", "m/s", disk.vx, -8f..8f) { edit { d -> d.copy(vx = it) } }
            Parameter("Velocity y", "m/s", disk.vy, -8f..8f) { edit { d -> d.copy(vy = it) } }
            Parameter("Spin", "rad/s", disk.spin, -16f..16f) { edit { d -> d.copy(spin = it) } }
            Section("Push and twist · disk $letter")
            Hint("Constant force through the center and independent torque for the first 0.50 s. These can add or remove energy.")
            Parameter("Force x", "N", disk.forceX, -4f..4f) { edit { d -> d.copy(forceX = it) } }
            Parameter("Force y", "N", disk.forceY, -4f..4f) { edit { d -> d.copy(forceY = it) } }
            Parameter("Torque", "N·m", disk.torque, -.15f.. .15f) { edit { d -> d.copy(torque = it) } }
            TextButton({ edit { it.copy(forceX = 0.0, forceY = 0.0, torque = 0.0) } }) { Text("Clear push and twist") }
        }
        Hint("Ideal solid disks in a closed 10 × 6 m box. No drag or rolling resistance. Short substeps approximate contact times. Under gravity, approaches below 0.20 m/s settle without bouncing. The impact list omits those soft contacts.")
    }
}

@Composable
private fun Choice(label: String, choices: List<Int>, current: Int, select: (Int) -> Unit) {
    Text(label)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        choices.forEach { n -> FilterChip(n == current, { select(n) }, label = { Text("$n") }) }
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
    if (config.supported) {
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
        Metric("Substeps / passes", "${config.minSteps} min / ${config.passes} max")
        config.disks.forEachIndexed { i, disk ->
            Section("Disk ${'A' + i}")
            Metric("Mass / radius", "${disk.mass.f()} kg / ${disk.radius.f()} m")
            Metric("Start x, y", "${disk.x.f()}, ${disk.y.f()} m")
            Metric("vx, vy", "${disk.vx.f()}, ${disk.vy.f()} m/s")
            Metric("Spin", "${disk.spin.f()} rad/s")
            Metric("Force x, y · 0.50 s", "${disk.forceX.f()}, ${disk.forceY.f()} N")
            Metric("Torque · 0.50 s", "${disk.torque.f()} N·m")
        }
    }
}
