package org.physicsai.lab.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.physicsai.core.*

private fun Double.percent() = "${(this*100).f(1)}%"
private fun Accuracy.display() = fraction?.let { "$hits / $total · ${it.percent()}" } ?: "No unique result"

@Composable
internal fun FaceCounts(counts: List<Int>) {
    val max = counts.max().coerceAtLeast(1)
    val color = MaterialTheme.colorScheme.primary
    Column(Modifier.fillMaxWidth(),verticalArrangement = Arrangement.spacedBy(5.dp)) {
        for ((i,n) in counts.withIndex()) {
            Row(Modifier.fillMaxWidth(),verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${i+1}",Modifier.width(24.dp))
                Canvas(Modifier.weight(1f).height(9.dp)) {
                    drawRect(color.copy(alpha = .13f))
                    drawRect(color,size = Size(size.width*n/max,size.height))
                }
                Text(n.toString())
            }
        }
    }
}

@Composable
internal fun StudyReport(study: LearningStudy) {
    SourcePanel(study.synthetic)
    val result by produceState<Evaluation?>(null,study) {
        value = withContext(Dispatchers.Default) { Evaluation(study) }
    }
    val report = result
    if (report == null || report.study != study) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
        return
    }
    Section("Held-out comparison")
    Hint("${study.cohort.title} · ${study.trainEnd} training · ${study.testStart-study.trainEnd} validation · ${study.test.size} test")
    ScoreChart(report)
    Hint("Shorter bars mean lower Brier loss. All methods use the same test rows. These are retrospective scores, not live predictions.")
    PredictorPanel(report)
    Trends(report)
    StudyDiagnostics(report)
    Panel {
        Section("Model version")
        Text(study.versionId,fontFamily = FontFamily.Monospace)
        Hint("${study.model.version} · ${study.protocol}")
        Metric("Selected penalty",study.model.penalty.f(2))
        Hint("The penalty limits how far the model can move from the original scores. Selection uses the lowest validation log loss.")
        for ((i,p) in DiceFit.penalties.withIndex()) {
            Metric("Penalty ${p.f(2)}",study.validationLosses[i].f(4))
        }
        Hint("This fit never replaces the physics model. Compare versions on the same untouched trials. A small test sample or repeated model selection can give a misleading lead.")
    }
}

