package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.physicsai.core.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AssemblyPanel(scene: TwinScene, index: Int, edit: (TwinScene)->Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    val body = scene.bodies[index]
    val branch = scene.branch(index)
    Panel {
        TextButton({ open=!open }) { Text(if (open) "Close group tools" else "Group objects") }
        val parent = body.parent
        Metric("Object ${index+1}",if (parent==null) "Top level" else "Under object ${parent+1}")
        if (open) {
            Hint("Select a child and link it to an earlier object. Then select the parent to move the whole group. Individual controls and drop tests still affect one object.")
            for ((i,b) in scene.bodies.withIndex()) {
                val prefix = b.parent?.let { "Under ${it+1}" } ?: "Top level"
                Metric("Object ${i+1} · ${b.shape.label}",prefix)
            }
            if (index>0) {
                Section("Parent of object ${index+1}")
                FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                    FilterChip(parent==null,{ edit(scene.replace(index,body.copy(parent=null))) },label={Text("None")})
                    for (i in 0 until index) FilterChip(parent==i,{
                        edit(scene.replace(index,body.copy(parent=i)))
                    },label={Text("Link to ${i+1}")})
                }
            }
            Metric("Move together",branch.joinToString { (it+1).toString() })
            var dx by rememberSaveable(index) { mutableStateOf("0") }
            var dy by rememberSaveable(index) { mutableStateOf("0") }
            var dz by rememberSaveable(index) { mutableStateOf("0") }
            var turn by rememberSaveable(index) { mutableIntStateOf(0) }
            @Composable
            fun axis(label: String, value: String, change: (String)->Unit) {
                OutlinedTextField(value,{ if (it.length<=8) change(it) },Modifier.fillMaxWidth(),
                    label={Text("Shift $label (mm)")},singleLine=true,keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Ascii))
            }
            axis("X",dx) { dx=it }
            axis("Y",dy) { dy=it }
            axis("Z",dz) { dz=it }
            Hint("Turn around object ${index+1} as seen from above. Positive is counterclockwise.")
            FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
                for (steps in listOf(0,1,2,-1)) FilterChip(turn==steps,{ turn=steps },label={ Text("${steps*90}°") })
            }
            val move = scene.moveBranch(index,dx.toIntOrNull() ?: Int.MAX_VALUE,
                dy.toIntOrNull() ?: Int.MAX_VALUE,dz.toIntOrNull() ?: Int.MAX_VALUE,turn)
            if (move==null) Hint("Use whole mm. All centers must stay within ±500 mm in X and Y, with bases 0 to 600 mm high.")
            Button({
                edit(requireNotNull(move))
                dx="0"; dy="0"; dz="0"; turn=0
            },enabled=move!=null && move!=scene) { Text("Apply group move") }
        }
    }
}
