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

private fun analyze(track: Track,a: Int,b: Int,tool: Int,area: Double): Analysis = try {
    when (tool) {
        0 -> {
            val q = TrackAnalysis.flight(track,a,b)
            Analysis(buildList {
                add(Reading("Initial horizontal velocity",q.vx,"m/s"))
                add(Reading("Initial upward velocity",q.vy,"m/s"))
                add(Reading("Initial speed",q.speed,"m/s"))
                if (q.speed > .01) add(Reading("Angle from right",q.degrees,"°"))
                add(Reading("Path RMS error",q.rmsPx,"px"))
                q.returnTime?.let {
                    add(Reading("Rise above start",q.rise,"m"))
                    add(Reading("Time to starting level",it,"s"))
                    add(Reading("Horizontal offset then",q.vx*it,"m"))
                }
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
        4 -> {
            val q = TrackAnalysis.level(track,a,b,area)
            Analysis(listOf(Reading("Level change",q.change,"m"),Reading("Volume change",q.litres,"L"),
                Reading("Mean net flow",q.netRate,"L/s")),"Positive means filling. Negative means draining.")
        }
        6,7 -> {
            val q = TrackAnalysis.spectrum(track,a,b,tool == 6)
            Analysis(buildList {
                add(Reading("Frequency spacing",q.resolution,"Hz"))
                q.peaks.forEachIndexed { i,p ->
                    add(Reading("Peak ${i+1}",p.hz,"Hz"))
                    add(Reading("Amplitude ${i+1}",p.amplitudePx,"px"))
                }
            },"Peaks can be harmonics or sampling artifacts. Amplitudes are approximate.")
        }
        5 -> {
            val q = TrackAnalysis.wheel(track,a,b)
            Analysis(listOf(Reading("Axle travel",q.distance,"m"),Reading("Rim equivalent",q.rimTravel,"m"),
                Reading("Estimated radius",q.radius,"m"),Reading("Travel mismatch",q.mismatch*100,"%")),
                when (q.mode) {
                    TrackAnalysis.ContactMode.ROLLING -> "Consistent with rolling. Mismatch is at most 10%."
                    TrackAnalysis.ContactMode.SLIPPING -> "Possible slip or marker error. Mismatch is at least 25%."
                    TrackAnalysis.ContactMode.UNCERTAIN -> "Inconclusive. Mismatch is between 10% and 25%."
                })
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
    var area by rememberSaveable { mutableFloatStateOf(400f) }
    OutlinedButton({ show = !show }) { Text(if (show) "Close interval analysis" else "Analyze motion") }
    if (!show) return
    Panel {
        Section("Analyze the marked interval")
        Hint("Samples ${minOf(anchor,index)+1} to ${maxOf(anchor,index)+1}. Use Mark sample and the timeline above to change the interval.")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Free flight","Cycles X","Cycles Y","Turn","Liquid level","Wheel","Spectrum X","Spectrum Y").forEachIndexed { i,name ->
                if ((i != 3 && i != 5) || track.marks.isNotEmpty()) {
                    FilterChip(tool == i,{ tool = i },label = { Text(name) })
                }
            }
        }
        Hint(when (tool) {
            0 -> "For a thrown object or single droplet, use a calibrated side view. Right and up are positive. Rise and return assume uninterrupted flight from the interval start, 9.81 m/s² and no drag."
            1,2 -> "Choose an axis with clear back-and-forth motion. Use at least three swings. A moving camera or an off-axis view can distort the estimate."
            4 -> "Use a calibrated side view of a guided float. Enter the constant horizontal cross section of the vessel. This measures net volume change only."
            5 -> "Use a fixed side view and a level floor. Track the axle and a point on the outer rim. Compare forward travel with clockwise rotation in four sections. Fast turns can alias."
            6,7 -> "Inspect up to three peaks after removing a straight trend. Use nearly uniform timing and at least four frames per cycle."
            else -> "Use two marks in a plane parallel to the image. Counterclockwise is positive. Fast turns between frames may be missed."
        })
        if (tool == 4) SliderField("Vessel area","cm²",area,10f..5000f,1) { area = it }
        key(track,anchor,index,tool,area) {
            val choice = tool
            val crossSection = area.toDouble()
            val report by produceState<Analysis?>(null) {
                value = withContext(Dispatchers.Default) { analyze(track,anchor,index,choice,crossSection) }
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
