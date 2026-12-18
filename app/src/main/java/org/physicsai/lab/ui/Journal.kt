package org.physicsai.lab.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import org.physicsai.lab.data.Summary
import kotlin.math.roundToInt

@Composable
fun Journal(entries: List<Summary>, model: LabModel, startLearning: Boolean, note: () -> Unit) {
    var selected by rememberSaveable { mutableStateOf<Long?>(null) }
    var learning by rememberSaveable { mutableStateOf(startLearning) }
    if (learning) {
        BackHandler { learning = false }
        LearningLab(model,entries.size, { learning = false }) { selected = it; learning = false }
        return
    }
    var filter by rememberSaveable { mutableStateOf("") }
    var favorites by rememberSaveable { mutableStateOf(false) }
    val id = selected
    if (id != null) {
        BackHandler { selected = null }
        Detail(id, model, entries.firstOrNull { it.id==id }?.favorite) { selected = null }
        return
    }
    val results = remember(entries, filter, favorites) {
        val query = filter.trim()
        if (!favorites && query.isEmpty()) entries else entries.filter {
            (!favorites || it.favorite) && (it.title.contains(query, true) || it.category.contains(query, true))
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item {
            Header("On this device", "Journal")
            Spacer(Modifier.height(12.dp))
            Button(note, Modifier.fillMaxWidth()) { Text("New experiment") }
            OutlinedButton({ learning = true },Modifier.fillMaxWidth()) { Text("Learning lab") }
        }
        if (entries.isNotEmpty() || filter.isNotEmpty() || favorites) item {
            OutlinedTextField(filter, { filter = it }, Modifier.fillMaxWidth(),
                singleLine = true, label = { Text("Search titles or types") })
            FilterChip(favorites,{ favorites=!favorites },label={ Text("Favorites only") })
        }
        if (results.isEmpty()) item {
            Hint(when {
                filter.isNotBlank() -> "No matching experiments."
                favorites -> "Open an experiment and choose Add to favorites."
                else -> "Save a motion track, a simulation or a field note to start your journal."
            })
        }
        items(results, key = { it.id }) { row ->
            Surface(onClick = { selected = row.id }, shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (row.favorite) "Favorite · ${row.category}" else row.category,
                        color = MaterialTheme.colorScheme.primary)
                    Section(row.title)
                    Hint(stamp(row.createdMs))
                }
            }
        }
    }
}

