package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import kotlin.math.*

@Composable
fun TwinView(scene: TwinScene, selected: Int = 0) {
    var azimuth by rememberSaveable { mutableFloatStateOf(32f) }
    var elevation by rememberSaveable { mutableFloatStateOf(31f) }
    var axes by rememberSaveable { mutableStateOf(true) }
    val item = scene.bodies[selected]
    var run by remember(scene,selected) { mutableStateOf(false) }
    var time by remember(scene,selected) { mutableFloatStateOf(0f) }
    LaunchedEffect(run,scene,selected) {
        if (run && item.lift > 0) {
            val begin = withFrameNanos { it }
            val initial = time
            while (time < 1f) time = (initial+(withFrameNanos { it }-begin)*1e-9/(item.fallTime*6)).toFloat().coerceAtMost(1f)
            run = false
        }
    }
    val display = remember(scene,selected,time) { scene.replace(selected,item.duringFall(time.toDouble())) }
    val centroid = display.center
    fun SpacePoint.label() = "${x.f(1)}, ${y.f(1)}, ${z.f(1)} mm"
    Surface(color=Ink,contentColor=Color.White,shape=RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text("ORTHOGRAPHIC   /   OBJECT ${selected+1} OF ${scene.bodies.size}",color=Mint,style=MaterialTheme.typography.labelMedium)
            val extent = remember(scene) {
                max(150.0,scene.bodies.maxOf { max(abs(it.x),abs(it.y))+hypot(it.width.toDouble(),it.span.toDouble())/2 })
            }
            val grid = remember(extent) {
                val edge = ceil(extent/50)*50
                (-floor(edge/50).toInt()..floor(edge/50).toInt()).flatMap { i ->
                    val p = i*50.0
                    listOf(listOf(SpacePoint(-edge,p,0.0),SpacePoint(edge,p,0.0)),
                        listOf(SpacePoint(p,-edge,0.0),SpacePoint(p,edge,0.0)))
                }
            }
            val edges = remember(scene) { scene.bodies.map { it.edges() } }
            val bounds = remember(edges,grid,azimuth,elevation) {
                val all = (edges.flatten() + grid).flatten().map {
                    it.project(azimuth.toDouble(),elevation.toDouble())
                }
                Pair(Point(all.minOf { it.x },all.minOf { it.y }),Point(all.maxOf { it.x },all.maxOf { it.y }))
            }
            val falling = display.bodies[selected]
            val fallOffset = remember(item,falling,elevation) {
                ((item.lift-falling.lift)*cos(Math.toRadians(elevation.toDouble()))).toFloat()
            }
            Canvas(Modifier.fillMaxWidth().height(225.dp).semantics {
                contentDescription = "Wireframe. Selected ${item.shape.label}, object ${selected+1}. Combined mass center ${centroid.label()}."
            }) {
                val (low,high) = bounds
                val scale = .92 * min(size.width/(high.x-low.x),size.height/(high.y-low.y))
                fun pos(p: SpacePoint): Offset {
                    val q = p.project(azimuth.toDouble(),elevation.toDouble())
                    return this.center+Offset(((q.x-(high.x+low.x)/2)*scale).toFloat(),((q.y-(high.y+low.y)/2)*scale).toFloat())
                }
                if (axes) grid.forEach { drawLine(Mint.copy(.18f),pos(it[0]),pos(it[1]),1.dp.toPx()) }
                val origin = pos(SpacePoint(0.0,0.0,0.0))
                if (axes) {
                    drawLine(Apricot,origin,pos(SpacePoint(100.0,0.0,0.0)),2.dp.toPx())
                    drawLine(Mint,origin,pos(SpacePoint(0.0,100.0,0.0)),2.dp.toPx())
                }
                edges.forEachIndexed { i,body ->
                    val shift = if (i==selected) Offset(0f,fallOffset*scale.toFloat()) else Offset.Zero
                    for (line in body) for (k in 1..line.lastIndex)
                        drawLine(if (i==selected) Apricot else Mint,pos(line[k-1])+shift,pos(line[k])+shift,if (i==selected) 1.7.dp.toPx() else 1.1.dp.toPx())
                }
                if (item.lift>0) drawLine(Color.White,pos(item.center),pos(item.copy(lift=0).center),
                    1.5.dp.toPx(),pathEffect=PathEffect.dashPathEffect(floatArrayOf(6f,6f)))
                drawCircle(Ink,7.dp.toPx(),pos(centroid))
                drawCircle(Color.White,4.dp.toPx(),pos(centroid))
            }
            Text("${scene.totalKg.f(4)} kg  ·  ${item.shape.label} selected",color=Apricot)
            Text("White dot · combined center of mass\n${centroid.label()}")
            if (axes) Text("50 mm grid · +X orange · +Y green",color=Mint)
        }
    }
    Panel {
        Section("Viewpoint")
        SliderField("Orbit","°",azimuth,-180f..180f,1) { azimuth = it }
        SliderField("Elevation","°",elevation,0f..90f,1) { elevation = it }
        @OptIn(ExperimentalLayoutApi::class)
        FlowRow(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            TextButton({ azimuth=0f; elevation=90f }) { Text("Top view") }
            TextButton({ azimuth=0f; elevation=0f }) { Text("Front view") }
            TextButton({ azimuth=32f; elevation=31f }) { Text("Angled view") }
            FilterChip(axes,{ axes = !axes },label={ Text("Grid") })
        }
    }
    if (item.lift>0) Panel {
        Section("Isolated drop")
        Hint("Only the selected object falls. From rest at 9.81 m/s², ignoring air and other objects. Stops at the floor. Playback is six times slower than real time.")
        Metric("Time / impact","${(item.fallTime*time).f(3)} / ${item.fallTime.f(3)} s")
        Metric("Downward speed","${(9.81*item.fallTime*time).f(3)} m/s")
        Slider(time,{ run=false; time=it },Modifier.semantics { contentDescription="Drop timeline" })
        Button({ if(time==1f) time=0f; run=!run }) { Text(if(run) "Pause drop" else if(time==1f) "Replay drop" else "Play drop") }
        TextButton({ run=false; time=0f }) { Text("Reset drop") }
    }
}
