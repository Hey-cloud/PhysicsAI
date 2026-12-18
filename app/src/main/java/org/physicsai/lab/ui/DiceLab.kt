package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DiceLab(model: LabModel, openLive: () -> Unit) {
    val history by model.history.collectAsStateWithLifecycle()
    val trials by model.dice.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var preview by rememberSaveable { mutableStateOf(false) }
    var measured by rememberSaveable { mutableStateOf(false) }
    var trackId by rememberSaveable { mutableStateOf<Long?>(null) }
    var top by rememberSaveable { mutableIntStateOf(1) }
    var front by rememberSaveable { mutableIntStateOf(2) }
    var right by rememberSaveable { mutableIntStateOf(3) }
    var edge by rememberSaveable { mutableIntStateOf(16) }
    var mass by rememberSaveable { mutableIntStateOf(5) }
    var width by rememberSaveable { mutableIntStateOf(80) }
    var height by rememberSaveable { mutableIntStateOf(60) }
    var round by rememberSaveable { mutableStateOf(false) }
    var friction by rememberSaveable { mutableFloatStateOf(.15f) }
    var restitution by rememberSaveable { mutableFloatStateOf(.35f) }
    var offset by rememberSaveable { mutableIntStateOf(3) }
    var yaw by rememberSaveable { mutableIntStateOf(30) }
    var varyFriction by rememberSaveable { mutableStateOf(false) }
    var spread by rememberSaveable { mutableIntStateOf(5) }
    val mu = (friction*100).roundToInt()
    val maxSpread = minOf(mu,100-mu)
    val range = if (varyFriction) minOf(spread,maxSpread)/100.0 else .0
    var count by rememberSaveable { mutableIntStateOf(64) }
    var rate by rememberSaveable { mutableIntStateOf(720) }
    var seed by rememberSaveable { mutableIntStateOf(42) }
    var amplitude by rememberSaveable { mutableIntStateOf(80) }
    var seconds by rememberSaveable { mutableIntStateOf(2) }
    var cycles by rememberSaveable { mutableIntStateOf(4) }
    var turn by rememberSaveable { mutableIntStateOf(0) }
    var lift by rememberSaveable { mutableIntStateOf(0) }
    var closed by rememberSaveable { mutableStateOf(false) }
    var separate by rememberSaveable { mutableStateOf(false) }
    var bottomFriction by rememberSaveable { mutableIntStateOf(35) }
    var bottomRebound by rememberSaveable { mutableIntStateOf(35) }
    val active = selected
    val tracks = history.filter { it.category == "Observation" }
    val id = if (measured) trackId else null
    val source = key(id, tracks.firstOrNull { it.id == id }) {
        val state by produceState<Pair<CupPath?,String?>?>(null, id) {
            if (id != null) {
                value = try {
                    val track = requireNotNull(model.read(id)?.track)
                    withContext(Dispatchers.Default) { CupPath.measured(track) to null }
                } catch (e: CancellationException) { throw e }
                catch (e: IllegalArgumentException) { null to (e.message ?: "Incompatible track.") }
                catch (_: Exception) { null to "This track is unavailable." }
            }
        }
        state
    }
    val path = if (measured) source?.first else remember(amplitude, cycles, seconds, turn, lift, closed) {
        CupPath.practice(amplitude, cycles, seconds, turn, if (closed) lift else 0)
    }
    val config = path?.let {
        DiceConfig(it, DiePose(top, front, right), edge, mass, width, height,
            (friction*100).roundToInt()/100.0, (restitution*100).roundToInt()/100.0, offset, yaw, count, seed,
            model = if (range>0 || count>128 || it.duration>6.01) DiceSimulation.EXTENDED else DiceSimulation.MODEL,
            frictionSpread = range, hz = rate, round = round, closed = closed,
            baseFriction = if (separate) bottomFriction/100.0 else null,
            baseRebound = if (separate) bottomRebound/100.0 else null)
    }
    val busy by model.saving.collectAsStateWithLifecycle()
    val priorLock = if (measured && path != null) trials.firstOrNull { it.second.forecast.config.path == path } else null
    key(active, preview) {
        PageColumn {
            Header("One die · Level cup", "Dice lab")
            if (active != null) {
                val trial = trials.firstOrNull { it.first == active }?.second
                if (trial == null) Hint("Open Journal if this trial is no longer in recent history.")
                else DiceReview(model, active, trial) { }
                Button({ selected = null; preview = false }, Modifier.fillMaxWidth()) { Text("Back to dice lab") }
            } else if (preview && config != null) {
                TextButton({ preview = false }, enabled = !busy) { Text("Edit setup") }
                val frozenConfig = config
                key(frozenConfig) {
                    DicePreview(model, frozenConfig, id, { preview = false }) {
                        selected = it
                        preview = false
                    }
                }
            } else {
                Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Before you lift the cup", style = MaterialTheme.typography.titleLarge, color = Mint)
                        Text("Record the starting faces. Move a level, straight-sided cup while the die stays hidden. Lock a simulation before checking the result.")
                        Text("Experimental model · No validated advantage over chance", color = Apricot, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (trials.isNotEmpty()) RecentDice(trials) { selected = it }
                Panel {
                    Section("1  ·  Motion source")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!closed, { closed = false }, label = { Text("On table") })
                        FilterChip(closed, { closed = true }, label = { Text("Closed cup") })
                    }
                    Hint(if (closed) "The die rests on the cup bottom, which moves with the walls."
                        else "An inverted cover slides over a fixed table. The die rests on the table.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!measured, { measured = false }, label = { Text("Practice") })
                        FilterChip(measured, { measured = true }, label = { Text("Cup track") })
                    }
                    if (measured) {
                        Hint("Fix the rear camera overhead. Calibrate at lid height in Live. For rotation, enable Track two marks. Otherwise track only the center without turning. Start and end still, keep the cup level without lifting, then tap Stop tracking and save. Use 0.25–15 seconds. Stop before 600 positions. Fast cameras reach that limit sooner.")
                        Hint("Choose the starting faces below before recording. Return to Lab after saving and select the new track.")
                        OutlinedButton(openLive) { Text("Open Live to record") }
                        if (tracks.isEmpty()) Text("Save a calibrated cup track in Live to use this mode.")
                        else {
                            var list by remember { mutableStateOf(false) }
                            OutlinedButton({ list = !list }) { Text(if (list) "Close track list" else "Choose saved track") }
                            if (list) Column(Modifier.heightIn(max = 240.dp).verticalScroll(rememberScrollState())) {
                                for (row in tracks) TextButton({ trackId = row.id; list = false }) {
                                    Text("${row.title} · ${stamp(row.createdMs)}")
                                }
                            }
                            tracks.firstOrNull { it.id == id }?.let { Text(it.title) }
                            source?.second?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                            if (priorLock != null) {
                                Hint("This path already has a lock. Use a fresh recording for another trial.")
                                TextButton({ selected = priorLock.first }) { Text("Open existing lock") }
                            }
                        }
                    } else {
                        Hint("Generated motion for practice. Practice outcomes stay out of the recorded-track scores.")
                        Whole("Motion scale", "mm", amplitude, 0..100) { amplitude = it }
                        Whole("Cycles", "", cycles, 1..4) { cycles = it }
                        Whole("Duration", "s", seconds, 2..5) { seconds = it }
                        Whole("Turn amplitude", "°", turn, 0..60) { turn = it }
                        if (closed) {
                            Whole("Vertical lift", "mm", lift, 0..80) { lift = it }
                            Hint("The level cup rises and returns twice per cycle. Lift is simulated only.")
                        }
                    }
                    path?.let { PathReadings(it) }
                }
                Panel {
                    Section("2  ·  Initial orientation")
                    Hint("Look before covering. Choose the upward face, the face toward the bottom of the image, and the face on the right. Opposite sides must sum to seven.")
                    fun validNext(a: Int, b: Int, old: Int): Int {
                        fun valid(n: Int) = n != a && n != 7-a && n != b && n != 7-b
                        return if (valid(old)) old else (1..6).first { valid(it) }
                    }
                    FacePicker("Top",top) {
                        top = it
                        front = validNext(top,0,front)
                        right = validNext(top,front,right)
                    }
                    FacePicker("Front",front,setOf(top,7-top)) {
                        front = it
                        right = validNext(top,front,right)
                    }
                    FacePicker("Right",right,setOf(top,7-top,front,7-front)) { right = it }
                    Hint("A conflicting selection adjusts the other faces. Check all three before running.")
                }
                Panel {
                    Section("3  ·  Die and cup")
                    Hint("Center a sharp-edged, uniform cube. Use straight sides and a flat lid. Start with square walls aligned to the image.")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(!round, { round = false }, label = { Text("Square") })
                        FilterChip(round, { round = true; width = width.coerceAtLeast(60) }, label = { Text("Round") })
                    }
                    Whole("Die edge", "mm", edge, 12..25) { edge = it }
                    Whole("Mass", "g", mass, 1..30) { mass = it }
                    Whole(if (round) "Inside diameter" else "Inside width", "mm", width, (if (round) 60 else 55)..140) { width = it }
                    Whole("Inside height", "mm", height, 50..140) { height = it }
                    SliderField("Contact friction", "", friction, 0f..1f,100) { friction = it }
                    SliderField("Rebound fraction", "", restitution, 0f.. .85f,100) { restitution = it }
                    FilterChip(separate, { separate = !separate }, label = { Text("Separate base settings") })
                    if (separate) {
                        Hint("Side and lid settings stay above. Set different contact values for the table or cup bottom below.")
                        Whole("Base friction × 100", "", bottomFriction, 0..100) { bottomFriction = it }
                        Whole("Base rebound", "%", bottomRebound, 0..85) { bottomRebound = it }
                    }
                    Hint("Mass scales energy. It cancels from the motion of this uniform cube against prescribed walls.")
                }
                Panel {
                    Section("4  ·  Starting uncertainty")
                    Whole("Center error per axis", "mm", offset, 0..8) { offset = it }
                    Whole("Yaw error", "°", yaw, 0..45) { yaw = it }
                    Hint("Each trajectory samples independent uniform deviations within these limits. Yaw is the twist around the vertical axis.")
                    FilterChip(varyFriction,{ varyFriction = !varyFriction },label = { Text("Vary friction · experimental") })
                    if (varyFriction) {
                        if (maxSpread>1) Whole("Friction range ±", "hundredths", minOf(spread,maxSpread),1..maxSpread) { spread=it }
                        if (maxSpread==0) Hint("Move contact friction away from 0 or 1 to sample a range.")
                        else Hint("Assume a uniform coefficient from ${(mu/100.0-range).f()} to ${(mu/100.0+range).f()} per trajectory. The draw applies to all contacts except a separately set base. This range is your assumption.")
                    }
                    Text("Trajectories")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (n in listOf(32,64,128,256)) FilterChip(count == n,{ count = n },label = { Text(n.toString()) })
                    }
                    Text("Physics steps per second")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (hz in listOf(720,1440)) FilterChip(rate == hz,{ rate = hz },label = { Text("$hz Hz") })
                    }
                    Hint("A finer step costs more time. Impacts can be sensitive to this choice. Compare settings in practice before a recorded experiment.")
                    PowerGuidance(config) { count=32; rate=720 }
                    Metric("Seed", seed.toString())
                    TextButton({ seed = if (seed == 9999) 1 else seed+1 }) { Text("Change seed") }
                }
                if (offset == 0 && yaw == 0 && range == .0) Hint("Increase center or yaw error to simulate more than one starting state.")
                if (measured && path == null) Hint("Choose a compatible cup recording in Motion source to enable simulation.")
                Button({ preview = true }, Modifier.fillMaxWidth(), enabled = config != null && priorLock == null && (offset > 0 || yaw > 0 || range > 0)) {
                    Text("Simulate hidden die")
                }
                Hint("Tilt, taper, unmeasured rotation or lift, rounded dice and incorrect scale can invalidate this model.")
            }
        }
    }
}