@Composable
private fun ScoreChart(report: Evaluation) {
    val biggest = report.models.values.maxOf { it.brier }.coerceAtLeast(.0001)
    Surface(color = Ink,contentColor = Color.White,shape = RoundedCornerShape(20.dp)) {
        Column(Modifier.padding(18.dp),verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Mean Brier loss",style = MaterialTheme.typography.titleLarge)
            for ((type,model) in report.models) {
                Row(Modifier.fillMaxWidth(),horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(type.title)
                    Text(model.brier.f(4),color = Mint)
                }
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    drawRect(Color.White.copy(.12f))
                    drawRect(if (type == Predictor.FIT) Apricot else Mint,
                        size = Size(size.width*(model.brier/biggest).toFloat(),size.height))
                }
            }
            Text("Uniform guessing · expected hit rate 16.67%",color = Mint,style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PredictorPanel(report: Evaluation) {
    var type by rememberSaveable { mutableStateOf(Predictor.FIT) }
    val score = report.models.getValue(type)
    var details by rememberSaveable { mutableStateOf(false) }
    Panel {
        Section("Inspect scores")
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Predictor.entries.forEach { item ->
                FilterChip(type == item,{ type = item },label = { Text(item.title) })
            }
        }
        Hint(when (type) {
            Predictor.FIT -> "A learned correction to the original six probabilities."
            Predictor.LOCK -> if (report.study.synthetic) "Generated example scores." else "The original probabilities locked before outcome entry."
            Predictor.HISTORY -> "Training face frequencies with half a count added per face. The leader is the training majority when unique."
            Predictor.UNIFORM -> "Equal reference probability for every face. All faces tie."
        })
        Metric("Top face",score.topOne.display())
        score.topOne.wilson()?.let {
            Metric("95% interval","${it.start.percent()} – ${it.endInclusive.percent()}")
            Hint("Wilson interval for unique top choices. Assumes independent trials. It cannot correct selection bias.")
        }
        Metric("Top two",score.topTwo.display())
        Metric("Top two coverage","${score.topTwo.total} of ${score.predictions.size}")
        Metric("Top three",score.topThree.display())
        Metric("Mean Brier",score.brier.f(4))
        Metric("Mean log loss",score.logLoss.f(4))
        Metric("Mean entropy","${score.entropy.f(3)} bits")
        Hint("Ties at a ranking boundary are excluded from that hit rate. Losses include every test row. Lower loss is better.")
        TextButton({ details = !details }) { Text(if (details) "Hide diagnostics" else "Calibration and errors") }
        if (details) {
            Reliability(score)
            Section("Face bias check")
            Hint("Average predicted share minus observed frequency, in percentage points. Positive values mean overestimation here. Small samples can produce large differences.")
            report.faceGaps(type).forEachIndexed { index,gap ->
                Metric("Face ${index+1}","${(100*gap).f(2)} pp")
            }
            Section("Confusion matrix")
            Hint("Rows are recorded faces. Columns are predicted faces. T means a tied lead.")
            Matrix(score.matrix)
        }
    }
}

@Composable
private fun Reliability(score: ModelReport) {
    Section("Reliability")
    val error = score.calibrationError
    if (error == null) {
        Hint("No unique lead for a confidence check.")
        return
    }
    Metric("Mean calibration gap",error.percent())
    Hint("Horizontal axis shows mean top probability. Vertical axis shows the observed hit rate. Both run from 0 to 100%. The diagonal marks perfect agreement.")
    Canvas(Modifier.fillMaxWidth().height(164.dp).background(Ink,RoundedCornerShape(14.dp)).semantics {
        contentDescription = "Reliability plot. Exact bin values follow."
    }) {
        val side = size.minDimension-26.dp.toPx()
        fun point(x: Double,y: Double) = center+Offset((x-.5).toFloat()*side,(.5-y).toFloat()*side)
        for (i in 0..5) {
            val v = i/5.0
            drawLine(Mint.copy(.2f),point(.0,v),point(1.0,v),1.dp.toPx())
            drawLine(Mint.copy(.2f),point(v,.0),point(v,1.0),1.dp.toPx())
        }
        drawLine(Mint,point(.0,.0),point(1.0,1.0),2.dp.toPx())
        for (bin in score.bins.filter { it.count>0 }) {
            val p = point(bin.confidence,bin.observed)
            drawCircle(Apricot,5.dp.toPx(),p)
            drawCircle(Ink,5.dp.toPx(),p,style=Stroke(1.dp.toPx()))
        }
    }
    Hint("Each nonempty bin lists mean probability and observed hit rate.")
    score.bins.filter { it.count>0 }.forEach {
        Metric("${it.lower}–${it.lower+20}% · n=${it.count}","${it.confidence.percent()} / ${it.observed.percent()}")
    }
}

@Composable
private fun Matrix(values: List<List<Int>>) {
    val cells = listOf("1","2","3","4","5","6","T")
    Row {
        Text(" ",Modifier.weight(1f))
        cells.forEach { Text(it,Modifier.weight(1f)) }
    }
    values.forEachIndexed { i,row ->
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {
            contentDescription = "Face ${i+1}. "+row.mapIndexed { j,n -> "${cells[j]} predicted $n times" }.joinToString(". ")
        }) {
            Text("${i+1}",Modifier.weight(1f))
            row.forEachIndexed { j,n ->
                Text(n.toString(),Modifier.weight(1f),color = if (i==j) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun Trends(report: Evaluation) {
    var open by rememberSaveable { mutableStateOf(false) }
    Panel {
        TextButton({ open = !open }) { Text(if (open) "Hide trends" else "Show test trends") }
        if (open) {
            Section("Earlier to later")
            Hint("Mean Brier loss, fitted in orange and original in green. The vertical scale runs from 0 to 2. Each block contains distinct test rows in order.")
            val windows = report.trends
            Canvas(Modifier.fillMaxWidth().height(142.dp).background(Ink,RoundedCornerShape(16.dp)).semantics {
                contentDescription = "Brier losses over test rows. Each block is listed below."
            }) {
                val w = size.width / windows.size
                val h = size.height - 24.dp.toPx()
                for ((i,s) in windows.withIndex()) {
                    listOf(s.fit.brier,s.original.brier).forEachIndexed { j,loss ->
                        val bh = h*loss.toFloat()/2f
                        drawRect(if (j==0) Apricot else Mint,
                            Offset(w*(i+.2f+.32f*j),h+12.dp.toPx()-bh),Size(w*.27f,bh))
                    }
                }
            }
            for (s in windows) {
                Section("Test rows ${s.first}–${s.last}")
                Metric("Brier · fit / original","${s.fit.brier.f(4)} / ${s.original.brier.f(4)}")
                Metric("Fitted hits",s.fit.topOne.display())
                Metric("Original hits",s.original.topOne.display())
            }
            Hint("Only unique leaders count as hits or misses. Changes between small blocks can be random.")
        }
    }
}

@Composable
private fun StudyDiagnostics(report: Evaluation) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Panel {
        Section("Data quality")
        Metric("Outside training range","${report.outside} / ${report.study.test.size}")
        Hint("Checks the vessel and model combination, peak speed and duration. Passing these checks cannot establish that a setup is familiar.")
        Metric("Face distribution shift",report.labelShift.percent())
        Hint("Total variation between training and test face counts after normalization. Small sets can differ by chance.")
        Metric("Starting face hits",report.initial.display())
        TextButton({ expanded = !expanded }) { Text(if (expanded) "Hide groups" else "Compare groups") }
        if (expanded) {
            Section("Training faces")
            FaceCounts(report.trainLabels)
            Section("Test faces")
            FaceCounts(report.testLabels)
            Section("Test results by group")
            if (!report.study.synthetic) Hint("Lighting is self-reported. Average tracking similarity and position sample rate describe the recording. Neither measures camera accuracy.")
            Hint("Mean Brier loss for fitted / original probabilities. Rows can appear in more than one group.")
            for (group in report.slices) Metric("${group.name} · n=${group.count}",
                "${group.fitted.f(4)} / ${group.original.f(4)}")
        }
    }
}
