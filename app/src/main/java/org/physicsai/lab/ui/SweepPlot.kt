package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SweepPlot(sweep: Sweep) {
    var output by remember(sweep) { mutableStateOf(sweep.outputs.first()) }
    var index by remember(sweep) { mutableIntStateOf(sweep.points.lastIndex/2) }
    val dial = sweep.dial
    val points = sweep.points
    val values = remember(sweep,output) { sweep.values(output) }
    val present = values.filterNotNull()
    val min = present.min()
    val max = present.max()
    val selected = dial.display(points[index].input)
    val result = values[index]?.let { "${it.f(5)} ${output.second}" } ?: "Unavailable"
    Section("Choose a result")
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        sweep.outputs.forEach { key ->
            FilterChip(output==key,{ output=key },label={ Text(key.first) })
        }
    }
    Surface(Modifier.fillMaxWidth(),shape=RoundedCornerShape(20.dp),color=Ink,contentColor=Color.White) {
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(output.first,style=MaterialTheme.typography.titleMedium)
            Text("${min.f(5)} to ${max.f(5)} ${output.second}",color=Mint)
            Canvas(Modifier.fillMaxWidth().height(130.dp).semantics {
                contentDescription="${output.first} versus ${dial.label}. ${present.size} of ${points.size} results available. Use the slider to inspect each run."
            }) {
                val padding = 9.dp.toPx()
                val span = points.last().input-points.first().input
                for (i in points.indices) {
                    val x = padding+(size.width-2*padding)*((points[i].input-points.first().input)/span).toFloat()
                    drawLine(if (i==index) Apricot else Color.White.copy(.3f),Offset(x,0f),Offset(x,size.height),
                        if (i==index) 2.dp.toPx() else 1.dp.toPx())
                    val n = values[i] ?: continue
                    val fraction = if (max==min) .5f else ((n-min)/(max-min)).toFloat()
                    val center = Offset(x,size.height-padding-(size.height-2*padding)*fraction)
                    drawCircle(Mint,4.dp.toPx(),center)
                    if (i==index) drawCircle(Apricot,8.dp.toPx(),center,style=Stroke(2.dp.toPx()))
                }
            }
            Text("${dial.label} · ${dial.display(points.first().input)} to ${dial.display(points.last().input)}")
            Text("$selected → $result",color=Apricot,style=MaterialTheme.typography.titleMedium)
        }
    }
    Slider(index.toFloat(),{ index=it.roundToInt() },valueRange=0f..points.lastIndex.toFloat(),
        steps=points.size-2,modifier=Modifier.semantics {
            contentDescription="Inspect simulation"
            stateDescription="${dial.label} $selected. ${output.first} $result"
        })
}