@Composable
private fun Whole(label: String, unit: String, value: Int, range: IntRange, change: (Int) -> Unit) {
    SliderField(label, unit, value.toFloat(), range.first.toFloat()..range.last.toFloat(), 1) { change(it.toInt()) }
}

@Composable
internal fun PathReadings(path: CupPath) {
    Metric("Duration", "${path.duration.f(3)} s")
    Metric("Distance", "${path.distance.f(3)} m")
    Metric("Peak sampled speed", "${path.maxSpeed.f()} m/s")
    Metric("Average sample rate", "${((path.points.size - 1)/path.duration).f(1)} Hz")
    path.meanMatch?.let { Metric("Mean patch similarity", it.f(3)) }
    path.markMatch?.let { Metric("Second mark similarity", it.f(3)) }
    if (path.source == "track" && path.markMatch == null) Hint("One mark only. Rotation is unknown and assumed zero.")
    else Metric("Total turn", "${Math.toDegrees(path.turn).f(1)}°")
    if (path.maxLift > 0) Metric("Peak simulated lift", "${(path.maxLift*1000).f(1)} mm")
    if (path.source == "track") Hint("Patch similarity cannot establish identity or rule out tilt.")
}

@Composable
internal fun FacePicker(label: String, value: Int, blocked: Set<Int> = emptySet(), select: (Int) -> Unit) {
    Text(label)
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val columns = if (maxWidth >= 308.dp) 6 else 3
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (faces in (1..6).chunked(columns)) Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                for (face in faces) {
                    val chosen = value == face
                    val allowed = face !in blocked
                    Surface(onClick = { select(face) }, enabled = allowed,
                        modifier = Modifier.size(48.dp).semantics { contentDescription = "$label face $face"; selected = chosen },
                        color = when {
                            chosen -> MaterialTheme.colorScheme.primary
                            !allowed -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.primaryContainer
                        }, shape = RoundedCornerShape(12.dp)) {
                        Box(contentAlignment = Alignment.Center) {
                            if (allowed) Pips(face, LocalContentColor.current)
                            else Text("–")
                        }
                    }
                }
            }
        }
    }
}
