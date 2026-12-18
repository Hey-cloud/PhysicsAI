package org.physicsai.lab.ui

import android.content.ContentResolver
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.roundToInt

@Composable
internal fun ScenePicker(model: LabModel, choose: (TwinScene)->Unit) {
    val history by model.history.collectAsStateWithLifecycle()
    val saved = remember(history) { history.filter { it.category=="Digital twin" } }
    var open by remember { mutableStateOf(false) }
    var problem by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    var loading by remember { mutableStateOf(false) }
    if (saved.isEmpty()) Hint("Save a scene in Lab → Twins to reuse it here.")
    else OutlinedButton({ open = true },Modifier.fillMaxWidth(),enabled=!loading) { Text("Choose saved scene") }
    if (loading) LinearProgressIndicator()
    if (problem) Hint("Unable to read the scene. Reopen Journal and check that it still exists.")
    if (open) AlertDialog(onDismissRequest={ open=false },title={ Text("Saved scenes") },text={
        LazyColumn(Modifier.heightIn(max=340.dp)) {
            items(saved,key={it.id}) { item ->
                TextButton({
                    open=false
                    problem=false
                    loading=true
                    scope.launch {
                        try { choose(requireNotNull(model.read(item.id)?.scene)) }
                        catch(e: CancellationException) { throw e }
                        catch(_: Exception) { problem=true }
                        finally { loading=false }
                    }
                }) { Text("${item.title} · ${stamp(item.createdMs)}") }
            }
        }
    },confirmButton={ TextButton({ open=false }) { Text("Cancel") } })
}