@Composable
private fun Detail(id: Long, model: LabModel, favorite: Boolean?, close: () -> Unit) {
    var delete by remember { mutableStateOf(false) }
    var record by remember(id) { mutableStateOf<Record?>(null) }
    var failed by remember(id) { mutableStateOf(false) }
    val file = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) {
        if (it != null) model.export(id, it)
    }
    val csv = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/csv")) {
        if (it != null) model.export(id, it, csv = true)
    }
    LaunchedEffect(id) {
        try {
            record = model.read(id)
            failed = record == null
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    PageColumn {
        TextButton(close) { Text("Back to journal") }
        val entry = record
        if (entry == null) Hint(if (failed) "This record could not be read." else "Loading…")
        else {
            Header(entry.category, entry.title)
            Hint(stamp(entry.createdMs))
            if (favorite!=null) OutlinedButton({ model.favorite(id,!favorite) },Modifier.fillMaxWidth()
                .semantics { stateDescription=if (favorite) "Favorite" else "Not a favorite" }) {
                Text(if (favorite) "Remove from favorites" else "Add to favorites")
            }
            if (entry.cameraStudy==null) ResearchButton(entry)
            entry.cameraStudy?.let { study ->
                if (study.capture!=null) SpatialPanel(model,id,study) { record=entry.copy(schema=11,cameraStudy=it) }
                CameraReview(study)
            }
            if (entry.notes.isNotBlank()) Panel { Section("Notes"); Text(entry.notes) }
            entry.ruler?.let { Panel { RulerReading(it) } }
            entry.collision?.let { CollisionReview(it) }
            entry.mechanics?.let { MechanicsReplay(it) }
            entry.scene?.let {
                TwinView(it)
                Hint("To edit a copy, open Lab → Twins → Choose saved scene.")
                it.bodies.forEachIndexed { i,b ->
                    Panel {
                        Section("${i+1} · ${b.shape.label}")
                        b.parent?.let { Metric("Parent","Object ${it+1}") }
                        Metric("Width × depth × height","${b.width} × ${b.span} × ${b.tall} mm")
                        Metric("Position and turn","${b.x}, ${b.y}, ${b.lift} mm · ${b.turn}°")
                        Metric(if (b.grams==null) "${b.material.label} estimate" else "Manual mass","${b.massKg.f(5)} kg")
                    }
                }
            }
            if (entry.importedStudy) ImportNotice()
            entry.study?.let { StudyReport(it) }
            entry.shot?.let { shot ->
                Panel {
                    Section("Saved simulation")
                    Metric("Speed", "${shot.speed.f()} m/s")
                    Metric("Angle", "${shot.degrees.f()}°")
                    Metric("Height", "${shot.height.f()} m")
                    Metric("Gravity", "${shot.gravity.f()} m/s²")
                    Metric("Range", "${shot.range.f()} m")
                    Hint(shot.model)
                }
                if (shot.model == Launch.MODEL) {
                    Section("Simulation replay")
                    ShotPlayer(Launch(shot.speed, shot.degrees, shot.height, shot.gravity))
                }
            }
            entry.track?.let { track -> TrackReview(track, model) }
            entry.gap?.let { GapReplay(it) }
            entry.dice?.let { trial ->
                DiceReview(model, id, trial) { record = entry.copy(dice = it) }
            }
        }
        if (entry!=null) {
            if ((entry.cameraStudy?.capture?.frames?.size ?: 0)<=240) ProtectedButton(entry)
            else Hint("Long 3D tracks exceed the supported frame count for encrypted copies. Keep JSON and CSV private.")
            Hint("Standard JSON and CSV files are unencrypted. The selected provider may sync them online.")
            OutlinedButton({ file.launch("physicsai-$id.json") }, Modifier.fillMaxWidth()) { Text("Export JSON") }
        }
        if (entry?.cameraStudy?.capture!=null) OutlinedButton({ csv.launch("physicsai-pose-$id.csv") },
            Modifier.fillMaxWidth()) { Text("Export 3D motion CSV") }
        if (entry?.study != null) OutlinedButton({ csv.launch("physicsai-study-$id.csv") },
            Modifier.fillMaxWidth()) { Text("Export study CSV") }
        if (entry?.mechanics != null) OutlinedButton({ csv.launch("physicsai-mechanics-$id.csv") },
            Modifier.fillMaxWidth()) { Text("Export mechanics CSV") }
        if (entry?.track != null) OutlinedButton({ csv.launch("physicsai-track-$id.csv") },
            Modifier.fillMaxWidth()) { Text("Export positions CSV") }
        if (entry?.dice != null) OutlinedButton({ csv.launch("physicsai-dice-$id.csv") },
            Modifier.fillMaxWidth()) { Text("Export dice CSV") }
        if (entry?.collision?.config?.supported == true) {
            OutlinedButton({ csv.launch("physicsai-disks-$id.csv") }, Modifier.fillMaxWidth()) {
                Text("Export simulation CSV")
            }
            Hint("Recalculates the saved model at every output step. Includes all disk states, energy and impact counts.")
        }
        if (entry?.gap?.input?.model == Occlusion.MODEL) {
            OutlinedButton({ csv.launch("physicsai-gap-$id.csv") }, Modifier.fillMaxWidth()) {
                Text("Export possible paths CSV")
            }
            Hint("Recomputes the original alternatives before any return. Withheld locations stay blank.")
        }
        TextButton({ delete = true }) { Text("Delete entry", color = MaterialTheme.colorScheme.error) }
    }
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Delete this entry?") },
        text = { Text("This permanently removes the local entry. Any exported copies stay in place.") },
        confirmButton = { TextButton({ model.delete(id, close) }) { Text("Delete") } },
        dismissButton = { TextButton({ delete = false }) { Text("Cancel") } })
}

