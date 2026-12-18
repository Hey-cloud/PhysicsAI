package org.physicsai.lab.ui

import android.os.Build
import android.os.PowerManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.physicsai.core.*

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SensitivityPanel(original: DiceForecast) {
    var setting by remember(original) { mutableStateOf(DiceSensitivity.RATE) }
    var result by remember(original) { mutableStateOf<SensitivityResult?>(null) }
    var failed by remember(original) { mutableStateOf(false) }
    var job by remember(original) { mutableStateOf<Job?>(null) }
    val scope = rememberCoroutineScope()
    val c = original.config
    val other = requireNotNull(setting.alternative(c))
    Section("Retrospective sensitivity")
    Hint("Compare one change with the saved lock. The same seed reuses shared starting draws. No outcome is used. This calculation cannot change a prediction or its score.")
    FlowRow(horizontalArrangement=Arrangement.spacedBy(6.dp)) {
        for (s in DiceSensitivity.entries) FilterChip(setting==s,{
            setting=s
            result=null
            failed=false
        },label={ Text(s.label) },enabled=job==null && s.alternative(c)!=null)
    }
    Metric("Original → replay","${setting.describe(c)} → ${setting.describe(other)}")
    if (job==null) {
        OutlinedButton({
            failed=false
            result=null
            job=scope.launch {
                try {
                    result=withContext(Dispatchers.Default) {
                        val ctx=currentCoroutineContext()
                        setting.compare(original) { ctx.ensureActive() }
                    }
                } catch (cancel: CancellationException) { throw cancel }
                catch (_: RuntimeException) { failed=true }
                finally { job=null }
            }
        },Modifier.fillMaxWidth()) { Text("Compare simulation") }
    } else {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        TextButton({ job?.cancel() }) { Text("Cancel comparison") }
    }
    if (failed) Hint("Unable to replay these settings. The saved result is unchanged.")
    result?.let { r ->
        val alt = r.alternative
        Metric("Replay settled","${alt.resolved} / ${alt.config.count}")
        val tv = r.totalVariation
        if (tv==null) Hint("Comparison withheld because fewer than 80% settled in at least one run.")
        else {
            Metric("Total variation","${(100*tv).f(2)}%")
            Hint("Zero means identical conditional shares. A small change in one comparison cannot establish convergence or field accuracy.")
            val p = requireNotNull(original.probabilities)
            val q = requireNotNull(alt.probabilities)
            for (i in 0..5) Metric("Face ${i+1}","${(100*p[i]).f(1)}% → ${(100*q[i]).f(1)}%")
        }
    }
}

@Composable
internal fun PowerGuidance(config: DiceConfig?,useLight: ()->Unit) {
    val power = LocalContext.current.getSystemService(PowerManager::class.java)
    val saving = power?.isPowerSaveMode
    val status = if (Build.VERSION.SDK_INT>=29) power?.currentThermalStatus else null
    val warm = Build.VERSION.SDK_INT>=29 && status!=null && status>=PowerManager.THERMAL_STATUS_MODERATE
    val battery = when (saving) { true -> "Saver on"; false -> "Saver off"; null -> "Saver unknown" }
    val heat = when {
        status==null -> "thermal state unknown"
        warm -> "moderate or higher thermal load"
        else -> "low thermal load"
    }
    Hint("$battery · $heat at setup. A longer run or finer step increases the work.")
    if (config!=null) {
        val steps = (kotlin.math.ceil(config.path.duration*config.hz).toLong()+2*config.hz)*config.count
        Metric("Maximum cube steps",steps.toString())
        if (saving==true || warm) Hint("Consider the light setting or wait for the device to cool. Fewer draws increase sampling uncertainty.")
        if (config.count!=32 || config.hz!=720) {
            TextButton(useLight) { Text("Use 32 draws at 720 Hz") }
        }
    }
}
