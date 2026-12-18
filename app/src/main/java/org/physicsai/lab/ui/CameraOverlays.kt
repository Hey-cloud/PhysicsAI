package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import org.physicsai.lab.LabModel

internal enum class Layer(val label: String) {
    PATH("Measured path"), FUTURE("Forecast"), ARROW("Velocity"), GHOST("Future positions"),
    GRID("Scale grid"), PLAN("Scene outlines"), MASS("Mass center")
}
internal data class Style(val on: Boolean, val width: Float, val color: Int)
private val palette = listOf(Mint,Apricot,Color(0xFFD3BDFF),Color.White)
private val names = listOf("Mint","Amber","Lilac","White")

@Stable
internal class Overlays {
    private val styles = mutableStateMapOf<Layer,Style>().apply {
        Layer.entries.forEach {
            put(it,Style(it==Layer.PATH || it==Layer.FUTURE || it==Layer.PLAN || it==Layer.MASS,if(it==Layer.GRID) 1f else 2f,
                when(it) { Layer.PATH -> 0; Layer.FUTURE,Layer.GHOST -> 1; Layer.PLAN -> 2; else -> 3 }))
        }
    }
    var scene by mutableStateOf<TwinScene?>(null)
    operator fun get(layer: Layer) = styles.getValue(layer)
    operator fun set(layer: Layer, style: Style) { styles[layer]=style }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun OverlayPanel(model: LabModel, settings: Overlays, calibrated: Boolean, angled: Boolean=false) {
    var show by remember { mutableStateOf(false) }
    var layer by remember(settings) { mutableStateOf(if (angled) Layer.GRID else Layer.PATH) }
    TextButton({ show = !show }) { Text(if (show) "Close overlay controls" else "Camera overlays") }
    if (!show) return
    Panel {
        Section("Camera overlays")
        if (!angled) Hint("Choose a layer to adjust its line weight and color. Dashes show a steady-motion forecast. Rings mark 50 ms steps. The velocity arrow shows 100 ms of travel.")
        if (calibrated) {
            if (angled) Hint("The scene origin is the center of the rectangle. +X points right and +Y points up. Only parts inside the rectangle appear. A cross marks the model’s mass center projected onto the surface.")
            else Hint("Keep the phone fixed and parallel. The first reference mark is the origin. +X runs to the second mark. The grid spacing is one fifth of that distance. Scene outlines are plan views without depth tracking.")
            ScenePicker(model) { settings.scene=it; layer=Layer.PLAN; settings[layer]=settings[layer].copy(on=true) }
            settings.scene?.let {
                Metric("Scene objects",it.bodies.size.toString())
                TextButton({ settings.scene=null }) { Text("Clear scene overlay") }
            }
        } else Hint("Mark a distance scale for the grid and saved scene outlines.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            val surface = listOf(Layer.GRID,Layer.PLAN,Layer.MASS)
            val layers = if (angled) surface else Layer.entries.filter {
                it != Layer.MASS && (calibrated || it !in surface)
            }
            layers.forEach { l ->
                FilterChip(layer==l,{layer=l},label={Text(l.label)})
            }
        }
        val s = settings[layer]
        Row {
            Text("Show ${layer.label}",Modifier.weight(1f))
            Switch(s.on,{settings[layer]=s.copy(on=it)},Modifier.semantics { contentDescription="Show ${layer.label}" })
        }
        if (s.on) {
            if ((layer==Layer.PLAN || layer==Layer.MASS) && settings.scene==null) Hint("Choose a saved scene above to draw its outlines.")
            SliderField("Line width","dp",s.width,1f..5f,1) { settings[layer]=s.copy(width=it) }
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                names.forEachIndexed { i,name -> FilterChip(s.color==i,{settings[layer]=s.copy(color=i)},label={Text(name)}) }
            }
        }
    }
}

internal fun Point.offset() = Offset(x.toFloat(),y.toFloat())

internal fun DrawScope.drawSurface(settings: Overlays, grid: List<Pair<Point,Point>>,
                                   outlines: List<Pair<Point,Point>>, centerMmProjected: Point?) {
    fun stroke(layer: Layer, a: Offset, b: Offset) {
        val s = settings[layer]
        if (!s.on) return
        val alpha = if (layer==Layer.GRID) .55f else 1f
        drawLine(Color.Black.copy(alpha*.8f),a,b,(s.width+2).dp.toPx())
        drawLine(palette[s.color].copy(alpha),a,b,s.width.dp.toPx())
    }
    grid.forEach { (a,b) -> stroke(Layer.GRID,a.offset(),b.offset()) }
    outlines.forEach { (a,b) -> stroke(Layer.PLAN,a.offset(),b.offset()) }
    centerMmProjected?.offset()?.let { p ->
        val r = 10.dp.toPx()
        stroke(Layer.MASS,p-Offset(r,0f),p+Offset(r,0f))
        stroke(Layer.MASS,p-Offset(0f,r),p+Offset(0f,r))
    }
}

internal fun DrawScope.drawReference(settings: Overlays,scale: Calibration,plan: List<List<Point>>) {
    val grid = settings[Layer.GRID]
    if (grid.on) {
        val step = scale.metres*200
        // Bound work even when the scale is tiny. Draw a 20 x 20 cell patch around the origin.
        for (i in -10..10) {
            val color = palette[grid.color].copy(alpha=if(i==0) .92f else .42f)
            drawLine(color,scale.mapPlane(-10*step,i*step).offset(),scale.mapPlane(10*step,i*step).offset(),grid.width.dp.toPx())
            drawLine(color,scale.mapPlane(i*step,-10*step).offset(),scale.mapPlane(i*step,10*step).offset(),grid.width.dp.toPx())
        }
    }
    val scene = settings[Layer.PLAN]
    if (scene.on) for (path in plan) for (j in 1..path.lastIndex) {
        drawLine(Color.Black.copy(.65f),path[j-1].offset(),path[j].offset(),(scene.width+2).dp.toPx())
        drawLine(palette[scene.color],path[j-1].offset(),path[j].offset(),scene.width.dp.toPx())
    }
}

internal fun DrawScope.drawMotion(settings: Overlays, path: List<Observation>, fit: Estimate.Forecast?) {
    val trail = settings[Layer.PATH]
    if (trail.on) for (i in 1..path.lastIndex)
        drawLine(palette[trail.color],path[i-1].position.offset(),path[i].position.offset(),trail.width.dp.toPx())
    if (fit==null || path.isEmpty()) return
    val p = path.last().position.offset()
    val end = fit.at.offset()
    val future = settings[Layer.FUTURE]
    if (future.on) {
        drawLine(palette[future.color],p,end,future.width.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(10f,7f)))
        drawCircle(palette[future.color],(future.width+2).dp.toPx(),end)
    }
    val velocity = Offset(fit.vx.toFloat(),fit.vy.toFloat())
    val ghost = settings[Layer.GHOST]
    if (ghost.on) for (i in 0..4) drawCircle(palette[ghost.color],(ghost.width+4).dp.toPx(),
        end-velocity*(i*.05f),style=Stroke(ghost.width.dp.toPx()))
    val arrow = settings[Layer.ARROW]
    val d = velocity*.1f
    if (arrow.on && d.getDistance() >= 2f) {
        val tip = p+d
        val head = d*(minOf(.4f,14.dp.toPx()/d.getDistance()))
        val cross = Offset(-head.y,head.x)*.55f
        for (start in listOf(p,tip-head+cross,tip-head-cross))
            drawLine(palette[arrow.color],start,tip,arrow.width.dp.toPx())
    }
}