@Composable
fun TrackReview(track: Track, model: LabModel) {
    val samples = track.samples
    var index by rememberSaveable { mutableIntStateOf(samples.lastIndex) }
    var playing by remember { mutableStateOf(false) }
    val point = samples[index]
    Panel {
        Section("Recorded path")
        Hint("${track.camera} camera · ${track.widthPx} × ${track.heightPx} preview px")
        Canvas(Modifier.fillMaxWidth().height(200.dp).background(Ink, RoundedCornerShape(12.dp))
            .semantics { contentDescription = "Recorded path. Use the timeline for sample coordinates." }) {
            val scale = minOf(size.width / track.widthPx, size.height / track.heightPx)
            fun map(p: Point) = Offset(
                (size.width / 2 + (p.x - track.widthPx / 2.0) * scale).toFloat(),
                (size.height / 2 + (p.y - track.heightPx / 2.0) * scale).toFloat())
            for (i in 1..samples.lastIndex) drawLine(
                if (i <= index) Mint else Mint.copy(alpha = .35f),
                map(samples[i - 1].position), map(samples[i].position), 2.dp.toPx())
            drawCircle(Apricot, 5.dp.toPx(), map(point.position))
            track.marks.getOrNull(index)?.let {
                drawLine(Apricot, map(point.position), map(it.position), 2.dp.toPx())
                drawCircle(Apricot, 4.dp.toPx(), map(it.position))
            }
        }
        if (samples.size > 1) Slider(index.toFloat(), { playing = false; index = it.roundToInt() },
            valueRange = 0f..samples.lastIndex.toFloat(),
            modifier = Modifier.semantics { contentDescription = "Sample timeline" })
        if (samples.size > 1) TrackPlayback(samples, index, playing, { index = it }, { playing = it })
        if (track.frames.isNotEmpty()) FrameInspector(track, index) { playing = false; index = it }
        Metric("Sample", "${index + 1} / ${samples.size}")
        Metric("Elapsed", "${((point.ns - samples.first().ns) * 1e-9).f(3)} s")
        Metric("Position", "${point.position.x.f(1)}, ${point.position.y.f(1)} px")
        track.marks.getOrNull(index)?.let {
            Metric("Marker heading", "${Math.toDegrees(markerAngle(point.position,it.position)).f(1)}°")
            Metric("Marker span", "${point.position.distance(it.position).f(1)} px")
            Hint("From the image right, counterclockwise. The second marker gives direction only in the camera plane.")
        }
        if (index > 0) Metric("Correlation", point.correlation.f(3))
        point.quality?.let { quality ->
            Metric("Patch brightness","${quality.meanY.f(1)} / 255")
            Metric("Very dark or bright pixels","${(quality.extremeFraction*100).f(1)}%")
            Metric("Edge strength",quality.gradientRms.f(1))
            track.samples.first().quality?.let { quality.warning(it) }?.let { Hint(it) }
        }
        if (track.phoneSync || track.gyroSync) PhoneReading(point, track.phoneSync, track.gyroSync)
        Hint(track.termination)
        track.calibration?.let { Metric("Reference", "${it.metres.f(3)} m / ${it.pixels.f(1)} px") }
        Section("At end of track")
        track.forecast?.let { Prediction(it, track.calibration) } ?: Hint("No forecast saved.")
        Hint("${track.tracker} · ${track.model}")
    }
    var explore by rememberSaveable { mutableStateOf(false) }
    if (track.searchEnabled) {
        Hint(if (track.returnCandidate == null) "Return search enabled. No candidate recorded."
            else "A possible return was saved separately. Use the last sample and open Hidden motion to compare it.")
    }
    OutlinedButton({ playing = false; explore = !explore }, Modifier.fillMaxWidth()) {
        Text(if (explore) "Close hidden motion" else "Explore hidden motion")
    }
    if (explore) TrackGap(model, track, index)
    if (samples.size > 1) MotionReview(track, index)
}
