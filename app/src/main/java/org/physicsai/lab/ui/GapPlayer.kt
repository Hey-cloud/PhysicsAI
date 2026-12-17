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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlin.math.*
import org.physicsai.core.*

internal val modeNames = listOf("Coast", "Brake", "Left turn", "Right turn")
private val colors = listOf(Mint, Apricot, Color(0xFFB1BFFF), Color(0xFFFF9FCC))

@Composable
fun GapPlayer(prior: GapResult.Prediction, returned: Observation?, update: Update?) {
    val input = prior.input
    val end = prior.history.lastIndex
    var step by rememberSaveable(input) { mutableIntStateOf(end) }
    var play by remember { mutableStateOf(false) }
    val current = step.coerceIn(0,end)
    val cloud = prior.history[current]
    val showReturn = returned != null && current == end
    LaunchedEffect(returned) {
        if (returned != null) { play = false; step = end }
    }
    LaunchedEffect(play) {
        if (!play) return@LaunchedEffect
        val initial = step
        val start = withFrameNanos { it }
        while (step < end) {
            val sec = (withFrameNanos { it } - start) * 1e-9
            step = min(end, initial + (sec / .12).toInt())
        }
        play = false
    }
    Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("+${cloud.seconds.f(3)} s", style = MaterialTheme.typography.titleMedium)
                Text("${input.count} particles", color = Mint)
            }
            Canvas(Modifier.fillMaxWidth().aspectRatio((input.width.toFloat() / input.height).coerceIn(.9f, 2f))
                .clipToBounds().semantics {
                    contentDescription = "Visible path and four sampled continuations. ${cloud.radius90.f(1)} pixel spread at ${cloud.seconds.f(3)} seconds."
                }) {
                val scale = min(size.width / input.width, size.height / input.height)
                val w = input.width * scale
                val h = input.height * scale
                val origin = Offset((size.width - w) / 2, (size.height - h) / 2)
                fun map(p: Point) = origin + Offset(p.x.toFloat() * scale, p.y.toFloat() * scale)
                clipRect(origin.x, origin.y, origin.x + w, origin.y + h) {
                    for (i in 1..7) drawLine(Mint.copy(.12f), origin + Offset(i*w/8, 0f), origin + Offset(i*w/8, h))
                    for (i in 1..4) drawLine(Mint.copy(.12f), origin + Offset(0f, i*h/5), origin + Offset(w, i*h/5))
                    input.visible.zipWithNext().forEach { (a,b) ->
                        drawLine(Color.White, map(a.position), map(b.position), 2.dp.toPx())
                    }
                    drawCircle(Color.White, 4.dp.toPx(), map(input.visible.last().position))
                    for (i in colors.indices) {
                        val path = Path()
                        for (k in 0..current) {
                            val p = map(prior.history[k].centers[i])
                            if (k == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x,p.y)
                        }
                        drawPath(path, colors[i], style = Stroke(1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 3.dp.toPx()))))
                        val point = map(cloud.centers[i])
                        drawCircle(colors[i], 3.dp.toPx(), point)
                    }
                    for (sample in cloud.particles)
                        drawCircle(colors[sample.mode.ordinal].copy(.48f), 1.4.dp.toPx(), map(sample.point))
                    drawCircle(Color.White.copy(.6f), cloud.radius90.toFloat() * scale, map(cloud.center),
                        style = Stroke(1.dp.toPx()))
                    if (showReturn) {
                        val p = map(requireNotNull(returned).position)
                        val r = 7.dp.toPx()
                        drawCircle(Ink, r, p)
                        drawCircle(Color.White, r, p, style = Stroke(2.dp.toPx()))
                        drawLine(Color.White, p - Offset(r,0f), p + Offset(r,0f), 1.5.dp.toPx())
                        drawLine(Color.White, p - Offset(0f,r), p + Offset(0f,r), 1.5.dp.toPx())
                    }
                }
                drawRect(if (input.walls) Apricot else Mint.copy(.5f), origin, Size(w,h), style = Stroke(1.5.dp.toPx()))
            }
            for (row in 0..1) Row(Modifier.fillMaxWidth()) {
                for (i in row*2..row*2+1) {
                    Text("●  ${modeNames[i]}", color = colors[i], modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Slider(current.toFloat(), { play = false; step = it.roundToInt() }, valueRange = 0f..end.toFloat(),
                modifier = Modifier.semantics { contentDescription = "Missing interval timeline" },
                colors = SliderDefaults.colors(activeTrackColor = Mint, thumbColor = Apricot))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Button({
                    if (step >= end) step = 0
                    play = !play
                }, colors = ButtonDefaults.buttonColors(containerColor = Mint, contentColor = Ink)) {
                    Text(if (play) "Pause" else "Play gap")
                }
                TextButton({ play = false; step = end }) { Text("End of gap", color = Mint) }
            }
            Text("90% sample radius  ${cloud.radius90.f(1)} px   ·   ${(100 * cloud.inView).f(0)}% in view",
                style = MaterialTheme.typography.bodyMedium)
            Text(cloud.reason ?: "Estimated center  (${cloud.center.x.f(1)}, ${cloud.center.y.f(1)}) px", color = Apricot)
            if (showReturn) Text("White cross · returned point", style = MaterialTheme.typography.bodyMedium)
        }
    }
    Hint("Solid white shows the visible track. Dashed lines are model averages. The circle encloses 90% of sampled endpoints before the return. It has no calibrated coverage guarantee.")
    var details by rememberSaveable { mutableStateOf(false) }
    TextButton({ details = !details }) { Text(if (details) "Hide path details" else "Inspect possible paths") }
    if (details) Panel {
        Section("At +${cloud.seconds.f(3)} s · x, y in px")
        cloud.centers.forEachIndexed { i, p -> Metric(modeNames[i], "${p.x.f(1)}, ${p.y.f(1)}") }
        Hint("Coordinates start at the upper left. Positive y points down. Each pair is a model average. No measured sample is added.")
        if (showReturn && update?.weights != null) Hint("The chart retains the original paths. The return updates the weights below.")
    }
}
