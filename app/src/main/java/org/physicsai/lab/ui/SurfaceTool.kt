package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import org.physicsai.lab.LabModel

/** Only lives for this preview. Retain no registration across interruptions. */
@Stable
internal class SurfaceTool {
    var width by mutableStateOf("")
    var depth by mutableStateOf("")
    private var marking by mutableStateOf(false)
    private var corners by mutableStateOf(listOf<Point>())
    private var ends by mutableStateOf(listOf<Point>())
    private var warning by mutableStateOf<String?>(null)
    private var plane by mutableStateOf<PlaneMap?>(null)
    private val layers = Overlays().apply { this[Layer.GRID]=this[Layer.GRID].copy(on=true) }
    private val grid by derivedStateOf { plane?.grid().orEmpty() }
    private val outlines by derivedStateOf { layers.scene?.let { plane?.outlines(it) }.orEmpty() }
    private val mass by derivedStateOf { layers.scene?.center?.let { plane?.pixel(Point(it.x,it.y)) } }
    private val order = listOf("top left","top right","bottom right","bottom left")
    val prompt get() = when {
        !marking -> "Enter the rectangle dimensions."
        plane==null -> "Tap ${order[corners.size]} · ${corners.size+1} of 4"
        ends.isEmpty() -> "Tap a start point inside the grid."
        ends.size==1 -> "Tap an end point inside the grid."
        else -> "Surface length estimate"
    }

    fun invalidate(message: String? = null) {
        corners=emptyList()
        ends=emptyList()
        warning=message
        plane=null
        marking=false
        layers.scene=null
    }

    fun select(p: Point) {
        if (!marking) return
        warning=null
        val map = plane
        if (map==null) {
            if (corners.size<3) corners=corners+p
            else {
                val fit = PlaneMap.fit(width.toInt(),depth.toInt(),corners+p)
                if (fit==null) warning="Use a larger, less tilted rectangle. Check the corner order and retry the last tap."
                else {
                    corners=corners+p
                    plane=fit
                }
            }
        } else if (ends.size<2) {
            if (map.surface(p)==null) warning="Choose a point inside the rectangle."
            else if (ends.isNotEmpty() && ends.first().distance(p)<8) warning="Choose points at least 8 preview pixels apart."
            else ends=ends+p
        }
    }

    fun draw(scope: DrawScope) = with(scope) {
        drawSurface(layers,grid,outlines,mass)
        for ((i,p) in corners.withIndex()) {
            if (i>0) drawLine(Apricot,corners[i-1].offset(),p.offset(),2.dp.toPx())
            drawCircle(Ink,7.dp.toPx(),p.offset())
            drawCircle(Apricot,5.dp.toPx(),p.offset())
        }
        if (plane!=null) drawLine(Apricot,corners.last().offset(),corners.first().offset(),2.dp.toPx())
        if (ends.size==2) {
            drawLine(Color.Black,ends[0].offset(),ends[1].offset(),6.dp.toPx())
            drawLine(Mint,ends[0].offset(),ends[1].offset(),3.dp.toPx())
        }
        ends.forEach { drawCircle(Mint,5.dp.toPx(),it.offset()) }
    }

    @Composable
    fun Controls(model: LabModel, enabled: Boolean, close: () -> Unit) {
        val map = plane
        Panel {
            Column(Modifier.semantics { liveRegion=LiveRegionMode.Polite }) {
                Section(if (enabled) prompt else "Waiting for the camera")
                warning?.let { Hint(it) }
                if (map!=null && ends.size==2) {
                    val a = requireNotNull(map.surface(ends.first()))
                    val b = requireNotNull(map.surface(ends.last()))
                    Metric("Estimated length","${a.distance(b).f(1)} mm")
                    Metric("Δx, Δy","${(b.x-a.x).f(1)}, ${(b.y-a.y).f(1)} mm")
                }
            }
            if (!marking) {
                Hint("Place a known flat rectangle in view. Enter each side in mm, from 10 to 10,000. Hold the camera still throughout.")
                OutlinedTextField(width,{ width=it },
                    label={ Text("Width across (mm)") },singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                OutlinedTextField(depth,{ depth=it },
                    label={ Text("Depth down (mm)") },singleLine=true,
                    keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Number))
                Button({ marking=true; warning=null },enabled=enabled && width.toIntOrNull() in 10..10000 &&
                    depth.toIntOrNull() in 10..10000) { Text("Mark four corners") }
            } else if (map==null) {
                Hint("Work clockwise from the top left. Keep the rectangle and phone still.")
                if (corners.isNotEmpty()) TextButton({ corners=corners.dropLast(1); warning=null }) { Text("Undo last corner") }
            } else {
                if (ends.isNotEmpty()) TextButton({ ends=emptyList(); warning=null }) { Text("Clear endpoints") }
                Hint("Grid spacing ${(map.width*.1).f(1)} × ${(map.depth*.1).f(1)} mm. Valid only on this plane. Camera movement, lens distortion and tap errors can change the estimate.")
                if (layers.scene!=null && outlines.isEmpty()) Hint("No scene edges fall inside this rectangle.")
                if (layers.scene!=null && mass==null) Hint("The mass center is outside this rectangle.")
            }
            if (marking) TextButton({ invalidate() }) { Text("Reset rectangle") }
            Hint("This fixed view has no depth or camera motion tracking. Closing clears the measurements.")
            OutlinedButton(close) { Text("Exit surface view") }
        }
        if (map!=null) OverlayPanel(model,layers,calibrated=true,angled=true)
    }
}