private val sceneSaver = Saver<TwinScene,String>(
    save={ it.encode() },restore={ TwinScene.decode(it) }
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TwinEditor(model: LabModel) {
    var scene by rememberSaveable(stateSaver=sceneSaver) { mutableStateOf(TwinScene(listOf(TwinBody()))) }
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val i = selected.coerceIn(scene.bodies.indices)
    val body = scene.bodies[i]
    var save by rememberSaveable { mutableStateOf(false) }
    var remove by rememberSaveable { mutableStateOf(false) }
    var incoming by remember { mutableStateOf<TwinScene?>(null) }
    var failed by remember { mutableStateOf(false) }
    var importing by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val resolver = LocalContext.current.contentResolver
    val file = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            importing=true
            failed=false
            scope.launch {
                try {
                    incoming = withContext(Dispatchers.IO) {
                        require(uri.scheme==ContentResolver.SCHEME_CONTENT)
                        val context = currentCoroutineContext()
                        requireNotNull(resolver.openInputStream(uri)).use { TwinScene.read(it) { context.ensureActive() } }
                    }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { failed=true }
                finally { importing=false }
            }
        }
    }
    fun append(b: TwinBody) {
        scene=scene.append(b)
        selected=scene.bodies.lastIndex
    }
    PageColumn {
        Header("Scene editor","Digital twins")
        Hint("Build a scene in millimetres. Orange marks the selected solid. Use the first scale mark in Live as the origin for a plan overlay.")
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            scene.bodies.forEachIndexed { index,b ->
                FilterChip(index==i,{ selected=index },label={ Text("${index+1} · ${b.shape.label}") })
            }
        }
        TwinView(scene,i)
        Panel {
            Section("Object ${i+1}")
            BodyEditor(body) { scene=scene.replace(i,it) }
        }
        Panel {
            Section("Scene tools")
            Hint("Mass estimates assume uniform material. Overlapping solids count separately. No contact resolution or stability check.")
            if (scene.bodies.size<6) {
                Button({ append(TwinBody(x=if (body.x<=300) body.x+180 else body.x-180)) },Modifier.fillMaxWidth()) { Text("Add box") }
                OutlinedButton({ append(body.copy(x=if (body.x<=300) body.x+180 else body.x-180)) },Modifier.fillMaxWidth()) { Text("Duplicate object") }
            } else Hint("This scene has reached its six object limit.")
            if (scene.bodies.size>1) TextButton({ remove=true }) { Text("Remove selected object") }
            Button({ save=true },Modifier.fillMaxWidth()) { Text("Save scene") }
            ScenePicker(model) { incoming=it }
            OutlinedButton({ file.launch(arrayOf("application/json","text/plain")) },Modifier.fillMaxWidth(),enabled=!importing) {
                Text("Import scene JSON")
            }
            if (importing) LinearProgressIndicator()
            if (failed) Hint("Choose a PhysicsAI scene JSON file up to 512 KiB. Your edits are unchanged.")
            Hint("Opening a template only changes this draft. Save to create a separate journal entry.")
        }
    }
    incoming?.let { candidate ->
        AlertDialog(onDismissRequest={ incoming=null },title={ Text("Replace this draft?") },
            text={ Text("The scene has ${candidate.bodies.size} objects and mass ${candidate.totalKg.f(4)} kg. Current unsaved changes will be lost.") },
            confirmButton={ TextButton({ selected=0; scene=candidate; incoming=null }) { Text("Load scene") } },
            dismissButton={ TextButton({ incoming=null }) { Text("Cancel") } })
    }
    if (remove) AlertDialog(onDismissRequest={remove=false},title={Text("Remove object ${i+1}?")},
        confirmButton={ TextButton({ scene=scene.remove(i); selected=0; remove=false }) { Text("Remove") } },
        dismissButton={ TextButton({ remove=false }) { Text("Cancel") } })
    if (save) SaveDialog(model,"Save scene","Scene · ${scene.bodies.size} objects",{save=false}) { title,notes ->
        Record(title,notes,System.currentTimeMillis(),scene=scene)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BodyEditor(b: TwinBody,edit: (TwinBody)->Unit) {
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        Solid.entries.forEach { s -> FilterChip(s==b.shape,{ edit(b.copy(shape=s)) },label={ Text(s.label) }) }
    }
    fun move(value: Int) = value.coerceIn(-500,500)
    @Composable
    fun dimension(name: String, n: Int, update: (Int)->TwinBody) {
        SliderField(name,"mm",n.toFloat(),20f..600f,1) { edit(update(it.roundToInt())) }
    }
    dimension(if(b.shape.round) "Diameter" else "Width",b.width) { b.copy(width=it) }
    if (!b.shape.round && b.shape!=Solid.CUBE) dimension("Depth",b.depth) { b.copy(depth=it) }
    if (b.shape!=Solid.BALL && b.shape!=Solid.CUBE) {
        dimension(if (b.shape==Solid.CAPSULE) "Straight section" else "Height",b.height) { b.copy(height=it) }
    }
    if (b.shape==Solid.TRAY) {
        Hint("Open tray with a 4 mm base and walls.")
        Metric("Inside capacity","${(b.cavity/1000).f(1)} mL")
    }
    Metric("Overall height","${b.tall} mm")
    Metric("Solid volume","${(b.solidVolume/1000).f(1)} cm³")
    SliderField("X position","mm",b.x.toFloat(),-500f..500f,1) { edit(b.copy(x=move(it.roundToInt()))) }
    SliderField("Y position","mm",b.y.toFloat(),-500f..500f,1) { edit(b.copy(y=move(it.roundToInt()))) }
    SliderField("Base above floor","mm",b.lift.toFloat(),0f..600f,1) { edit(b.copy(lift=it.roundToInt())) }
    if (!b.shape.round) SliderField("Turn","°",b.turn.toFloat(),-180f..180f,1) { edit(b.copy(turn=it.roundToInt())) }
    Section("Mass model")
    FilterChip(b.grams!=null,{ edit(b.copy(grams=if (b.grams==null) (b.massKg*1000).roundToInt().coerceIn(1,20000) else null)) },
        label={ Text("Manual mass") })
    if (b.grams==null) {
        FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
            MaterialPreset.entries.forEach { m -> FilterChip(m==b.material,{ edit(b.copy(material=m)) },label={ Text(m.label) }) }
        }
        Hint("Assumed density ${b.material.density.f(0)} kg/m³. These are illustrative presets. Weigh the object for a better mass input.")
    } else {
        SliderField("Entered mass","g",requireNotNull(b.grams).toFloat(),1f..20000f,1) { edit(b.copy(grams=it.roundToInt())) }
        Hint("Changing shape keeps this manual mass. The mass distribution is still assumed uniform.")
    }
    Metric(if (b.grams==null) "Estimated mass" else "Manual value","${b.massKg.f(5)} kg")
}
