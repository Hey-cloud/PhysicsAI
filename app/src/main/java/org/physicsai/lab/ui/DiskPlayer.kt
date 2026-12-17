package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlin.math.*
import org.physicsai.core.*

private val palette = listOf(Mint, Apricot, Color(0xFFA5BEFF), Color(0xFFFFACC3), Color(0xFFF6E17E), Color(0xFFD7B4FF))
internal fun diskColor(index: Int) = palette[index]

@Composable
fun DiskPlayer(trial: Trial, reference: Trial?, current: Boolean) {
    val c = trial.config
    var requestedFrame by rememberSaveable(c) { mutableIntStateOf(0) }
    var playing by remember(c) { mutableStateOf(false) }
    var speed by rememberSaveable { mutableFloatStateOf(1f) }
    val end = trial.frames.lastIndex
    val frame = requestedFrame.coerceIn(0, end)
    val f = trial.frames[frame]
    val time = frame.toDouble() / c.hz
    val firstLater = trial.impacts.binarySearch { if (it.frame <= frame) -1 else 1 }.inv()
    val event = trial.impacts.getOrNull(firstLater - 1)
    val next = trial.impacts.getOrNull(firstLater)
    var vectors by rememberSaveable { mutableStateOf(false) }
    fun jump(i: Int) { playing = false; requestedFrame = i.coerceIn(0, end) }
    LaunchedEffect(playing, speed, c, current) {
        if (!playing || !current) return@LaunchedEffect
        val first = frame
        val started = withFrameNanos { it }
        while (requestedFrame < end) {
            val elapsed = (withFrameNanos { it } - started) * 1e-9
            requestedFrame = min(end, first + (elapsed * speed * c.hz).toInt())
        }
        playing = false
    }
    Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("${time.f(3)} / ${c.seconds} s", fontWeight = FontWeight.Bold)
                Text(if (current) "${trial.impacts.size} impacts" else "Updating…", color = Mint)
            }
            ArenaPlot(trial, frame, vectors)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("A  ${f.a.speed.f()} m/s", color = Mint)
                Text("B  ${f.b.speed.f()} m/s", color = Apricot)
            }
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                drawLine(Color.White.copy(.4f), Offset(0f, center.y), Offset(size.width, center.y), 1.dp.toPx())
                trial.impacts.forEach { impact ->
                    val x = size.width * impact.frame / end
                    if (impact.contact == Contact.DISKS) drawCircle(Apricot, 4.dp.toPx(), Offset(x, center.y))
                    else drawLine(Mint, Offset(x, 2f), Offset(x, size.height - 2f), 1.5.dp.toPx())
                }
            }
            Slider(frame.toFloat(), { jump(it.roundToInt()) }, enabled = current, valueRange = 0f..end.toFloat(),
                modifier = Modifier.semantics { contentDescription = "Collision timeline" },
                colors = SliderDefaults.colors(thumbColor = Apricot, activeTrackColor = Mint))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Button({
                    if (frame == end) requestedFrame = 0
                    playing = !playing
                }, enabled = current, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text(if (playing) "Pause" else if (frame == end) "Replay" else "Play")
                }
                TextButton({ jump(0) }) { Text("Reset", color = Color.White) }
                TextButton({ speed = when (speed) { 1f -> .25f; .25f -> 2f; else -> 1f } },
                    Modifier.semantics { contentDescription = "Change simulation speed" }) { Text("${speed}×", color = Mint) }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TextButton({ jump(frame + 1) }, enabled = current && frame < end) {
                    Text("Step", color = if (frame < end) Color.White else Color.LightGray)
                }
                TextButton({ next?.let { jump(it.frame) } }, enabled = next != null && current) {
                    Text("Next impact", color = if (next != null) Mint else Color.LightGray)
                }
            }
            Text(if (event == null) "No impacts yet" else {
                val where = if (event.contact == Contact.DISKS) event.disk.replace("+", " + ") else "${event.disk} · ${event.contact.name.lowercase()}"
                "$where at ${event.seconds.f(3)} s · ${event.normalImpulse.f(2)} N·s"
            }, style = MaterialTheme.typography.bodyMedium)
            TextButton({ vectors = !vectors }) {
                Text(if (vectors) "Hide velocity arrows" else "Show velocity arrows", color = Mint)
            }
            if (vectors) Text("Arrows show velocity × 0.15 s. Long arrows clip at the walls.", style = MaterialTheme.typography.bodySmall)
        }
    }
    val initial = trial.frames.first().energy(c)
    Panel {
        Section("System at ${time.f(3)} s")
        Metric("Disks", (2 + c.extra.size).toString())
        Metric("Energy", "${f.energy(c).f(3)} J")
        Metric("Energy change", "${(f.energy(c) - initial).f(3)} J")
        Metric("Momentum x, y", "${f.px(c).f()}, ${f.py(c).f()} kg·m/s")
        Metric("Spin A, B", "${f.a.spin.f()}, ${f.b.spin.f()} rad/s")
        var expanded by rememberSaveable { mutableStateOf(false) }
        TextButton({ expanded = !expanded }) { Text(if (expanded) "Hide values" else "Inspect all disks") }
        if (expanded) {
            for (i in c.disks.indices) {
                val name = 'A' + i
                val body = f[i]
                Metric("$name · x, y", "${body.x.f(3)}, ${body.y.f(3)} m")
                Metric("$name · vx, vy", "${body.vx.f(3)}, ${body.vy.f(3)} m/s")
                Metric("$name · spin", "${body.spin.f(3)} rad/s")
            }
            Hint("Energy includes height and spin. Applied loads can do work. Walls, forces and gravity can change momentum. Dots mark disk collisions. Ticks mark wall impacts. Impulse values show the normal component.")
        }
    }
    if (reference != null) {
        Panel {
            Section("Pinned comparison")
            val ref = reference.config
            val ticks = (time * ref.hz).roundToInt()
            if (time <= ref.seconds) {
                Text("Current  /  Pinned at ${(ticks.toDouble() / ref.hz).f(3)} s")
                Surface(color = Ink, shape = RoundedCornerShape(14.dp)) {
                    Row(Modifier.padding(8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.weight(1f)) { ArenaPlot(trial, frame, vectors) }
                        Box(Modifier.weight(1f)) { ArenaPlot(reference, ticks, vectors) }
                    }
                }
                Metric("Current energy", "${f.energy(c).f(3)} J")
                Metric("Reference energy", "${reference.frames[ticks].energy(ref).f(3)} J")
            } else Hint("The reference ends at ${ref.seconds} s.")
            Metric("Impacts · current", trial.impacts.size.toString())
            Metric("Impacts · pinned", reference.impacts.size.toString())
            Hint("The reference uses its nearest time step. Totals cover each full trial. Pinning lasts until you leave this screen.")
        }
    }
}

