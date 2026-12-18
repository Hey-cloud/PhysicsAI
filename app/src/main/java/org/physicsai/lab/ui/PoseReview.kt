package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import org.physicsai.core.*
import org.physicsai.lab.LabModel
import kotlin.math.*

@Composable
internal fun ProfileReadings(profile: CameraProfile,verifyPx: Double?=null) {
    Panel {
        Section("Camera calibration")
        Hint("${stamp(profile.createdMs)} · ${profile.model}")
        Metric("Fit RMS · ${profile.fitErrors.size} views","${profile.fitRms.f()} px")
        Metric("Two check views",profile.checkErrors.joinToString(" / ") { it.f() }+" px")
        if (verifyPx!=null) Metric("Reuse check","${verifyPx.f()} px")
        Hint("Smaller errors mean a closer image fit. Check distances with an independent ruler before relying on scale.")
        var show by rememberSaveable { mutableStateOf(false) }
        TextButton({ show=!show }) { Text(if (show) "Hide intrinsics" else "View intrinsics") }
        if (show) {
            with(profile.stream) {
                Hint("Rear $lens · $width × $height · $rotation° · ${zoom.f()}× zoom")
                Hint("Crop L, T, R, B · ${crop.joinToString()} px")
            }
            Metric("Board bounds","${(100*profile.coverage).f(1)}% of frame")
            Metric("fx, fy","${profile.fx.f()}, ${profile.fy.f()} px")
            Metric("cx, cy","${profile.cx.f()}, ${profile.cy.f()} px")
            Hint("k1, k2, p1, p2, k3 (fixed) · "+profile.distortion.joinToString { it.f(5) })
            Hint("Fit RMS per view in pixels · "+profile.fitErrors.joinToString { it.f() })
        }
    }
}

private fun Vec3.display(digits: Int=1) = listOf(x,y,z).joinToString { it.f(digits) }

@Composable
internal fun PoseReading(frame: PoseFrame,rates: PoseRates?,table: Boolean,spread: PoseSpread?,
                         noise: Double=PoseSensitivity.NOISE_PX) {
    Panel {
        Section(if (table) "Lid in table coordinates" else "Lid in camera coordinates")
        val hit=frame.lid
        if (hit==null) {
            Text(requireNotNull(frame.loss).label)
            Hint("No pose or motion rates for this frame.")
            return@Panel
        }
        var filtered by rememberSaveable { mutableStateOf(false) }
        FilterChip(filtered,{ filtered=!filtered },label={ Text("Show filtered pose") })
        val pose=if (filtered) rates?.filtered else frame.estimate
        if (pose!=null) {
            Hint(if (filtered) "Smoothed estimate" else "Raw estimate from this frame")
            Metric("X, Y, Z · mm",pose.position.display())
            Metric("Roll, pitch, yaw · °",pose.rotation.angles()?.let { (it*(180/PI)).display() } ?: "Pitch singularity")
        } else Hint("Filtered pose unavailable for this frame.")
        Hint(if (table) "Table print axes point right, down and into the sheet. Above the table is negative Z."
            else "Raw camera axes point right, down and forward. They can be rotated relative to the screen.")
        hit.flow?.let { flow ->
            Metric("Tracked texture","${flow.inliers} / ${flow.initial} points")
            Metric("Return RMS","${flow.backwardRmsPx.f()} px")
            Metric("Appearance match",flow.appearance.f(3))
            Hint("The outline is projected from tracked features. A match score cannot establish identity.")
        }
        Metric("Lid fit RMS","${hit.rmsPx.f()} px")
        Metric("Other pose RMS","${hit.rivalRmsPx.f()} px")
        frame.reference?.let { Metric("Table fit RMS","${it.rmsPx.f()} px") }
        if (spread!=null) {
            Section("Sensitivity to corner noise")
            Hint("Assumes independent $noise px standard deviation per coordinate. Local spread of the raw pose along X, Y, Z.")
            Metric("Position · mm",spread.positionMm.display(2))
            Metric("Small rotation · °",(spread.rotationRad*(180/PI)).display(2))
            Hint("Illustrative only. Calibration, printing, motion blur and choosing the wrong solution can cause larger errors.")
        } else Hint("Local sensitivity unavailable for this geometry.")
        if (rates==null) {
            Hint("Rates withheld. Need ≥7 consistent frames over ≥160 ms without a gap.")
        } else {
            Section("Estimated rates · X, Y, Z")
            Metric("Velocity · mm/s",rates.velocity.display())
            Metric("Acceleration · mm/s²",rates.acceleration.display())
            Metric("Angular velocity · rad/s",rates.angularVelocity.display(2))
            Metric("Angular acceleration · rad/s²",rates.angularAcceleration.display(2))
            Hint("${rates.count} frames over ${(1000*rates.span).f(0)} ms · fit residual ${rates.rmsMm.f()} mm, ${Math.toDegrees(rates.rmsRad).f()}°. Acceleration can be noisy.")
        }
    }
}

