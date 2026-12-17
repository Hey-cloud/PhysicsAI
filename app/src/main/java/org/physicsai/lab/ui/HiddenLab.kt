package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.roundToInt

@Composable
fun HiddenLab(model: LabModel) {
    var example by rememberSaveable { mutableIntStateOf(1) }
    PageColumn {
        Header("Synthetic experiment · 2D", "Hidden motion")
        Hint("A point disappears after moving right. Explore where it could go. Reveal a later position to test the alternatives.")
        GapEditor(model, false) { ms -> GapExperiments.synthetic(GapExperiments.Example.entries[example], ms) }
        RotationPanel()
        Panel {
            Section("Synthetic return")
            Hint("Change the hidden motion. Every example starts with the same visible path. Only the later position changes.")
            listOf("Straight", "Turn", "Slow down", "Unexpected").chunked(2).forEachIndexed { row, titles ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    titles.forEachIndexed { col, name ->
                        val i = row * 2 + col
                        FilterChip(example == i, { example = i }, label = { Text(name) })
                    }
                }
            }
            Hint("To analyze your own observations, open a motion track, choose a sample on the timeline and tap Explore hidden motion.")
        }
    }
}

@Composable
fun TrackGap(model: LabModel, track: Track, index: Int) {
    Section("Hidden motion · retrospective")
    val candidate = index == track.samples.lastIndex && track.returnCandidate != null
    Hint(if (candidate) "Compare the separate camera candidate to paths from the last measured sample. A similar patch may belong to another object."
        else "Only positions through sample ${index + 1} enter the estimate. Choose an earlier sample above to withhold the rest of the path. Later tracker positions are not independent ground truth.")
    GapEditor(model, candidate) { ms -> GapExperiments.recorded(track, index, ms) }
}

@Composable
private fun GapEditor(model: LabModel, fixedReturn: Boolean, make: (Int) -> GapExperiment) {
    var tenths by rememberSaveable { mutableIntStateOf(6) }
    var sigma by rememberSaveable { mutableIntStateOf(3) }
    var count by rememberSaveable { mutableIntStateOf(400) }
    var seed by rememberSaveable { mutableIntStateOf(42) }
    var walls by rememberSaveable { mutableStateOf(false) }
    val raw = make(tenths * 100)
    val experiment = raw.copy(input = raw.input.copy(seed = seed, sigmaPx = sigma.toDouble(), count = count, walls = walls))
    // A different withheld point must never change or rebuild the prior.
    key(experiment.input) {
        GapRun(experiment, model, null)
    }
    Panel {
        Section("Model assumptions")
        if (!fixedReturn) {
            SliderField("Hidden time", "s", tenths / 10f, .1f..1.5f, 10) { tenths = (it * 10).roundToInt() }
            if (raw.input.source == EvidenceSource.TRACK)
                Hint("A sample within 50 ms sets the exact interval. Otherwise there is no return to compare.")
        } else Metric("Camera gap", "${raw.input.seconds.f(3)} s")
        SliderField("Position noise", "px", sigma.toFloat(), 1f..12f, 1) { sigma = it.roundToInt() }
        Hint("Assumed standard deviation per axis. A larger scatter in the visible path can raise it.")
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Reflect at edges", Modifier.weight(1f))
            Switch(walls, { walls = it }, Modifier.semantics { contentDescription = "Reflect at edges" })
        }
        Hint(if (walls) "Assumes perfect wall reflections at all four preview edges. Use only for an aligned rectangular boundary."
            else "The point can leave the view. No invisible wall is assumed.")
        Section("Particle count")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (n in listOf(200, 400, 800)) FilterChip(n == count, { count = n }, label = { Text(n.toString()) })
        }
        Metric("Random seed", seed.toString())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ seed = if (seed == 9999) 1 else seed + 1 }) { Text("New sample") }
            TextButton({ seed = 42; count = 400; sigma = 3; walls = false; tenths = 6 }) { Text("Defaults") }
        }
        Hint("More particles reduce sampling noise and cost more computation. Changing any input resets the reveal.")
    }
}

@Composable
fun GapReplay(saved: GapStudy) {
    Section("Hidden motion replay")
    val input = saved.input
    Panel {
        Section("Saved analysis")
        Metric("Source", when (input.source) {
            EvidenceSource.SYNTHETIC -> "Synthetic"
            EvidenceSource.TRACK -> "Recorded track"
            EvidenceSource.SEARCH -> "Camera candidate"
        })
        Metric("Gap", "${input.seconds.f(3)} s")
        Metric("Particles / seed", "${input.count} / ${input.seed}")
        Metric("Noise / walls", "${input.sigmaPx.f(1)} px / ${if (input.walls) "yes" else "no"}")
        Metric("Original 90% radius", "${saved.summary.radius90.f(1)} px")
        saved.summary.reason?.let { Hint(it) }
        Hint(input.model)
    }
    if (input.model == Occlusion.MODEL && saved.sequenceModel == Occlusion.SEQUENCE)
        GapRun(GapExperiment(input, saved.returned, saved.followUps), null, saved)
    else Hint("The saved model is unavailable for replay.")
}

