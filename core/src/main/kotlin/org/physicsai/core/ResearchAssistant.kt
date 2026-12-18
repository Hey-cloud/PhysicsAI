package org.physicsai.core

import java.util.Locale
import kotlin.math.*

enum class Question(val prompt: String, val examples: List<String>) {
    SUMMARY("Summarize results",listOf("summarize my experiment","summary","explain results","what happened",
        "what did we measure","interpret findings","what does this mean","tell me about this trial","result","observations")),
    LIMITS("What is uncertain?",listOf("uncertainty","limitations","how confident is this","accuracy","what could go wrong",
        "how reliable","error sources","trust prediction","what is missing","why withheld","is this guaranteed","unknown")),
    METHOD("Explain the math",listOf("formula","equation","how does this work","explain calculation","method","how calculated",
        "show math","what physics model","how did you get that","why","explain theory","how is it computed")),
    NEXT("Plan a follow-up",listOf("next experiment","what should I try next","suggest improvements","controlled experiment",
        "how to test this","repeat trial","how to improve","follow up","give me a plan","recommendations")),
    CHECK("How do I calibrate?",listOf("calibration","calibrate camera","troubleshooting","fix my setup",
        "how do I set up","missing measurements","what should I check","tracking problem","what do I need")),
    COMPARE("Compare predictions",listOf("compare models","which is better","which won","compare forecasts",
        "difference between predictions","compare scores","beat chance","compare baselines","does correction help"))
}

/** Local short-text retrieval. Vectorize the example questions with log inverse document frequency.
 * Nearest-neighbour scores select a tool. They are never interpreted as prediction confidence. */
internal object LocalQuestions {
    private val stop = setOf("a","an","the","my","this","these","we","me","please","can","could","you",
        "that","is","it","do","of","what","i","how","to","are","did","in","and","for","with","does")
    private val token = Regex("[a-z]+")
    private fun words(q: String) = token.findAll(q.lowercase(Locale.ROOT)).map { it.value }
        .filterNot { it in stop }.toSet()
    private val corpus = Question.entries.flatMap { q -> (q.examples+q.prompt).map { q to words(it) } }
    private val idf = corpus.flatMap { it.second }.groupingBy { it }.eachCount()
        .mapValues { 1+ln((1.0+corpus.size)/(1.0+it.value)) }
    private fun norm(set: Set<String>) = sqrt(set.sumOf { (idf[it] ?: 4.0).pow(2) })
    private val index = corpus.groupBy { it.first }.mapValues { (_,docs) ->
        docs.map { (_,terms) -> terms to norm(terms) }
    }
    fun infer(question: String): Question? {
        val terms = words(question)
        if (terms.isEmpty()) return null
        val magnitude = norm(terms)
        val matches = index.mapValues { (_,docs) ->
            docs.maxOf { (doc,length) ->
                if (doc.isEmpty()) 0.0 else doc.sumOf { if (it in terms) idf.getValue(it).pow(2) else 0.0 }/(length*magnitude)
            }
        }.entries.sortedByDescending { it.value }
        val best = matches.first()
        return best.key.takeIf { best.value >= .49 && best.value-matches[1].value >= .055 }
    }
}

data class ResearchBrief(val source:String,val result:String,val assumptions:String,
                         val method:String,val next:String,val check:String,val comparison:String?=null,
                         val launch: Launch?=null, val mechanics: MechanicsSetup?=null)

data class Reply(val heading:String,val text:String,val scenario: Launch? = null,
                 val mechanics: MechanicsSetup? = null, val sweep: Sweep? = null)

interface ResearchProvider {
    val model: String
    fun answer(brief: ResearchBrief, question: String, scenario: Launch? = null, mechanics: MechanicsSetup? = null): Reply
}

internal fun Double.show(n: Int=3) = String.format(Locale.US,"%.${n}f",this)

object OfflineResearch : ResearchProvider {
    override val model = "question-retrieval/2"
    private val command = Regex("""(?:what if |set |change )?(speed|angle|height|gravity)\s*(?:=|to|is)?\s*(\d+(?:\.\d+)?)\s*([a-z0-9/²°]*)[?]?""")
    private val help = "Try speed 15 m/s, angle 30 degrees, height 2 m or gravity 9.81 m/s². Change one input at a time."

    override fun answer(brief: ResearchBrief, question: String, scenario: Launch?, mechanics: MechanicsSetup?): Reply {
        if (question.length > 240) return Reply("Shorten the question","Ask one short question at a time.")
        val q = question.trim().lowercase(Locale.ROOT)
        brief.mechanics?.let { original ->
            val current = mechanics?.takeIf { it.kind==original.kind } ?: original
            current.tool(question.trim(),original)?.let { return it }
        }
        val active = scenario ?: brief.launch
        if (brief.launch != null && active != null && q.any { it.isDigit() }) {
            val m = command.matchEntire(q) ?: return Reply("Check the input",help)
            val (kind,value,unit) = m.destructured
            val number = value.toDoubleOrNull() ?: return Reply("Check the number",help)
            val permitted = when(kind) {
                "speed" -> listOf("m/s")
                "angle" -> listOf("°","degrees","deg")
                "gravity" -> listOf("m/s²","m/s2")
                else -> listOf("m")
            }
            if (unit !in permitted) return Reply("Check the units",help)
            val new = try {
                when(kind) {
                    "speed" -> active.copy(speed=number)
                    "angle" -> active.copy(degrees=number)
                    "gravity" -> active.copy(gravity=number)
                    else -> active.copy(height=number)
                }
            } catch (_: IllegalArgumentException) {
                return Reply("Outside simulation limits","Use 0–100 m/s, 0–90 degrees, 0–100 m or 0.1–30 m/s².")
            }
            return Reply("What-if simulation",describe(new)+" Range changed by ${(new.range-active.range).show()} m from the preceding scenario. The original is unchanged.",new)
        }
        val topic = LocalQuestions.infer(q)
            ?: return Reply("I can’t match that question","Ask about the result, method, uncertainty, calibration, comparison or a follow-up experiment.")
        return when(topic) {
            Question.SUMMARY -> Reply("Result",if (active!=null) describe(active) else brief.result)
            Question.LIMITS -> Reply("Uncertainty",brief.assumptions)
            Question.METHOD -> Reply("Method",brief.method)
            Question.NEXT -> Reply("Follow-up",brief.next)
            Question.CHECK -> Reply("Setup check",brief.check)
            Question.COMPARE -> Reply("Comparison",if (scenario!=null && brief.launch!=null)
                "Original range ${brief.launch.range.show()} m. Current scenario ${scenario.range.show()} m. Both assume vacuum flight."
                else brief.comparison ?: "There is no matched baseline in this experiment. Repeat with one controlled change and the same measurement procedure.")
        }
    }
    fun describe(p: Launch) = "At ${p.speed.show()} m/s and ${p.degrees.show()}° from ${p.height.show()} m with gravity ${p.gravity.show()} m/s², the simulated flight lasts ${p.flight.show()} s. Range ${p.range.show()} m. Peak height ${p.peak.show()} m."
}