@Composable
internal fun SaveCameraStudy(model: LabModel,study: CameraStudy,done: ()->Unit) {
    val calibration=study.capture==null
    val action=if (calibration) "Save calibration" else "Save 3D track"
    var open by rememberSaveable { mutableStateOf(false) }
    Button({ open=true },Modifier.fillMaxWidth()) { Text(action) }
    if (open) SaveDialog(model,action,if (calibration) "Rear camera" else "3D lid motion",
        close={ open=false },saved={ open=false; done() }) { title,notes ->
        Record(title,notes,System.currentTimeMillis(),schema=study.schema,cameraStudy=study)
    }
}

@Composable
internal fun PendingCup(model: LabModel,study: CameraStudy) {
    Section("Review 3D motion")
    Hint("Save before closing. A recovery copy can be incomplete and cannot support a prediction.")
    SaveCameraStudy(model,study) { model.clearCup(study) }
    var confirm by rememberSaveable { mutableStateOf(false) }
    TextButton({ confirm=true }) { Text("Discard 3D track") }
    if (confirm) AlertDialog(onDismissRequest={ confirm=false },title={ Text("Discard unsaved motion?") },
        confirmButton={ TextButton({ model.clearCup(study) }) { Text("Discard") } },
        dismissButton={ TextButton({ confirm=false }) { Text("Cancel") } })
    CameraReview(study)
}

@Composable
internal fun CameraReview(study: CameraStudy) {
    study.capture?.let { run ->
        val frames=run.frames
        var index by rememberSaveable(run.startMs) { mutableIntStateOf(0) }
        val current=frames[index]
        Panel {
            Section("3D motion timeline")
            Hint("${run.target.name} · ${run.model} · ${PoseMotion.MODEL}")
            run.patch?.let { Hint("User measured rectangle · ${it.widthMm} × ${it.depthMm} mm") }
            Text("${run.accepted} of ${frames.size} poses accepted · ${run.gaps} gaps over 150 ms")
            val elapsed=(frames.last().ns-frames.first().ns)*1e-9
            if (elapsed>0) Hint("${elapsed.f()} s · ${((frames.size-1)/elapsed).f(1)} analyzed fps · "+
                "${frames.zipWithNext().count { (a,b) -> b.ns-a.ns>100_000_000L }} intervals over 100 ms")
            Hint(run.stop)
            frames.mapNotNull { it.loss }.groupingBy { it }.eachCount().forEach { (loss,n) ->
                Hint("${loss.label} · $n")
            }
            if (frames.size>1) {
                PositionPlot(frames,index)
                Slider(index.toFloat(),{ index=it.roundToInt() },valueRange=0f..frames.lastIndex.toFloat(),
                    modifier=Modifier.semantics { contentDescription="3D frame" })
                Row(horizontalArrangement=Arrangement.SpaceBetween,modifier=Modifier.fillMaxWidth()) {
                    TextButton({ index-- },enabled=index>0) { Text("Previous") }
                    TextButton({ index++ },enabled=index<frames.lastIndex) { Text("Next") }
                }
            }
            Text("Frame ${index+1} · ${((current.ns-frames.first().ns)*1e-9).f(3)} s")
        }
        val rig=study.trial?.forecast?.setup?.rig
        val noise=rig?.cornerSigmaPx ?: PoseSensitivity.NOISE_PX
        PoseReading(current,remember(frames,index) { PoseMotion.estimate(frames,index) },run.table,
            remember(study,index) { PoseSensitivity.estimate(study.profile,run.target,current,noise) },noise)
        if (rig!=null && current.lid!=null) {
            val floor=remember(study,index) { study.stateAt(index,rig,false) }
            Panel {
                Section("Inside floor centre · ${floor.axes.name.lowercase()} axes")
                Metric("Raw X, Y, Z · m",requireNotNull(floor.pose).position.display(4))
                floor.velocity?.let { Metric("Fitted velocity · m/s",it.display(3)) }
                floor.acceleration?.let { Metric("Fitted acceleration · m/s²",it.display(2)) }
                Hint("Uses the locked mount offset. The corner sensitivity above applies to the target centre.")
            }
        }
        if (run.accepted>=2) RulerCheck(frames,index)
    }
    ProfileReadings(study.profile,study.recheckPx)
}

