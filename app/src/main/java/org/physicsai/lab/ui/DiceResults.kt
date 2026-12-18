package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.*

@Composable
internal fun Pips(face: Int, color: Color) {
    Canvas(Modifier.size(28.dp).semantics { contentDescription = "Die $face" }) {
        val r = size.minDimension * .087f
        fun pip(x: Int, y: Int) = drawCircle(color,r, center + Offset(x*size.width*.33f,y*size.height*.33f))
        if (face % 2 == 1) pip(0,0)
        if (face >= 2) { pip(-1,-1); pip(1,1) }
        if (face >= 4) { pip(-1,1); pip(1,-1) }
        if (face == 6) { pip(-1,0); pip(1,0) }
    }
}

@Composable
fun DicePreview(model: LabModel, c: DiceConfig, id: Long?, cancel: () -> Unit, saved: (Long) -> Unit) {
    val busy by model.saving.collectAsStateWithLifecycle()
    var acknowledged by rememberSaveable { mutableStateOf(false) }
    var studyId by rememberSaveable { mutableStateOf<Long?>(null) }
    var light by rememberSaveable { mutableStateOf(Lighting.UNKNOWN) }
    var failed by remember { mutableStateOf(false) }
    var progress by remember(c) { mutableFloatStateOf(0f) }
    val forecast by produceState<DiceForecast?>(null,c) {
        try {
            value = withContext(Dispatchers.Default) {
                val context = currentCoroutineContext()
                val source = id?.let { DiceObservation.from(requireNotNull(model.read(it)?.track)) }
                DiceSimulation.run(c,progress={ progress=it }) { context.ensureActive() }
                    .copy(generatedMs=System.currentTimeMillis(),observation=source)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { failed = true }
    }
    val value = forecast
    if (failed) Hint("Simulation failed. Review the cup geometry and motion settings.")
    else if (value == null) {
        Section("Simulating ${c.count} trajectories")
        LinearProgressIndicator(progress={ progress },modifier=Modifier.fillMaxWidth())
        OutlinedButton(cancel) { Text("Cancel simulation") }
    } else {
        Section(if (id == null) "Practice forecast" else "Cup track forecast")
        Distribution(value)
        val selected = studyId
        val original = value
        val option = key(selected) {
            val current by produceState<Pair<TrialComparison?,String?>?>(null,selected) {
                if (selected != null) {
                    this.value = try {
                        val savedStudy = model.read(selected) ?: error("Study missing")
                        withContext(Dispatchers.Default) { savedStudy.proposeComparison(original) to null }
                    } catch (e: CancellationException) { throw e }
                    catch (e: IllegalArgumentException) { null to (e.message ?: "Incompatible model.") }
                    catch (_: Exception) { null to "Version unavailable. Choose another or use the original." }
                }
            }
            current
        }
        if (id != null && !value.withheld) {
            ComparisonChoice(model,selected,option,busy) { studyId = it; acknowledged = false }
        }
        Panel {
            Section("Lock before reveal")
            Hint("Locking stores these inputs and results in Journal. Keep the die hidden until the saved lock appears. Each retained cup track can be locked once.")
            if (id != null) {
                Section("Lighting during recording")
                Hint("Optional label for comparing results. It does not change the forecast.")
                @OptIn(ExperimentalLayoutApi::class)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Lighting.entries.forEach { condition ->
                        FilterChip(light == condition,{ light = condition },enabled = !busy,label = { Text(condition.label) })
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(acknowledged, { acknowledged = it }, Modifier.semantics { contentDescription = "Confirm covered trial" })
                    val setup = if (c.closed) "closed cup" else "cover over a fixed table"
                    val motion = if (c.path.markMatch == null) "without turning" else "with two tracked marks"
                    Text("I used a centered die and a level $setup $motion. I did not lift it or see the result.")
                }
            } else Hint("Practice runs use generated motion. Any practice outcome is excluded from recorded-track statistics.")
            Button({ model.lock(value,id,saved,selected,option?.first,light) }, Modifier.fillMaxWidth(),
                enabled = !busy && (id == null || acknowledged) && (selected == null || option?.first != null)) {
                Text(if (id == null) "Lock practice" else "Lock forecast")
            }
        }
        SimulationHistory(value)
    }
}

@Composable
fun DiceReview(model: LabModel, id: Long, trial: DiceTrial, changed: (DiceTrial) -> Unit) {
    val busy by model.saving.collectAsStateWithLifecycle()
    var face by rememberSaveable(id) { mutableIntStateOf(0) }
    var confirm by rememberSaveable(id) { mutableStateOf(false) }
    val t = trial.forecast
    Section(if (trial.measured) "Locked cup forecast" else "Locked practice")
    Hint("Saved ${stamp(trial.lockedMs)} · ${t.config.model}")
    if (trial.measured) Metric("Lighting",trial.light.label)
    if (!trial.measured) Hint("Synthetic motion. Excluded from recorded-track scores.")
    Distribution(t)
    trial.comparison?.let { ComparisonShares(it,trial.result) }
    Panel {
        val actual = trial.result
        if (actual == null) {
            Section(if (!trial.measured) "Practice outcome" else if (t.config.closed) "Now open the lid" else "Now lift the cup")
            Hint(if (trial.measured) "Select the actual upward face. The outcome can be recorded only once."
                else "Pick a face to practice scoring. No real observation is claimed.")
            FacePicker("Revealed",face) { face = it }
            Button({ confirm = true }, Modifier.fillMaxWidth(), enabled = face != 0 && !busy) { Text("Record outcome") }
        } else {
            Section("Recorded face · $actual")
            Hint(stamp(requireNotNull(trial.revealedMs)))
            trial.score?.let { score ->
                val baseline = DiceTrial.score(DiceTrial.uniform,actual)
                Metric("Brier score",score.brier.f(4))
                Metric("Uniform Brier",baseline.brier.f(4))
                Metric("Log loss",score.logLoss.f(4))
                Metric("Uniform log loss",baseline.logLoss.f(4))
                Hint("Lower scores are better. A single outcome cannot establish accuracy.")
            } ?: Hint("This lock withheld the distribution. The outcome receives no score.")
        }
    }
    if (confirm && trial.result == null) AlertDialog(
        onDismissRequest = { if (!busy) confirm = false },
        title = { Text("Save face $face?") },
        text = { Text("The locked forecast stays unchanged. You cannot edit the recorded face afterwards.") },
        confirmButton = { TextButton({
            model.reveal(id,face) { confirm = false; changed(it) }
        }, enabled = !busy) { Text("Confirm face") } },
        dismissButton = { TextButton({ confirm = false },enabled = !busy) { Text("Cancel") } })
    SimulationHistory(t)
    Panel {
        Section("Locked settings")
        val c = t.config
        Metric("Support", if (c.closed) "Moving bottom" else "Fixed table")
        Metric("Top / front / right", "${c.pose.top} / ${c.pose.front} / ${c.pose.right}")
        Metric("Edge / mass", "${c.edgeMm} mm / ${c.massG} g")
        Metric(if (c.round) "Round · diameter / height" else "Square · width / height", "${c.widthMm} / ${c.heightMm} mm")
        Metric("Friction / rebound", "${c.friction.f()} / ${c.restitution.f()}")
        Metric("Base friction / rebound", "${(c.baseFriction ?: c.friction).f()} / ${(c.baseRebound ?: c.restitution).f()}")
        Metric("Center / yaw error", "±${c.offsetMm} mm / ±${c.yawError}°")
        Metric("Seed", c.seed.toString())
        Metric("Integration rate", "${c.hz} Hz")
        PathReadings(c.path)
    }
    Panel { SensitivityPanel(t) }
}

@Composable
private fun Distribution(t: DiceForecast) {
    val p = t.probabilities
    Surface(color = Ink, contentColor = Color.White, shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp),verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Text("Simulated top faces", style = MaterialTheme.typography.titleLarge)
            Text("${t.resolved} of ${t.config.count} settled · ${t.unresolved} unresolved", color = Mint)
            Text("${t.unsettled} still unsettled · ${t.unstable} failed", color = if (t.unresolved>0) Apricot else Color.White)
            if (p == null) Text("Forecast withheld · fewer than 80% settled", color = Apricot)
            else {
                p.forEachIndexed { i, probability ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Pips(i+1, Color.White)
                        Canvas(Modifier.weight(1f).height(16.dp)) {
                            val r = CornerRadius(4.dp.toPx())
                            drawRoundRect(Color.White.copy(.12f), cornerRadius = r)
                            drawRoundRect(if (t.leader == i+1) Apricot else Mint, size = Size(size.width * probability.toFloat(),size.height),cornerRadius = r)
                            drawLine(Color.White,Offset(size.width/6,0f),Offset(size.width/6,size.height),1.dp.toPx())
                        }
                        Text("${(probability*100).f(1)}%", modifier = Modifier.widthIn(min = 64.dp))
                    }
                }
                Text("Fair-die reference · 16.67% per face", color = Color.White)
                Text(t.leader?.let { "Largest modeled share · face $it" } ?: "No unique leading face", color = Apricot)
                Text("Entropy · ${requireNotNull(t.entropy).f(3)} bits", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    Hint("Shares use only settled simulations with half a count added per face. The model has no demonstrated ability to beat chance on real rolls.")
    ForecastDetails(t)
}

@Composable
private fun ForecastDetails(t: DiceForecast) {
    var show by rememberSaveable { mutableStateOf(false) }
    OutlinedButton({ show = !show },Modifier.fillMaxWidth()) {
        Text(if (show) "Hide forecast details" else "Evidence and uncertainty")
    }
    if (!show) return
    val c = t.config
    val path = c.path
    val obs = t.observation
    Panel {
        Section("Forecast evidence")
        Metric("Model",c.model)
        Metric("Generated",t.generatedMs?.let { stamp(it) } ?: "Unknown")
        Metric("Input",if (path.source=="practice") "Generated practice" else "Derived planar track")
        if (path.source=="track") {
            Metric("Capture start",path.sourceStartMs?.let { stamp(it) } ?: "Unknown")
            Metric("Largest gap","${(path.worstGap*1000).f(2)} ms")
            Metric("Center similarity",path.meanMatch?.f(3) ?: "Unknown")
            if (obs!=null) {
                Metric("Tracking",obs.tracker)
                Metric("Measurement",obs.gate)
                Metric("First camera time","${obs.firstNs} ns")
                Metric("Last camera time","${obs.lastNs} ns")
                Metric("Line calibration",obs.scaleId)
                Metric("Scale","${(obs.calibration.metresPerPixel*1000).f(4)} mm/px")
                Metric("Scale bounds",obs.calibration.bounds?.let {
                    "${(it.start*1000).f(4)} – ${(it.endInclusive*1000).f(4)} mm/px"
                } ?: "Unknown")
            } else Hint("Camera timestamps and calibration details unavailable in this record.")
            Hint("Samples are interpolated linearly. Scale bounds are not propagated. Tracking similarity cannot establish identity. Camera time is separate from the device clock. Reveal order relies on the operator.")
        }
        Metric("Input duration","${path.duration.f(3)} s")
        Metric("Simulated after motion","2 s")
        Metric("Step rate","${c.hz} Hz")
        Metric("Seed",c.seed.toString())
        Hint("Assumed sharp uniform cube, user-entered starting faces, level walls and a stationary finish. Independent uniform initial offsets up to ±${c.offsetMm} mm per axis and ±${c.yawError}° yaw. Contact friction ${c.friction.f()} ± ${c.frictionSpread.f()}.")
        if (c.baseFriction!=null) Hint("Base friction is fixed separately at ${c.baseFriction?.f()}.")
        Metric("Numerical failures",t.numericalFailures?.toString() ?: "Breakdown unknown")
        Metric("Containment failures",t.containmentFailures?.toString() ?: "Breakdown unknown")
        Metric("Unresolved fraction","${(100.0*t.unresolved/c.count).f(1)}%")
        if (!t.withheld) {
            Section("Sampling uncertainty")
            Hint("Approximate 95% Wilson intervals use raw settled counts, before smoothing. The second range assigns none or all unresolved runs to that face. Neither range measures real-world accuracy or integration error.")
            fun ClosedFloatingPointRange<Double>.span() = "${(100*start).f(1)}–${(100*endInclusive).f(1)}%"
            for (i in 1..6) {
                Text("Face $i · ${t.settled[i-1]} / ${t.resolved} settled",style=MaterialTheme.typography.titleSmall)
                Hint("Sampling ${requireNotNull(t.samplingInterval(i)).span()} · All starts ${t.missingRange(i).span()}")
            }
        }
        Hint("Numerical error is unknown without a paired convergence check. Camera pose and material errors may dominate.")
    }
}

@Composable
private fun SimulationHistory(t: DiceForecast) {
    var index by rememberSaveable { mutableIntStateOf(0) }
    val i = index.coerceIn(t.samples.indices)
    val sample = t.samples[i]
    Panel {
        Section("Motion history")
        Metric("Time", "${sample.time.f(2)} s · ${if (sample.time <= t.config.path.duration) "Moving phase" else "Settling"}")
        Canvas(Modifier.fillMaxWidth().height(180.dp).semantics {
            contentDescription = "Top view of a sampled die center inside the ${if (t.config.round) "round" else "square"} cover at ${sample.time.f(2)} seconds."
        }) {
            val side = size.minDimension - 8.dp.toPx()
            val factor = side / t.config.widthMm
            val corner = center - Offset(side/2, side/2)
            if (t.config.round) {
                drawCircle(Ink, side/2)
                drawCircle(Mint, side/2, style = Stroke(2.dp.toPx()))
            } else {
                drawRect(Ink, corner, Size(side,side))
                drawRect(Mint, corner, Size(side,side), style = Stroke(2.dp.toPx()))
            }
            fun xy(s: DieSample) = if (s.xMm != null && s.yMm != null)
                center + Offset(requireNotNull(s.xMm).toFloat(),-requireNotNull(s.yMm).toFloat())*factor else null
            for (j in 1..i) {
                val a = xy(t.samples[j-1])
                val b = xy(t.samples[j])
                if (a != null && b != null) drawLine(Mint.copy(.65f), a, b, 2.dp.toPx())
            }
            xy(sample)?.let { drawCircle(Apricot, 5.dp.toPx(), it) }
        }
        Slider(i.toFloat(),{ index = it.roundToInt() },valueRange = 0f..t.samples.lastIndex.toFloat(),
            modifier = Modifier.semantics { contentDescription = "Dice timeline" })
        Hint("One simulated center relative to the cup. The line joins samples about 0.1 s apart. Interim orientations can change before settling.")
        Metric("Height above base",sample.zMm?.let { "${it.f(1)} mm" } ?: "Trajectory unavailable")
        Section("Nearest upward faces at this time")
        Text(sample.counts.mapIndexed { n, count -> "${n+1} → $count" }.joinToString("    "))
        Metric("Mean hard impulses", t.meanImpacts.f(1))
        Metric("Mean peak energy", "${t.meanPeakEnergyMj.f(2)} mJ")
    }
}

@Composable
fun RecentDice(trials: List<Pair<Long,DiceTrial>>, select: (Long) -> Unit) {
    val report = remember(trials) { DiceStats.of(trials.map { it.second }) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    Panel {
        Section("Recent locks")
        trials.take(3).forEach { (id,t) ->
            TextButton({ select(id) }) {
                Text("${if (t.measured) "Cup" else "Practice"} #$id · ${t.result?.let { "Face $it" } ?: "Awaiting outcome"}")
            }
        }
        TextButton({ expanded = !expanded }) { Text(if (expanded) "Hide scores" else "Recorded-track scores") }
        if (expanded) {
            Metric("Recorded tracks", report.measured.toString())
            Metric("Awaiting outcome", report.pending.toString())
            Metric("Withheld with outcome", report.withheld.toString())
            Metric("Scored", report.scored.toString())
            val versions = remember(trials) { lockedScores(trials) }
            if (versions.isNotEmpty()) {
                Section("Versions locked before reveal")
                Hint("Mean Brier loss on matched outcomes, original / fitted. Only trials with a second forecast count here.")
                versions.forEach {
                    Metric("${it.version.take(8)} · n=${it.count}","${it.original.f(4)} / ${it.fitted.f(4)}")
                }
            }
            report.mean?.let {
                Metric("Unique leader hits", "${report.hits} of ${report.unique}")
                Metric("Mean Brier", it.brier.f(4))
                Metric("Uniform Brier", (5.0/6).f(4))
                Metric("Mean log loss", it.logLoss.f(4))
                Metric("Uniform log loss", ln(6.0).f(4))
            }
            Hint("Recorded tracks among the 100 newest retained dice locks. Practice is excluded. Missing outcomes, repeated setups and deletion can bias these summaries.")
            val comparison = remember(trials) { DiceComparison.of(trials) }
            HorizontalDivider()
            Section("Compare with past outcomes")
            if (comparison == null) {
                Hint("Record a cup outcome before locking the next trial. A comparison needs a scored trial with at least one earlier recorded outcome.")
            } else {
                Metric("Matched trials", comparison.pairs.toString())
                Metric("Model Brier", comparison.model.brier.f(4))
                Metric("History Brier", comparison.frequency.brier.f(4))
                Metric("Model log loss", comparison.model.logLoss.f(4))
                Metric("History log loss", comparison.frequency.logLoss.f(4))
                Hint("Lower is better. Both scores use the same trials. History counts faces recorded before each lock, adding half a count per face. Changes to retained history can change the comparison.")
                if (comparison.unique > 0) {
                    Metric("Model hits", "${comparison.modelHits} of ${comparison.unique}")
                    Metric("Starting face hits", "${comparison.startingFaceHits} of ${comparison.unique}")
                    Hint("For trials with a single leading face, compare it with simply choosing the original top face. These results cannot establish accuracy on new rolls.")
                }
            }
        }
        Hint("Journal keeps earlier locks and offers JSON and CSV export.")
    }
}