@Composable
private fun GapRun(experiment: GapExperiment, model: LabModel?, saved: GapStudy?) {
    val input = experiment.input
    var reveal by rememberSaveable(experiment.heldOut) { mutableStateOf(saved?.returned != null) }
    var save by rememberSaveable { mutableStateOf(false) }
    val result by produceState<GapResult?>(null, input) {
        value = withContext(Dispatchers.Default) {
            val context = currentCoroutineContext()
            Occlusion.predict(input) { context.ensureActive() }
        }
    }
    when (val prior = result) {
        null -> LinearProgressIndicator(Modifier.fillMaxWidth())
        is GapResult.Unavailable -> Panel {
            Section("Estimate withheld")
            Hint(prior.reason)
            Hint("Try a later sample in a longer, steady track. No missing points are filled in.")
        }
        is GapResult.Prediction -> {
            val returned = experiment.heldOut.takeIf { reveal }
            var more by rememberSaveable(experiment, reveal) { mutableIntStateOf(if (saved != null && reveal) experiment.followUps.size else 0) }
            val follow = experiment.followUps.take(more).takeIf { reveal }.orEmpty()
            val update = key(returned) {
                val state by produceState<Update?>(null, returned) {
                    if (returned != null) value = withContext(Dispatchers.Default) { Occlusion.update(prior, returned) }
                }
                state
            }
            GapPlayer(prior, returned, update)
            if (experiment.heldOut != null) {
                Button({ reveal = !reveal }, Modifier.fillMaxWidth()) {
                    Text(when {
                        reveal -> "Hide return"
                        input.source == EvidenceSource.SEARCH -> "Compare camera candidate"
                        else -> "Reveal return"
                    })
                }
            } else Hint(if (saved != null) "Saved before a return was included." else "No later position at this time. Showing possible paths only.")
            if (returned != null) {
                if (update == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else ReturnPanel(prior, returned, update)
            }
            if (returned != null && update != null && update.issue == null && experiment.followUps.isNotEmpty()) {
                val steps = key(follow) {
                    val state by produceState<List<ReturnStep>?>(null, follow) {
                        value = withContext(Dispatchers.Default) {
                            val context = currentCoroutineContext()
                            Occlusion.sequence(prior, listOf(returned) + follow) { context.ensureActive() }
                        }
                    }
                    state
                }
                Panel {
                    Section("Sequential returns")
                    Hint("Each new point updates only the surviving paths. A rejected point stops the sequence. Weights assume the same motion families continue.")
                    if (steps == null) LinearProgressIndicator(Modifier.fillMaxWidth())
                    else {
                        steps.forEachIndexed { i, step ->
                            Section("Return ${i+1} · +${step.forecast.seconds.f(3)} s")
                            Metric("Before return · radius", "${step.forecast.radius90.f(1)} px")
                            step.update.issue?.let { Hint(it) }
                            step.update.weights?.let { w ->
                                Text(w.mapIndexed { k, v -> "${modeNames[k]} ${(v * 100).f(1)}%" }.joinToString("   "))
                            }
                        }
                        if (more < experiment.followUps.size && steps.last().update.issue == null)
                            Button({ more++ }) { Text("Reveal next point") }
                        if (more > 0) TextButton({ more = 0 }) { Text("Return to first point") }
                    }
                }
            }
            if (returned == null || update != null) {
                val study = prior.study(returned, update).copy(followUps = follow)
                if (saved != null && saved.returned == returned && study.summary != saved.summary) {
                    Hint("This calculation differs from the stored result. The original summary remains in the record.")
                }
                if (model != null) {
                    OutlinedButton({ save = true }, Modifier.fillMaxWidth()) { Text("Save analysis") }
                    if (save) SaveDialog(model, "Save analysis", "Hidden motion study", { save = false }) { title, notes ->
                        Record(title, notes, System.currentTimeMillis(), gap = study)
                    }
                    Hint("Saves the visible point history, settings and result. A revealed return is included only while shown. No images or phone readings are copied.")
                }
            }
            Panel {
                Section("Reading the cloud")
                Metric("Visible points", input.visible.size.toString())
                Metric("Effective noise", "${prior.noise.f(2)} px")
                Hint("Each motion starts with 25% model weight by design. The alternatives are illustrative and incomplete. A dot is one simulated position. Model weights are conditional on these assumptions.")
                Hint("A straight fit supplies initial velocity. The model allows coasting, slowing and two turns with random disturbances. It cannot determine hidden orientation or verify identity.")
                Hint(input.model)
            }
        }
    }
}

@Composable
private fun ReturnPanel(prior: GapResult.Prediction, returned: Observation, update: Update) {
    Panel {
        Section(when (prior.input.source) {
            EvidenceSource.SEARCH -> "Unverified camera candidate"
            EvidenceSource.TRACK -> "Withheld track sample"
            EvidenceSource.SYNTHETIC -> "Synthetic return"
        })
        Metric("Return x, y", "${returned.position.x.f(1)}, ${returned.position.y.f(1)} px")
        if (prior.input.source == EvidenceSource.SEARCH) Metric("Patch similarity", returned.correlation.f(3))
        if (prior.end.reason == null) Metric("Prior center error", "${returned.position.distance(prior.end.center).f(1)} px")
        update.effectiveCount?.let { Metric("Effective particles", it.f(1)) }
        if (update.issue != null) {
            Section("Association withheld")
            Hint(requireNotNull(update.issue))
        } else {
            Section("Updated model weights")
            update.weights?.forEachIndexed { i, mass ->
                Metric(modeNames[i], "${(mass * 100).f(1)}%")
                LinearProgressIndicator(progress = { mass.toFloat().coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth())
            }
            update.continuation?.let { c ->
                Section("After the return · +0.25 s")
                if (c.reason != null) Hint(requireNotNull(c.reason))
                else Metric("Estimated x, y", "${c.center.x.f(1)}, ${c.center.y.f(1)} px")
                Metric("90% sample radius", "${c.radius90.f(1)} px")
            }
            Hint("The update uses this return once. It cannot serve as independent confirmation of the inferred path.")
        }
    }
}