@Composable
private fun PositionPlot(frames: List<PoseFrame>,index: Int) {
    var axis by rememberSaveable { mutableIntStateOf(2) }
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        listOf("X","Y","Z").forEachIndexed { i,name ->
            FilterChip(axis==i,{ axis=i },label={ Text(name) })
        }
    }
    val points=remember(frames,axis) { frames.map { f ->
        f.estimate?.position?.let { when(axis) { 0->it.x; 1->it.y; else->it.z } }
    } }
    val low=points.filterNotNull().minOrNull() ?: return
    val high=points.filterNotNull().max()
    val color=MaterialTheme.colorScheme.primary
    val cursor=MaterialTheme.colorScheme.onSurfaceVariant
    val description="Raw displacement coordinate · ${low.f(1)} to ${high.f(1)} mm"
    Hint(description)
    Canvas(Modifier.fillMaxWidth().height(96.dp).semantics { contentDescription=description }) {
        val span=(frames.last().ns-frames.first().ns).toDouble()
        fun time(i: Int)=((frames[i].ns-frames.first().ns)/span*size.width).toFloat()
        var last: Offset?=null
        points.forEachIndexed { i,v ->
            val p=v?.let { Offset(time(i),size.height*(.5-(it-(low+high)/2)/max(1.0,high-low)*.9).toFloat()) }
            if (p!=null) {
                drawCircle(color,1.8.dp.toPx(),p)
                last?.let { if (frames[i].ns-frames[i-1].ns<=PoseMotion.MAX_GAP) drawLine(color,it,p,2.dp.toPx()) }
            }
            last=p
        }
        drawLine(cursor,Offset(time(index),0f),Offset(time(index),size.height),2.dp.toPx())
    }
}

@Composable
private fun RulerCheck(frames: List<PoseFrame>,index: Int) {
    var first by rememberSaveable { mutableIntStateOf(-1) }
    var known by rememberSaveable { mutableStateOf("") }
    val point=frames[index].estimate?.position
    Panel {
        Section("Ruler check")
        Hint("Keep the camera fixed. Select two still frames at measured stops. Use the straight-line distance between lid centres.")
        OutlinedButton({ first=index },enabled=point!=null) {
            Text(if (first<0) "Use this frame as start" else "Change start · frame ${first+1}")
        }
        val start=frames.getOrNull(first)?.estimate?.position
        if (start!=null && point!=null && first!=index) {
            val mm=(start-point).norm
            Metric("Raw separation","${mm.f(1)} mm")
            OutlinedTextField(known,{ known=it.take(10) },singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=KeyboardType.Decimal),
                label={ Text("Measured distance in mm") })
            val d=known.replace(',','.').toDoubleOrNull()
            if (d!=null && d in .1..10000.0) {
                Metric("Estimate minus ruler","${(mm-d).f(1)} mm")
                Metric("Absolute relative error","${(abs(mm-d)*100/d).f(1)}%")
                Hint("This comparison is temporary. Put your ruler results in the experiment notes.")
            } else if (known.isNotEmpty()) Hint("Enter 0.1 to 10,000 mm.")
        }
    }
}
