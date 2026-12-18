package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import org.physicsai.lab.Page
import org.physicsai.lab.data.Summary

@Composable
fun Home(history: List<Summary>, go: (Page) -> Unit, note: () -> Unit, pending: Boolean,
         predict: ()->Unit,analyze: ()->Unit,projectile: ()->Unit,spatial: ()->Unit) {
    val example = remember { Launch(12.0, 40.0, 1.5, 9.81) }
    PageColumn {
        Header("Pocket laboratory", "PhysicsAI")
        Button({ go(Page.Live) },Modifier.fillMaxWidth().heightIn(min=56.dp)) {
            Icon(Page.Live.icon,null)
            Spacer(Modifier.width(10.dp))
            Text(if (pending) "Review unfinished track" else "Observe with camera",style=MaterialTheme.typography.titleMedium)
        }
        Column(verticalArrangement=Arrangement.spacedBy(10.dp)) {
            @Composable
            fun task(title: String,detail: String,modifier: Modifier,action: ()->Unit) {
                Surface(onClick=action,modifier=modifier,shape=RoundedCornerShape(18.dp),
                    color=MaterialTheme.colorScheme.secondaryContainer) {
                    Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                        Text(title,style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold)
                        Text(detail,style=MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            val stack=androidx.compose.ui.platform.LocalDensity.current.fontScale>1.25f
            if (stack) {
                task("Predict","Dice lab",Modifier.fillMaxWidth(),predict)
                task("Experiment","New field note",Modifier.fillMaxWidth(),note)
                task("Analyze","Learning lab",Modifier.fillMaxWidth(),analyze)
                task("Library","Saved experiments",Modifier.fillMaxWidth()) { go(Page.Journal) }
            } else {
                Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    task("Predict","Dice lab",Modifier.weight(1f).fillMaxHeight(),predict)
                    task("Experiment","New field note",Modifier.weight(1f).fillMaxHeight(),note)
                }
                Row(Modifier.height(IntrinsicSize.Min),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                    task("Analyze","Learning lab",Modifier.weight(1f).fillMaxHeight(),analyze)
                    task("Library","Saved experiments",Modifier.weight(1f).fillMaxHeight()) { go(Page.Journal) }
                }
            }
        }
        if (!pending) OutlinedButton(spatial,Modifier.fillMaxWidth()) { Text("3D dice experiment") }
        Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(24.dp)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("PROJECTILE  /  SIMULATION", style = MaterialTheme.typography.labelMedium, color = Mint)
                Text("How far will it fly?", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("12 m/s  ·  40°  ·  ${example.range.f()} m range")
                Trajectory(example, 0.62f, Modifier.height(108.dp))
                Button(projectile, Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text("Open sandbox")
                }
            }
        }
        ResearchButton(remember { Record("Example","",1,shot=Shot(example)) })
        Hint("Ask about this simulated launch, or open any saved experiment in Journal to discuss its results.")
        if (history.isNotEmpty()) {
            Section("Latest experiment")
            Text(history.first().title)
            Hint(stamp(history.first().createdMs))
            TextButton({ go(Page.Journal) }) { Text("View journal") }
        }
    }
}

@Composable
internal fun Trajectory(shot: Launch, progress: Float, modifier: Modifier) {
    Canvas(modifier.fillMaxWidth().semantics {
        contentDescription = "Simulated projectile. Range ${shot.range.f()} metres, peak ${shot.peak.f()} metres."
    }) {
        val margin = 12.dp.toPx()
        val bottom = size.height - margin
        val width = (size.width - 2 * margin).coerceAtLeast(1f)
        val height = (size.height - 2 * margin).coerceAtLeast(1f)
        val scale = min(width / max(shot.range, 0.01), height / max(shot.peak, 0.01))
        val start = (size.width - shot.range * scale) / 2
        fun pos(t: Double): Offset {
            val p = shot.at(t.coerceIn(0.0, shot.flight))
            return Offset((start + p.x * scale).toFloat(), (bottom - p.y * scale).toFloat())
        }
        for (i in 0..8) {
            val x = margin + width * i / 8
            drawLine(Mint.copy(alpha = .12f), Offset(x, margin), Offset(x, bottom), 1.dp.toPx())
        }
        for (i in 0..4) {
            val y = bottom - height * i / 4
            drawLine(Mint.copy(alpha = if (i == 0) .5f else .12f), Offset(margin, y),
                Offset(margin + width, y), 1.dp.toPx())
        }
        val path = Path()
        for (i in 0..120) {
            val p = pos(shot.flight * (i / 120.0))
            if (i == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(path, Mint, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
        for (i in 0..10) drawCircle(Mint, 2.6.dp.toPx(), pos(shot.flight * (i / 10.0)))
        val ball = pos(progress * shot.flight)
        drawCircle(Ink, 9.dp.toPx(), ball)
        drawCircle(Apricot, 6.dp.toPx(), ball)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Sandbox(model: LabModel,requestedMode: Int?,consumed: ()->Unit,openLive: () -> Unit) {
    // Keep tab switching local to the lab's saved state, including across activity recreation.
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val mode=requestedMode ?: selected
    LaunchedEffect(requestedMode) {
        if (requestedMode!=null) {
            selected=requestedMode
            consumed()
        }
    }
    val modes = rememberSaveableStateHolder()
    Column {
        FlowRow(Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, androidx.compose.ui.Alignment.CenterHorizontally)) {
            listOf("Projectile", "Collisions", "Hidden", "Dice", "Mechanics", "Twins").forEachIndexed { i, title ->
                FilterChip(mode == i, { selected=i }, label = { Text(title) })
            }
        }
        modes.SaveableStateProvider(mode) {
            when (mode) {
                0 -> ProjectileLab(model)
                1 -> CollisionLab(model)
                2 -> HiddenLab(model)
                3 -> DiceLab(model, openLive)
                4 -> MechanicsLab(model)
                else -> TwinEditor(model)
            }
        }
    }
}

@Composable
private fun ProjectileLab(model: LabModel) {
    var speed by rememberSaveable { mutableFloatStateOf(12f) }
    var angle by rememberSaveable { mutableFloatStateOf(40f) }
    var height by rememberSaveable { mutableFloatStateOf(1.5f) }
    var g by rememberSaveable { mutableFloatStateOf(9.81f) }
    var save by rememberSaveable { mutableStateOf(false) }
    val shot = remember(speed, angle, height, g) {
        Launch(speed.toDouble(), angle.toDouble(), height.toDouble(), g.toDouble())
    }
    PageColumn {
        Header("Simulation", "Projectile lab")
        ShotPlayer(shot)
        Panel {
            Section("Launch conditions")
            SliderField("Speed", "m/s", speed, 0f..50f, 10) { speed = it }
            SliderField("Angle", "°", angle, 0f..90f, 1) { angle = it }
            SliderField("Initial height", "m", height, 0f..30f, 10) { height = it }
            SliderField("Gravity", "m/s²", g, 1f..25f, 100) { g = it }
            OutlinedButton({ speed = 12f; angle = 40f; height = 1.5f; g = 9.81f },
                Modifier.fillMaxWidth()) { Text("Reset parameters") }
        }
        Button({ save = true }, Modifier.fillMaxWidth()) { Text("Save simulation") }
        Hint("Assumes a point mass, constant downward gravity, flat ground and no air resistance. Real landings can differ.")
    }
    if (save) SaveDialog(model, "Save simulation", "Projectile trial", { save = false }) { title, notes ->
        Record(title, notes, System.currentTimeMillis(), shot = Shot(shot))
    }
}

@Composable
fun ShotPlayer(shot: Launch) {
    var progress by remember(shot) { mutableFloatStateOf(0f) }
    var playing by remember(shot) { mutableStateOf(false) }
    var rate by remember { mutableFloatStateOf(1f) }
    val at = shot.at(shot.flight * progress)
    LaunchedEffect(playing, shot, rate) {
        if (playing) {
            var last = withFrameNanos { it }
            while (progress < 1f) {
                val now = withFrameNanos { it }
                progress = min(1.0, progress + (now - last) * 1e-9 * rate / shot.flight).toFloat()
                last = now
            }
            playing = false
        }
    }
    Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Flight  ${shot.flight.f()} s    ·    Peak  ${shot.peak.f()} m", color = Mint)
            Text("Range  ${shot.range.f()} m", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Trajectory(shot, progress, Modifier.height(170.dp))
            Text("${(shot.flight * progress).f()} s    /    x ${at.x.f()} m    /    y ${at.y.f()} m")
            Slider(progress, { playing = false; progress = it }, enabled = shot.flight > 0,
                modifier = Modifier.semantics { contentDescription = "Flight timeline" },
                colors = SliderDefaults.colors(thumbColor = Apricot, activeTrackColor = Mint))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button({
                    if (progress >= 1f) progress = 0f
                    playing = !playing
                }, enabled = shot.flight > 0, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text(if (playing) "Pause" else if (progress >= 1f) "Replay" else "Play")
                }
                TextButton({ playing = false; progress = 0f }) { Text("Rewind", color = Color.White) }
                TextButton({ rate = when (rate) { 1f -> .25f; .25f -> 2f; else -> 1f } },
                    Modifier.semantics { contentDescription = "Change playback speed" }) {
                    Text("${rate}×", color = Mint)
                }
            }
        }
    }
}

@Composable
fun SliderField(name: String, units: String, value: Float, bounds: ClosedFloatingPointRange<Float>,
                        precision: Int, change: (Float) -> Unit) {
    Column {
        Metric(name, "${value.toDouble().f(if (precision == 1) 0 else if (precision == 10) 1 else 2)} $units")
        Slider(value, { change(round(it * precision) / precision) }, valueRange = bounds,
            modifier = Modifier.semantics {
                contentDescription = if (units.isEmpty()) name else "$name in $units"
                stateDescription = "${value.toDouble().f(if (precision == 1) 0 else if (precision == 10) 1 else 2)} $units".trimEnd()
            })
    }
}
