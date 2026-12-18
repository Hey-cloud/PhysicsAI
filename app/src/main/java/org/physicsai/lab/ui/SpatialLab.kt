package org.physicsai.lab.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.*
import org.physicsai.core.*
import org.physicsai.lab.LabModel

/** Home workflow. Only this explicit path automatically saves completed recordings. */
@Composable
internal fun GuidedMotion(model: LabModel,pending: CameraStudy?,exit: ()->Unit) {
    var setup by remember { mutableStateOf<SpatialSetup?>(null) }
    var saved by remember { mutableStateOf<Pair<Long,CameraStudy>?>(null) }
    var previous by remember { mutableStateOf(SpatialSetup(CupRig(),DiePose())) }
    val current=saved
    when {
        current!=null -> {
            Section("Saved in Journal")
            SpatialPanel(model,current.first,current.second,setup) { saved=current.first to it }
            OutlinedButton({ saved=null; setup=null },Modifier.fillMaxWidth()) { Text("Another experiment") }
            TextButton(exit) { Text("Finish experiment") }
            CameraReview(current.second)
        }
        setup==null && pending==null -> {
            Section("3D dice experiment")
            Hint("Use one die in a closed, straight-sided container with a flat floor and lid. For a cover sliding on a table, use Predict on Home.")
            Hint("Check the die before closing. The app saves numeric motion to Journal automatically in this workflow. No video is saved.")
            Equipment(model,previous,"Continue to camera") { previous=it; setup=it }
            TextButton(exit) { Text("Exit setup") }
        }
        pending!=null -> {
            var failed by remember { mutableStateOf(false) }
            if (setup!=null && !failed) {
                LaunchedEffect(pending) {
                    try {
                        val id=model.saveMotion(pending)
                        saved=id to pending
                        model.clearCup(pending)
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { failed=true }
                }
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Hint("Saving 3D motion…")
            } else PendingCup(model,pending)
        }
        else -> {
            Hint("Verify camera calibration. Start level and still with the die hidden. Return upright and hold still for at least 0.25 s before stopping.")
            PoseCamera(model,exit)
        }
    }
}

@Composable
private fun Equipment(model: LabModel,initial: SpatialSetup,action: String,submit: (SpatialSetup)->Unit) {
    val profiles by model.profiles.collectAsStateWithLifecycle()
    var selected by remember { mutableStateOf(initial) }
    var name by rememberSaveable { mutableStateOf("") }
    var page by rememberSaveable { mutableIntStateOf(0) }
    if (page==0 && profiles.isNotEmpty()) {
        Section("Saved equipment")
        profiles.forEach { (title,value) ->
            TextButton({ selected=value; name=title }) { Text("Load · $title") }
        }
    }
    key(selected) {
        val rig=selected.rig
        var round by rememberSaveable { mutableStateOf(rig.round) }
        var filtered by rememberSaveable { mutableStateOf(selected.filtered) }
        var draws by rememberSaveable { mutableIntStateOf(selected.draws) }
        var hz by rememberSaveable { mutableIntStateOf(selected.hz) }
        val fields=rememberSaveable {
            arrayListOf(rig.widthMm,rig.heightMm,rig.wallMm,rig.edgeMm,rig.massG,
                rig.offsetXmm,rig.offsetYmm,rig.floorDepthMm,rig.rollDeg,rig.pitchDeg,rig.yawDeg,
                rig.friction,rig.restitution,rig.geometryMm,rig.materialSpread,rig.placementMm,rig.scalePercent,
                rig.tiltDeg,rig.cornerSigmaPx,selected.startMm,selected.yawDeg,selected.speedMmSec,selected.spinRadSec,
                selected.pose.top,selected.pose.front,selected.pose.right,selected.seed).map { it.toString() }.toTypedArray()
        }
        var values by rememberSaveable { mutableStateOf(fields) }
        var confirm by rememberSaveable { mutableStateOf(false) }
        fun d(i: Int)=values[i].replace(',','.').toDouble()
        val config=runCatching {
            val cup=CupRig(round,d(0),d(1),d(2),d(5),d(6),d(7),d(8),d(9),d(10),d(3),d(4),d(11),
                d(12),d(13),d(14),d(15),d(16),d(17),d(18))
            SpatialSetup(cup,DiePose(values[23].toInt(),values[24].toInt(),values[25].toInt()),
                draws,hz,values[26].toInt(),filtered,d(19),d(20),d(21),d(22))
        }.getOrNull()
        @Composable fun field(i: Int,label: String) {
            OutlinedTextField(values[i],{ input ->
                values=values.copyOf().also { it[i]=input.take(12) }
                confirm=false
            },modifier=Modifier.fillMaxWidth(),label={ Text(label) },singleLine=true,
                keyboardOptions=KeyboardOptions(keyboardType=if (i in 5..10 || i==26) KeyboardType.Text else KeyboardType.Decimal))
        }
        Panel {
            Section(listOf("1  ·  Measure inside","2  ·  Locate the tracked surface",
                "3  ·  Contact and uncertainty","4  ·  Starting faces and simulation")[page])
            when (page) {
                0 -> {
                    Hint("Replace example values with your measurements. The solver uses the inside dimensions directly.")
                    FilterChip(round,{ round=!round },label={ Text(if (round) "Cylinder · switch to square" else "Square · switch to cylinder") })
                    field(0,if (round) "Inside diameter · 55–160 mm" else "Inside width · 55–160 mm")
                    field(1,"Inside height · 50–160 mm")
                    field(2,"Wall thickness · 0–20 mm")
                    field(3,"Die edge · 12–25 mm")
                    field(4,"Die mass · 1–30 g")
                }
                1 -> {
                    Hint("Measure from the centre of the selected rectangle to the centre of the inner floor. Positive X follows the top edge to the right, Y points down the design and Z into it. Include lid thickness in depth.")
                    field(5,"Floor offset X · ±100 mm")
                    field(6,"Floor offset Y · ±100 mm")
                    field(7,"Floor depth Z · 0–220 mm")
                    Hint("For a level design aligned with the cup, leave these angles at zero. Mount corrections in target axes use Z-Y-X order, ±180°.")
                    field(8,"Mount roll · °")
                    field(9,"Mount pitch · °")
                    field(10,"Mount yaw · °")
                }
                2 -> {
                    Hint("Assumptions, not measured accuracy. Enter uniform half ranges for the simulation. Set a range to zero to hold it fixed.")
                    field(11,"Friction · 0–1")
                    field(12,"Restitution · 0–0.85")
                    field(13,"Die and cup sizes · 0–1 mm")
                    field(14,"Contact coefficients · 0–0.25")
                    field(15,"Placement per axis · 0–5 mm")
                    field(16,"Motion scale · 0–3 %")
                    field(17,"Mount angle per axis · 0–2°")
                    field(18,"Corner noise SD · 0.05–3 px")
                    Hint("Corner noise affects the local sensitivity diagnostic only. Uncertainty in placement and scale persists across each simulated motion.")
                    field(19,"Start X and Y · 0–3 mm")
                    field(20,"Die yaw · 0–45°")
                    field(21,"Initial XY speed per axis · 0–100 mm/s")
                    field(22,"Initial vertical spin · 0–5 rad/s")
                }
                else -> {
                    Hint("Check the starting faces manually. With the design upright, front faces the lower edge. Opposite faces must sum to seven.")
                    field(23,"Initial top")
                    PipScan("initial top") { values=values.copyOf().also { a -> a[23]=it.toString() }; confirm=false }
                    field(24,"Initial front")
                    PipScan("initial front") { values=values.copyOf().also { a -> a[24]=it.toString() }; confirm=false }
                    field(25,"Initial right")
                    PipScan("initial right") { values=values.copyOf().also { a -> a[25]=it.toString() }; confirm=false }
                    field(26,"Random seed · integer")
                    TextButton({ draws=when(draws) {16->32;32->64;64->128;128->256;else->16} }) { Text("Simulation runs · $draws · change") }
                    TextButton({ hz=if (hz==720) 1440 else 720 }) { Text("Minimum steps/s · $hz · change") }
                    FilterChip(filtered,{ filtered=!filtered },label={ Text(if (filtered) "Gentle smoothing · switch to raw" else "Raw positions · switch to smoothing") })
                    Hint("More runs and smaller steps take longer. Repeat before locking to assess numerical sensitivity.")
                    OutlinedTextField(name,{ name=it.take(60) },label={ Text("Optional equipment name") },singleLine=true)
                    val title=name.trim()
                    OutlinedButton({ config?.let { model.storeEquipment(title,it) } },
                        enabled=title.isNotBlank() && config!=null && title !in profiles) { Text("Save new equipment profile") }
                    if (title in profiles) {
                        Hint("Use another name to save changes as a copy.")
                        var remove by remember { mutableStateOf(false) }
                        TextButton({ remove=true }) { Text("Remove profile") }
                        if (remove) AlertDialog(onDismissRequest={ remove=false },title={ Text("Remove $title?") },
                            confirmButton={ TextButton({ model.storeEquipment(title,null); remove=false }) { Text("Remove") } },
                            dismissButton={ TextButton({ remove=false }) { Text("Cancel") } })
                    }
                    FilterChip(confirm,{ confirm=!confirm },label={ Text("Closed container, fixed camera, level start and known initial faces") })
                }
            }
            if (config==null) Hint("Check numeric ranges and face labels. Enter three distinct, adjacent faces.")
            if (page<3) Button({ page++ }) { Text("Next step") }
            else Button({ config?.let(submit) },enabled=config!=null && confirm) { Text(action) }
            if (page>0) TextButton({ page-- }) { Text("Previous step") }
        }
    }
}

@Composable
internal fun SpatialPanel(model: LabModel,id: Long,study: CameraStudy,initial: SpatialSetup?=null,changed: (CameraStudy)->Unit) {
    val capture=requireNotNull(study.capture)
    val lock=study.trial
    val saving by model.saving.collectAsStateWithLifecycle()
    var editing by remember(id) { mutableStateOf(false) }
    var setup by remember(id) { mutableStateOf(initial) }
    var preview by remember(id) { mutableStateOf<SpatialForecast?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var job by remember { mutableStateOf<Job?>(null) }
    var issue by remember { mutableStateOf("") }
    val scope=rememberCoroutineScope()
    val config=setup
    if (lock==null && editing) {
        Equipment(model,config ?: SpatialSetup(CupRig(),DiePose()),"Use this setup") {
            setup=it; preview=null; editing=false; issue=""
        }
        TextButton({ editing=false }) { Text("Cancel setup") }
        return
    }
    val result=lock?.forecast ?: preview
    if (lock==null) {
        if (config==null) {
            Button({ editing=true },Modifier.fillMaxWidth()) { Text("Predict with 3D motion") }
            return
        }
        Section("Measured motion · closed container")
        Hint("${config.draws} runs · ${config.hz} steps/s minimum · ${if (config.filtered) "smoothed" else "raw"} motion. Keep the die hidden until locked.")
        if (job!=null) {
            LinearProgressIndicator(progress={ progress },modifier=Modifier.fillMaxWidth())
            TextButton({ job?.cancel() }) { Text("Cancel simulation") }
        } else {
            Button({
                preview=null; issue=""; progress=0f
                job=scope.launch {
                    try {
                        preview=withContext(Dispatchers.Default) {
                            val context=currentCoroutineContext()
                            SpatialDice.run(study,config,progress={ progress=it },check={ context.ensureActive() })
                        }
                    } catch (e: CancellationException) { throw e }
                    catch (e: IllegalArgumentException) { issue=e.message ?: "Motion rejected." }
                    catch (_: Exception) { issue="Simulation failed. Review the recording and measurements." }
                    finally { job=null }
                }
            },enabled=!saving) { Text("Simulate measured motion") }
            TextButton({ editing=true },enabled=!saving) { Text("Edit setup") }
        }
        if (issue.isNotEmpty()) Text("Prediction withheld. $issue")
    }
    if (result==null) return
    Panel {
        Section(if (lock==null) "Simulation preview" else "Locked 3D prediction")
        Hint("${result.model} · ${result.trajectory} · ${capture.model} · ${result.calibration}")
        Hint("Generated ${stamp(result.generatedMs)} · measured ${((result.lastNs-result.firstNs)*1e-9).f()} s plus 2 s held still.")
        val r=result.setup.rig
        Hint("${if (r.round) "Cylinder" else "Square"} · ${r.widthMm} × ${r.heightMm} mm inside · die ${r.edgeMm} mm · ${result.setup.draws} runs · ≥${result.setup.hz} steps/s")
        Metric("Resolved","${result.resolved} / ${result.setup.draws}")
        Metric("Still moving",result.unsettled.toString())
        Metric("Numerical failures",result.numerical.toString())
        Metric("Containment failures",result.containment.toString())
        val p=result.probabilities
        if (p==null) Text("Withheld. Fewer than 80% settled.")
        else {
            Text(result.leader?.let { "Highest simulated share · face $it" } ?: "Tied simulated shares")
            for (i in p.indices) {
                val ci=requireNotNull(Accuracy(result.settled[i],result.resolved).wilson())
                Metric("Face ${i+1} · ${result.settled[i]} settled","${(100*p[i]).f(1)}%")
                LinearProgressIndicator(progress={ p[i].toFloat() },modifier=Modifier.fillMaxWidth())
                Hint("Raw sampling interval · ${(ci.start*100).f(1)}–${(ci.endInclusive*100).f(1)}%")
            }
            Metric("Entropy","${result.entropy!!.f()} bits")
        }
        Hint("Half-count regularized shares conditional on settling. Intervals describe finite sampling only. Tracking, material assumptions and step size may dominate. No real-roll advantage established.")
        result.comparison?.let { other ->
            Section("Numerical sensitivity")
            Hint("Same draws at ≥${other.hz} steps/s · ${other.settled.sum()} settled, ${other.unsettled} moving, ${other.numerical} numerical and ${other.containment} containment failures.")
            Hint("Face counts 1 to 6 · ${other.settled.joinToString()}")
            val change=other.distance(result)
            if (change==null) Hint("Comparison withheld because too few runs settled.")
            else Metric("Total variation",change.f(4))
            Hint("Zero means matching distributions at these two resolutions. This does not prove convergence.")
        }
        if (lock==null) {
            if (result.comparison==null && job==null) OutlinedButton({
                progress=0f
                job=scope.launch {
                    try {
                        val alt=result.setup.copy(hz=if (result.setup.hz==720) 1440 else 720)
                        val second=withContext(Dispatchers.Default) {
                            val context=currentCoroutineContext()
                            SpatialDice.run(study,alt,progress={ progress=it },check={ context.ensureActive() })
                        }
                        preview=result.compare(second)
                    } catch (e: CancellationException) { throw e }
                    catch (_: Exception) { issue="Could not compare integration rates." }
                    finally { job=null }
                }
            },enabled=!saving) { Text("Compare integration rates") }
            var hidden by remember(result) { mutableStateOf(false) }
            FilterChip(hidden,{ hidden=!hidden },label={ Text("I have not seen the outcome") })
            Button({ model.lockMotion(id,study,result,changed) },enabled=hidden && !saving && job==null) {
                Text(if (p==null) "Lock abstention" else "Lock 3D prediction")
            }
        } else {
            Hint("Locked ${stamp(lock.lockedMs)} · self-reported before reveal")
            if (lock.result==null) {
                var face by rememberSaveable { mutableIntStateOf(0) }
                Text("Reveal now. Enter the actual upward face once.")
                PipScan("revealed top") { face=it }
                Row { (1..6).forEach { i ->
                    TextButton({ face=i },Modifier.weight(1f),contentPadding=PaddingValues(0.dp)) { Text(i.toString()) }
                } }
                Button({ model.revealMotion(id,face,changed) },enabled=face!=0 && !saving) { Text("Confirm outcome · ${if (face==0) "choose" else face}") }
            } else {
                Metric("Observed top",lock.result.toString())
                lock.score?.let {
                    Metric("Brier score",it.brier.f(4))
                    Metric("Log loss",it.logLoss.f(4))
                    Hint("Uniform reference · Brier 0.8333, log loss 1.7918. Lower is better. One trial cannot establish accuracy.")
                }
            }
        }
    }
}