@Composable
private fun ArenaPlot(trial: Trial, frame: Int, vectors: Boolean) {
    val c = trial.config
    val f = trial.frames[frame]
    val disks = remember(c) { c.disks }
    Canvas(Modifier.fillMaxWidth().aspectRatio((Arena.WIDTH / Arena.HEIGHT).toFloat()).clipToBounds().semantics {
        contentDescription = "${disks.size} solid disks. Count stripes from one for A. Inspect all disks for positions."
    }) {
        val scale = min(size.width / Arena.WIDTH, size.height / Arena.HEIGHT)
        fun at(x: Double, y: Double) = Offset((x * scale).toFloat(), size.height - (y * scale).toFloat())
        for (x in 1..9) drawLine(Mint.copy(.12f), at(x.toDouble(), 0.0), at(x.toDouble(), 6.0), 1.dp.toPx())
        for (y in 1..5) drawLine(Mint.copy(.12f), at(0.0, y.toDouble()), at(10.0, y.toDouble()), 1.dp.toPx())
        drawRect(Mint.copy(.65f), style = Stroke(2.dp.toPx()))
        fun render(disk: Disk, body: BodyState, color: Color, index: Int) {
            val p = at(body.x, body.y)
            val r = (scale * disk.radius).toFloat()
            val trail = Path()
            val first = (frame - c.hz).coerceAtLeast(0)
            for (i in first..frame) {
                val state = trial.frames[i][index]
                val pt = at(state.x, state.y)
                if (i == first) trail.moveTo(pt.x, pt.y) else trail.lineTo(pt.x, pt.y)
            }
            drawPath(trail, color.copy(.65f), style = Stroke(2.dp.toPx()))
            drawCircle(color, r, p)
            drawCircle(Color.White.copy(.65f), r, p, style = Stroke(1.dp.toPx()))
            fun stripe(theta: Double) {
                val v = Offset(cos(theta).toFloat(), -sin(theta).toFloat())
                drawLine(Ink, p, p + v * (.8f * r), r * .17f, StrokeCap.Round)
            }
            for (j in 0..index) stripe(body.angle + j * 2 * PI / (index + 3))
            drawCircle(Ink, r * .16f, p)
            if (vectors && body.speed > .05) {
                val v = Offset(body.vx.toFloat(), -body.vy.toFloat())
                val tip = p + v * (.15 * scale).toFloat()
                val u = v / v.getDistance()
                val side = Offset(-u.y, u.x)
                val length = min(6.dp.toPx(), (tip - p).getDistance() * .5f)
                drawLine(Color.White, p, tip, 1.5.dp.toPx())
                for (sign in listOf(-1, 1)) drawLine(Color.White, tip,
                    tip + (side * (.55f * sign) - u) * length, 1.5.dp.toPx())
            }
        }
        disks.forEachIndexed { i, d -> render(d, f[i], diskColor(i), i) }
    }
}
