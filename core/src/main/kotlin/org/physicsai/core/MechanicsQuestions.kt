package org.physicsai.core

import java.math.BigDecimal
import kotlin.math.roundToInt

data class SweepPoint(val input: Double, val readings: List<Reading>)
data class Sweep(val dial: Dial, val points: List<SweepPoint>) {
    val outputs = points.flatMap { it.readings }.map { it.name to it.unit }.distinct()
    fun values(output: Pair<String,String>) = points.map { p ->
        p.readings.singleOrNull { it.name==output.first && it.unit==output.second }?.value
    }
}

fun Dial.display(value: Double): String =
    if (id=="shape") rollingBodies[value.toInt()] else "$value $unit".trimEnd()

fun Dial.instruction() = if (id=="shape") "shape 0 (sphere), 1 (cylinder) or 2 (hoop)"
    else "$id · $min to $max $unit · step ${1.0/precision}"

private fun MechanicsSetup.changed(dial: Dial, n: Double) = copy(parameters=parameters+(dial.id to n))

/** Restrict the independent variable to the control grid and joint model constraints.
 * Each point runs the original solver. Keep only scalar output, including missing readings. */
internal fun MechanicsSetup.sweep(dial: Dial): Sweep {
    require(dial in kind.dials)
    val scale = dial.precision
    val start = if (kind==Mechanism.BOUNCE && dial.id=="drop") maxOf(dial.min,get("rebound")) else dial.min
    val end = if (kind==Mechanism.BOUNCE && dial.id=="rebound") get("drop") else dial.max
    val lo = kotlin.math.ceil(start*scale-1e-9).toInt()
    val hi = kotlin.math.floor(end*scale+1e-9).toInt()
    val values = (0..10).map { (lo+(hi-lo)*it/10.0).roundToInt()/scale.toDouble() }.distinct()
    return Sweep(dial,values.filter { it in start..end }.map { value ->
        SweepPoint(value,changed(dial,value).simulate().readings)
    })
}

private val edit = Regex("""(?i:(?:what if |change |set )?([a-z]+)\s*(?:is|to|=)?\s*)(-?\d+(?:\.\d+)?)\s*([^?]*)\??""")

private fun MechanicsSetup.comparison(before: MechanicsSetup, heading: String): String {
    val a = before.simulate()
    val b = simulate()
    val keys = (a.readings+b.readings).map { it.name to it.unit }.distinct()
    val changes = kind.dials.filter { before[it.id]!=get(it.id) }.joinToString("\n") {
        "${it.label}  ${it.display(before[it.id])} → ${it.display(get(it.id))}"
    }
    return buildString {
        appendLine(heading)
        if (changes.isNotEmpty()) appendLine(changes)
        appendLine("${a.finding} → ${b.finding}")
        for ((name,unit) in keys) {
            fun MechanicsResult.value() = readings.singleOrNull { it.name==name && it.unit==unit }
                ?.let { "${it.value.show(5)} $unit".trimEnd() } ?: "unavailable"
            appendLine("$name  ${a.value()} → ${b.value()}")
        }
    }.trimEnd()
}

internal fun MechanicsSetup.tool(question: String, original: MechanicsSetup): Reply? {
    val dials = kind.dials
    val help = "Use one input with its exact unit, or type sweep and the input name. Choose from ${dials.joinToString { it.id }}."
    if (question.startsWith("sweep",ignoreCase=true)) {
        val dial = dials.singleOrNull { question.equals("sweep ${it.id}",ignoreCase=true) }
            ?: return Reply("Choose an input",help)
        val result = sweep(dial)
        if (result.points.size<2) return Reply("No variation","The other inputs limit this control to a single value. Change them first.")
        return Reply("Parameter sweep","${result.points.size} simulations vary ${dial.label.lowercase()}. Other inputs keep their current values. Missing results stay blank.",sweep=result)
    }
    if (question.any { it.isDigit() }) {
        val m = edit.matchEntire(question) ?: return Reply("Check the input",help)
        val (key,raw,units) = m.destructured
        val dial = dials.singleOrNull { it.id.equals(key,ignoreCase=true) }
            ?: return Reply("Choose an input",help)
        val unit = units.trim()
        val matches = unit==dial.unit || when(dial.unit) {
            "°" -> unit in listOf("degrees","deg")
            "% of width" -> unit=="%"
            "×" -> unit=="x"
            else -> unit==dial.unit.replace("²","2").replace("·","*")
        }
        if (!matches) return Reply("Check the units",dial.instruction())
        val number = BigDecimal(raw)
        val n = number.toDouble()
        if (n !in dial.min..dial.max || (number*dial.precision.toBigDecimal()).stripTrailingZeros().scale()>0)
            return Reply("Check the range and step",dial.instruction())
        val next = try { changed(dial,n) } catch (_: IllegalArgumentException) {
            return Reply("Check the heights","The first rebound cannot exceed the drop height.")
        }
        return Reply("Mechanics what-if",next.comparison(this,"Previous → new simulation"),mechanics=next)
    }
    if (this!=original) when(LocalQuestions.infer(question)) {
        Question.COMPARE -> return Reply("Comparison",comparison(original,"Original → current simulation"))
        Question.SUMMARY -> {
            val result = simulate()
            return Reply("Result",result.finding+"\n"+result.readings.joinToString("\n") {
                "${it.name}  ${it.value.show(5)} ${it.unit}"
            })
        }
        Question.NEXT -> return Reply("Follow-up","Try sweep ${dials.first().id} to vary only ${dials.first().label.lowercase()} around this setup.")
        else -> Unit
    }
    return null
}
