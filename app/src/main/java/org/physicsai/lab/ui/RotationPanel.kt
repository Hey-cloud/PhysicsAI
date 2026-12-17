package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.physicsai.core.RotationBounds
import kotlin.math.*

@Composable
fun RotationPanel() {
    var open by rememberSaveable { mutableStateOf(false) }
    var first by rememberSaveable { mutableFloatStateOf(330f) }
    var last by rememberSaveable { mutableFloatStateOf(15f) }
    var interval by rememberSaveable { mutableFloatStateOf(.5f) }
    var gap by rememberSaveable { mutableFloatStateOf(.4f) }
    var error by rememberSaveable { mutableFloatStateOf(3f) }
    var speed by rememberSaveable { mutableFloatStateOf(180f) }
    var accel by rememberSaveable { mutableFloatStateOf(60f) }
    Panel {
        Section("Hidden rotation")
        Hint("Use a directed arrow on a flat rotating object. Enter two visible angles measured counterclockwise from the right. Initial settings are an example.")
        OutlinedButton({ open = !open }) { Text(if (open) "Close angle tool" else "Estimate hidden angle") }
        if (!open) return@Panel
        val arcs = RotationBounds.possible(first.toDouble(), last.toDouble(), interval.toDouble().coerceAtLeast(.05),
            gap.toDouble(), error.toDouble(), speed.toDouble(), accel.toDouble())
        val color = MaterialTheme.colorScheme.primary
        val outline = MaterialTheme.colorScheme.outline
        Canvas(Modifier.fillMaxWidth().height(155.dp).semantics { contentDescription = "Possible final headings. Numerical ranges follow." }) {
            val radius = size.minDimension * .41f
            drawCircle(outline, radius, style = Stroke(1.dp.toPx()))
            val radians = last * PI / 180
            drawLine(outline, center, center + Offset(cos(radians).toFloat(), -sin(radians).toFloat()) * radius, 2.dp.toPx())
            for (arc in arcs) drawArc(color, -(arc.center + arc.radius).toFloat(), max(.5f, (arc.radius * 2).toFloat()), false,
                center - Offset(radius, radius), Size(radius * 2, radius * 2), style = Stroke(8.dp.toPx()))
        }
        when {
            arcs.isEmpty() -> Hint("No rotation fits these limits. Check the readings or raise the speed limit.")
            arcs.any { it.radius >= 180 } -> Hint("Every heading remains possible under these bounds.")
            else -> arcs.forEach { Metric("Extra turns ${it.turns}", "${it.center.f(1)}° ± ${it.radius.f(1)}°") }
        }
        Hint("The line marks the last reading. Arcs show conservative bounds, including possible full turns between readings. No probabilities or 3D pose are inferred.")
        SliderField("First angle", "°", first, 0f..359f, 1) { first = it }
        SliderField("Last angle", "°", last, 0f..359f, 1) { last = it }
        SliderField("Between readings", "s", interval, .05f..2f, 100) { interval = it }
        SliderField("Time hidden", "s", gap, 0f..1.5f, 100) { gap = it }
        SliderField("Reading error", "°", error, 0f..30f, 1) { error = it }
        SliderField("Speed limit", "°/s", speed, 0f..1440f, 1) { speed = it }
        SliderField("Acceleration limit", "°/s²", accel, 0f..1440f, 1) { accel = it }
    }
}
