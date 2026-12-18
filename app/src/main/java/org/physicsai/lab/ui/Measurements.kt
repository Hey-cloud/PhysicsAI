package org.physicsai.lab.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.physicsai.core.*
import org.physicsai.lab.LabModel

@Composable
fun PendingTrack(model: LabModel, track: Track) {
    var save by rememberSaveable { mutableStateOf(false) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val busy by model.saving.collectAsStateWithLifecycle()
    Section(track.termination)
    val hasDraft by model.hasDraft.collectAsStateWithLifecycle()
    Hint(if (hasDraft) "A private recovery draft is stored until you save or discard. Recovered positions are incomplete and cannot be used to lock a dice trial."
        else "Camera stopped. This track stays in memory until you save, discard or close the app.")
    if (track.frames.isNotEmpty()) Hint("Saving will include ${track.frames.size} small camera images in the private journal.")
    Button({ save = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Save track") }
    OutlinedButton({ discard = true }, Modifier.fillMaxWidth(), enabled = !busy) { Text("Discard and restart") }
    TrackReview(track, model)
    if (save) SaveDialog(model, "Save track", "Motion trial", { save = false },
        saved = { model.clearTrack(track) }) { title, notes ->
        Record(title, notes, System.currentTimeMillis(), track)
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard this track?") },
        text = { Text("Its ${track.samples.size} positions will be lost.") },
        confirmButton = { TextButton({ model.clearTrack(track) }) { Text("Discard") } },
        dismissButton = { TextButton({ discard = false }) { Text("Keep track") } })
}

@Composable
fun RulerReading(r: Ruler) {
    Section("Estimated length")
    Metric("Planar length", "${r.length.f(4)} m")
    Metric("Image distance", "${r.pixels.f(1)} px")
    Metric("Angle from right", "${r.bearing.f(1)}°")
    Metric("Reference", "${r.scale.metres.f(3)} m / ${r.scale.pixels.f(1)} px")
    val bounds = r.bounds
    if (bounds != null) {
        Metric("Length bounds", "${bounds.start.f(4)} – ${bounds.endInclusive.f(4)} m")
        Hint("Assumes each tap is within ${r.scale.tapRadiusPx} px and the reference within ${r.scale.lengthToleranceM} m. These limits exclude distortion and perspective.")
    } else Hint("No error bounds supplied. Tap and scale errors are unknown.")
    Hint("Positive angles point up. Use a fixed camera and a single plane parallel to the screen. ${r.camera} camera · ${r.model}")
}

@Composable
fun TrackPlayback(samples: List<Observation>, index: Int, playing: Boolean, seek: (Int) -> Unit, play: (Boolean) -> Unit) {
    var rate by rememberSaveable { mutableFloatStateOf(1f) }
    LaunchedEffect(playing, rate, samples) {
        if (!playing) return@LaunchedEffect
        var i = index
        val start = withFrameNanos { it }
        val offset = samples[i].ns
        while (i < samples.lastIndex) {
            val elapsed = ((withFrameNanos { it } - start) * rate.toDouble()).toLong()
            var next = i
            while (next < samples.lastIndex && samples[next+1].ns - offset <= elapsed) next++
            if (next > i) seek(next)
            i = next
        }
        play(false)
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        TextButton({ play(false); seek(index - 1) }, enabled = index > 0) { Text("Previous") }
        Button({ if (!playing && index == samples.lastIndex) seek(0); play(!playing) }) {
            Text(if (playing) "Pause" else "Play")
        }
        TextButton({ play(false); seek(index + 1) }, enabled = index < samples.lastIndex) { Text("Next") }
    }
    TextButton({ rate = when (rate) { 1f -> 2f; 2f -> .25f; else -> 1f } }) {
        Text("Playback speed  ${rate}×")
    }
}

private data class Review(val fits: List<LocalMotion?>, val comparison: org.physicsai.core.CheckResult,
                          val horizons: HorizonStudy)

@Composable
fun MotionReview(track: Track, index: Int) {
    var anchor by rememberSaveable { mutableIntStateOf(0) }
    val s = track.samples
    val report by produceState<Review?>(null, track) {
        value = withContext(Dispatchers.Default) {
            Review(s.indices.map { Measurement.local(s, it) }, Measurement.check(s), HorizonStudy.compare(track))
        }
    }
    Panel {
        Section("Measure an interval")
        Hint("Use the timeline to choose a starting point, mark it, then move to another sample.")
        Metric("Samples", "${minOf(anchor, index)+1} – ${maxOf(anchor, index)+1}")
        Row {
            OutlinedButton({ anchor = index }) { Text("Mark sample") }
            TextButton({ anchor = 0 }) { Text("Use first") }
        }
        val m = remember(track, anchor, index) { Measurement.interval(track, anchor, index) }
        if (m == null) Hint("Select two distinct samples with continuous timing.")
        else {
            Metric("Duration", "${m.seconds.f(3)} s")
            Metric("Displacement", "${m.displacement.f(3)} ${m.units}")
            Metric("Sampled path", "${m.path.f(3)} ${m.units}")
            Metric("Mean path speed", "${m.averageSpeed.f(3)} ${m.units}/s")
            Metric("Mean vx, vy", "${m.vx.f(2)}, ${m.vy.f(2)} ${m.units}/s")
            track.calibration?.let { c ->
                c.bounds?.let { b ->
                    val pixels = m.displacement / c.metresPerPixel
                    Metric("Scale effect", "${(pixels*b.start).f(4)} – ${(pixels*b.endInclusive).f(4)} m")
                    Hint("Displacement range from reference error alone. Tracking error is additional.")
                }
            }
            Hint("Right and down are positive. Gaps between samples can shorten paths. Jitter can lengthen them.")
        }
    }
    InspectMotion(track,anchor,index)
    val data = report ?: return
    val unit = if (track.calibration != null) "m" else "px"
    val factor = track.calibration?.metresPerPixel ?: 1.0
    Panel {
        Section("Velocity and acceleration")
        Hint("Retrospective curve fit at sample ${index+1}. Uses neighboring frames on both sides.")
        val max = data.fits.maxOfOrNull { it?.speed ?: 0.0 } ?: 0.0
        if (data.fits.any { it != null }) {
            Canvas(Modifier.fillMaxWidth().height(116.dp).background(Ink, RoundedCornerShape(14.dp))
                .semantics { contentDescription = "Fitted speed over elapsed time. Use the sample timeline to inspect values." }) {
                val pad = 10.dp.toPx()
                val span = (s.last().ns - s.first().ns).toDouble()
                fun x(i: Int) = pad + ((s[i].ns - s.first().ns) / span).toFloat() * (size.width - pad * 2)
                var prev: Offset? = null
                data.fits.forEachIndexed { i, f ->
                    val pt = f?.let { Offset(x(i), size.height - pad - (it.speed / max.coerceAtLeast(1e-6)).toFloat() * (size.height - 2 * pad)) }
                    if (pt != null) {
                        prev?.let { drawLine(Mint, it, pt, 2.dp.toPx()) }
                        drawCircle(Mint, 1.8.dp.toPx(), pt)
                    }
                    prev = pt
                }
                drawLine(Apricot, Offset(x(index), pad), Offset(x(index), size.height-pad), 2.dp.toPx())
            }
            Metric("Peak fitted speed", "${(max*factor).f(3)} $unit/s")
        }
        val fit = data.fits[index]
        if (fit == null) Hint("No reliable local fit here. Try a middle sample with at least seven nearby positions across 0.24 s.")
        else {
            Metric("Speed", "${(fit.speed*factor).f(3)} $unit/s")
            Metric("vx, vy", "${(fit.vx*factor).f(2)}, ${(fit.vy*factor).f(2)} $unit/s")
            Metric("ax, ay", "${(fit.ax*factor).f(2)}, ${(fit.ay*factor).f(2)} $unit/s²")
            Metric("RMS fit error", "${fit.rmsPx.f(2)} px")
            Hint("${fit.count} points over ${fit.spanSec.f(3)} s · ${Measurement.MODEL}. Acceleration is especially sensitive to jitter. Fit residuals describe past scatter.")
        }
    }
    Panel {
        val c: org.physicsai.core.CheckResult = data.comparison
        Section("Forecast check")
        Hint("Retrospective. Refit earlier samples and compare with the nearest recorded position 250 ms later (±15 ms). The comparison uses the same tracker, so it cannot establish real-world accuracy.")
        Metric("Fits / eligible windows", "${c.comparisons} / ${c.eligible}")
        if (c.meanErrorPx != null) {
            Metric("Mean error", "${requireNotNull(c.meanErrorPx).f(2)} px")
            Metric("Largest error", "${requireNotNull(c.worstPx).f(2)} px")
        } else Hint("No comparable forecasts on this track.")
        var expanded by rememberSaveable { mutableStateOf(false) }
        OutlinedButton({ expanded = !expanded }) {
            Text(if(expanded) "Hide horizons" else "Compare horizons")
        }
        if (expanded) {
            val h = data.horizons
            Section("Matched time windows")
            Metric("Used / candidates","${h.matched} / ${h.candidates}")
            Hint("Retrospective only. Refit each past window, then test against later tracker positions near 100, 250 and 500 ms. All three delays must match within 15 ms. Predictions use the actual delay. Adjacent windows overlap.")
            if (h.results.isEmpty()) Hint("No common windows. Try a longer, steady recording with more frequent samples.")
            for (r in h.results) {
                Section("${r.milliseconds} ms · mean delay ${r.averageDelayMs.f(1)} ms")
                Metric("Mean error · motion","${r.maePx.f(2)} px")
                Metric("Mean error · hold still","${r.stationaryPx.f(2)} px")
                Metric("Root mean square error","${r.rmsePx.f(2)} px")
                Metric("Motion closer","${r.wins} / ${h.matched}")
                track.calibration?.let {
                    Metric("Mean motion error in plane","${(1000*r.maePx*it.metresPerPixel).f(2)} mm")
                }
            }
            Hint("Hold still uses the last measured point. Lower errors mean a closer fit here. The live forecast stays at 250 ms.")
        }
    }
}
