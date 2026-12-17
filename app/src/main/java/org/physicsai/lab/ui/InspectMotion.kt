package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.physicsai.core.*

private data class Analysis(val results: List<Reading>,val note: String? = null)

private fun analyze(track: Track,a: Int,b: Int,tool: Int): Analysis = try {
    when (tool) {
        0 -> {
            val q = TrackAnalysis.flight(track,a,b)
            Analysis(buildList {
                add(Reading("Initial horizontal velocity",q.vx,"m/s"))
                add(Reading("Initial upward velocity",q.vy,"m/s"))
                add(Reading("Initial speed",q.speed,"m/s"))
                if (q.speed > .01) add(Reading("Angle from right",q.degrees,"°"))
                add(Reading("Path RMS error",q.rmsPx,"px"))
            })
        }
        1,2 -> {
            val q = TrackAnalysis.cycles(track,a,b,tool == 1)
            Analysis(buildList {
                add(Reading("Observed cycles",q.periods.toDouble(),""))
                add(Reading("Estimated period",q.period,"s"))
                add(Reading("Estimated frequency",q.frequency,"Hz"))
                add(Reading("Max period deviation",q.spread,"s"))
                q.decay?.let { add(Reading("Amplitude decay rate",it,"1/s")) }
            }, if (q.decay == null) "No consistent amplitude decay resolved." else
                "Decay assumes a single exponentially fading oscillation.")
        }
        else -> {
            val q = TrackAnalysis.turn(track,a,b)
            Analysis(listOf(Reading("Net rotation",Math.toDegrees(q.net),"°"),
                Reading("Total angular travel",Math.toDegrees(q.travel),"°"),
                Reading("Mean angular velocity",q.speed,"rad/s")))
        }
    }
} catch (e: IllegalArgumentException) {
    Analysis(emptyList(),e.message ?: "Insufficient evidence for this model.")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InspectMotion(track: Track,anchor: Int,index: Int) {
    var show by rememberSaveable { mutableStateOf(false) }
    var tool by rememberSaveable { mutableIntStateOf(0) }
    OutlinedButton({ show = !show }) { Text(if (show) "Close interval analysis" else "Analyze motion") }
    if (!show) return
    Panel {
        Section("Analyze the marked interval")
        Hint("Samples ${minOf(anchor,index)+1} to ${maxOf(anchor,index)+1}. Use Mark sample and the timeline above to change the interval.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Free flight","Cycles X","Cycles Y","Turn").forEachIndexed { i,name ->
                if (i != 3 || track.marks.isNotEmpty()) {
                    FilterChip(tool == i,{ tool = i },label = { Text(name) })
                }
            }
        }
        Hint(when (tool) {
            0 -> "Use a calibrated side view of free flight only. Assume the camera is level and gravity is 9.81 m/s². Right and up are positive. Initial means the start of this interval."
            1,2 -> "Choose an axis with clear back-and-forth motion. Use at least three swings. A moving camera or an off-axis view can distort the estimate."
            else -> "Only for a fixed overhead camera with two marks. Counterclockwise is positive. Fast turns between frames may be missed."
        })
        key(track,anchor,index,tool) {
            val choice = tool
            val report by produceState<Analysis?>(null) {
                value = withContext(Dispatchers.Default) { analyze(track,anchor,index,choice) }
            }
            val current = report
            if (current == null) LinearProgressIndicator()
            else {
                current.results.forEach { Metric(it.name,"${it.value.f(3)} ${it.unit}") }
                current.note?.let { Hint(it) }
                Hint("Retrospective estimate · ${TrackAnalysis.MODEL}")
            }
        }
    }
}
