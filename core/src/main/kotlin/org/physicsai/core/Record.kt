package org.physicsai.core

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Stable payload for Room and export. Times in a track share the camera time base. */
@Serializable
data class Record(
    val title: String,
    val notes: String,
    val createdMs: Long,
    val track: Track? = null,
    val shot: Shot? = null,
    val schema: Int = 9,
    val ruler: Ruler? = null,
    val collision: SavedTrial? = null,
    val gap: GapStudy? = null,
    val dice: DiceTrial? = null,
    val mechanics: MechanicsSetup? = null,
    val study: LearningStudy? = null,
    val importedStudy: Boolean = false,
    val scene: TwinScene? = null,
    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    @kotlinx.serialization.EncodeDefault(kotlinx.serialization.EncodeDefault.Mode.NEVER)
    val cameraStudy: CameraStudy? = null
) {
    init {
        require(schema in 1..11 && title.isNotBlank() && title.length <= 100 && notes.length <= 4000)
        require((schema>=10)==(cameraStudy!=null))
        if (cameraStudy!=null) require(schema==cameraStudy.schema)
        require(!importedStudy || (study != null && schema >= 7))
        if (schema < 9 && dice != null) {
            val f = dice.forecast
            require(f.config.model != DiceSimulation.EXTENDED && f.observation==null && f.generatedMs==null)
        }
        if (schema < 7) {
            require(dice == null || (dice.light == Lighting.UNKNOWN && dice.comparison?.imported != true))
            require(study == null || study.rows.all { it.conditions == null })
        }
        require(schema >= 5 || track?.marks.isNullOrEmpty())
        require(schema >= 9 || track==null || (track.tracker!=GuidedTracker.ID && track.samples.none { it.quality!=null }))
        require(schema >= 5 || dice == null || dice.forecast.config.model == DiceSimulation.LEGACY)
        require(listOfNotNull(track, shot, ruler, collision, gap, dice, mechanics, study, scene, cameraStudy).size <= 1)
        require(scene == null || schema >= 7)
        require(schema >= 8 || scene == null || scene.bodies.all { it.parent==null })
        require(study == null || schema >= 6)
        require(dice?.comparison == null || schema >= 6)
        require(mechanics == null || schema >= 5)
        require(dice == null || (schema >= 4 && dice.lockedMs == createdMs))
        require(gap == null || schema >= 3)
        require(schema >= 4 || gap?.followUps.isNullOrEmpty())
        require(schema >= 2 || (ruler == null && collision == null))
        require(schema >= 3 || collision == null || collision.config.model == Arena.LEGACY)
    }

    val category get() = when {
        cameraStudy?.trial!=null -> "3D dice"
        cameraStudy?.capture!=null -> "3D cup track"
        cameraStudy!=null -> "Camera calibration"
        scene != null -> "Digital twin"
        importedStudy -> if (study!!.synthetic) "Imported example" else "Imported study"
        study != null -> if (study.synthetic) "Example study" else "Learning study"
        mechanics != null -> "Mechanics"
        dice != null -> "Dice"
        gap != null -> "Hidden motion"
        track != null -> "Observation"
        shot != null -> "Simulation"
        ruler != null -> "Measurement"
        collision != null -> "Collision"
        else -> "Field note"
    }

    /** Explicit storage-only path. Exports never include camera pixels. */
    fun encodeForStorage(): String = format.encodeToString(serializer(), this)
    fun encode(): String = if (track?.frames.isNullOrEmpty()) encodeForStorage()
        else copy(track = track?.copy(frames = emptyList())).encodeForStorage()
    companion object {
        private val format = Json { encodeDefaults = true }
        fun read(text: String) = format.decodeFromString(serializer(), text)
    }
}

@Serializable
data class SavedTrial(
    val config: Arena,
    val impacts: Int,
    val firstDiskContactSec: Double?,
    val initialEnergyJ: Double,
    val endEnergyJ: Double
) {
    constructor(trial: Trial) : this(trial.config, trial.impacts.size,
        trial.impacts.firstOrNull { it.contact == Contact.DISKS }?.seconds,
        trial.frames.first().energy(trial.config), trial.frames.last().energy(trial.config))
}

@Serializable
data class Shot(
    val speed: Double, val degrees: Double, val height: Double, val gravity: Double,
    val flight: Double, val range: Double, val peak: Double,
    val model: String = Launch.MODEL
) {
    constructor(p: Launch) : this(p.speed, p.degrees, p.height, p.gravity, p.flight, p.range, p.peak)
}

@Serializable
data class Track(
    val samples: List<Observation>,
    val widthPx: Int, val heightPx: Int,
    val camera: String,
    val calibration: Calibration?,
    val termination: String,
    val forecast: SavedForecast?,
    val model: String = Motion.MODEL,
    val tracker: String = "zncc17/1",
    val phoneSync: Boolean = false,
    val gyroSync: Boolean = false,
    val captureStartMs: Long? = null,
    val frames: List<GrayFrame> = emptyList(),
    val searchEnabled: Boolean = false,
    val returnCandidate: Observation? = null,
    val marks: List<Observation> = emptyList()
) {
    init {
        require(samples.size in 1..600 && widthPx > 0 && heightPx > 0)
        if (marks.isNotEmpty()) {
            require(!searchEnabled && marks.size == samples.size)
            require(marks.indices.all { i ->
                val mark = marks[i]
                mark.ns == samples[i].ns && mark.correlation in Motion.MIN_MATCH..1.0 &&
                    mark.position.x in 0.0..widthPx.toDouble() && mark.position.y in 0.0..heightPx.toDouble() &&
                    mark.phone == null && mark.gyro == null
            })
        }
        returnCandidate?.let {
            require(searchEnabled && forecast == null && it.ns > samples.last().ns)
            require(it.ns - samples.last().ns <= 1_000_000_000L && it.correlation in .92..1.0)
            require(it.position.x in 0.0..widthPx.toDouble() && it.position.y in 0.0..heightPx.toDouble())
            require(it.phone == null && it.gyro == null)
        }
        require(frames.size <= GrayFrame.LIMIT && frames.all { it.sampleIndex in samples.indices })
        require(frames.zipWithNext().all { (a, b) ->
            samples[b.sampleIndex].ns - samples[a.sampleIndex].ns >= GrayFrame.PERIOD_NS
        })
        require(samples.all { it.position.finite && it.correlation in Motion.MIN_MATCH..1.0 && it.ns >= 0 })
        require(samples.zipWithNext().all { (a,b) -> b.ns > a.ns })
        require(samples.all { s -> s.phone?.let {
            phoneSync && it.valid && kotlin.math.abs(it.ns - s.ns) <= SensorSync.MAX_SKEW_NS
        } ?: true })
        require(samples.all { s -> s.gyro?.let {
            gyroSync && it.valid && kotlin.math.abs(it.ns - s.ns) <= SensorSync.MAX_SKEW_NS
        } ?: true })
    }
}

@Serializable
data class SavedForecast(
    val at: Point, val vx: Double, val vy: Double, val rmsPx: Double,
    val count: Int, val spanS: Double, val horizonS: Double = Motion.HORIZON
) {
    constructor(f: Estimate.Forecast) : this(f.at, f.vx, f.vy, f.rmsPx, f.count, f.spanS)
}
