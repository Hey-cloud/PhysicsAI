package org.physicsai.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import kotlin.math.abs
import kotlinx.serialization.json.*

/** Only accept derived studies. The file never supplies a local timestamp, title or lock. */
object StudyExchange {
    const val LIMIT = 512 * 1024

    fun read(stream: InputStream, check: () -> Unit = {}): LearningStudy {
        val root = boundedDocument(stream,check)
        require(root.getValue("schema").jsonPrimitive.int in 6..9)
        val fields = root.getValue("study").jsonObject
        val cases = fields.getValue("rows").jsonArray
        require(cases.size in LearningStudy.MIN..TrainingPool.MAX)
        val study = Json.decodeFromJsonElement<LearningStudy>(fields)
        require(study.rows.all { row -> row.inputs.probabilities.all { it >= 1e-9 } })
        return study
    }

    internal fun boundedDocument(stream: InputStream, check: () -> Unit): JsonObject {
        val data = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            check()
            val n = stream.read(buf)
            if (n < 0) break
            require(n > 0 && data.size() + n <= LIMIT)
            data.write(buf,0,n)
        }
        val text = data.toByteArray().decodeToString(throwOnInvalidSequence = true)
        // Bound nesting before invoking a recursive JSON parser, including for ignored fields.
        var level = 0
        var quoted = false
        var escape = false
        for (c in text) {
            if (escape) escape = false
            else if (quoted && c == '\\') escape = true
            else if (c == '"') quoted = !quoted
            else if (!quoted && (c == '[' || c == '{')) require(++level <= 10)
            else if (!quoted && (c == ']' || c == '}')) require(--level >= 0)
        }
        require(!quoted && level == 0)
        return Json.parseToJsonElement(text).jsonObject
    }

    /** Explicit local refit checks internal consistency, never authorship or outcome truth. */
    fun verify(study: LearningStudy, check: () -> Unit = {}): LearningStudy {
        val rebuilt = LearningStudy.fit(TrainingPool(study.rows,study.audit,study.synthetic),study.cohort,check)
        fun agrees(a: List<Double>, b: List<Double>) =
            a.size == b.size && a.indices.all { abs(a[it]-b[it]) <= 1e-9 }
        require(rebuilt.model.penalty == study.model.penalty &&
            agrees(rebuilt.model.weights,study.model.weights) &&
            agrees(rebuilt.validationLosses,study.validationLosses))
        return study
    }
}

enum class Lighting(val label: String) {
    UNKNOWN("Unspecified"), DIM("Dim"), EVEN("Even"), GLARE("Glare"), MIXED("Mixed")
}

/** Metadata for stratified evaluation only. Excluded from the model design. */
@kotlinx.serialization.Serializable
data class CaptureConditions(val light: Lighting, val similarity: Double, val sampleHz: Double) {
    init {
        require(similarity in Motion.MIN_MATCH..1.0 && sampleHz in 0.1..10001.0)
    }
    companion object {
        fun of(t: DiceTrial): CaptureConditions {
            val path = t.forecast.config.path
            return CaptureConditions(t.light,requireNotNull(path.meanMatch),(path.points.size-1)/path.duration)
        }
    }
}
