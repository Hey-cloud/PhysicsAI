package org.physicsai.lab.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.physicsai.core.Record
import org.physicsai.core.CameraStudy
import org.physicsai.core.SpatialForecast
import org.physicsai.core.SpatialTrial
import org.physicsai.core.SpatialPath
import org.physicsai.core.SpatialSetup
import kotlinx.serialization.json.Json
import kotlinx.serialization.encodeToString
import org.physicsai.core.CupPath
import org.physicsai.core.DiceObservation
import org.physicsai.core.DiceTrial
import org.physicsai.core.proposeComparison

@Entity(tableName = "experiments", indices = [Index("createdMs","id"), Index("category","id")])
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val category: String, val createdMs: Long, val payload: String,
    @ColumnInfo(defaultValue="0") val favorite: Boolean = false
) {
    companion object {
        fun from(record: Record) = Entry(
            title = record.title, category = record.category,
            createdMs = record.createdMs, payload = record.encodeForStorage()
        )
    }
}

data class Summary(val id: Long, val title: String, val category: String, val createdMs: Long,
                   val favorite: Boolean = false)
data class DiceRow(val id: Long, val payload: String)

@Entity(tableName = "recovery")
data class Draft(@PrimaryKey val slot: Int = 1,val payload: String) {
    init { require(slot==1) }
    fun track() = requireNotNull(Record.read(payload).track).also {
        require(it.termination==LABEL && it.forecast==null && it.frames.isEmpty() &&
            !it.phoneSync && !it.gyroSync && it.returnCandidate==null)
    }

    companion object {
        const val LABEL = "Recovered draft · incomplete track"
        fun from(track: org.physicsai.core.Track): Draft {
            val reduced=track.copy(samples=track.samples.map { it.copy(phone=null,gyro=null) },
                termination=LABEL,forecast=null,phoneSync=false,gyroSync=false,frames=emptyList(),
                searchEnabled=false,returnCandidate=null)
            return Draft(payload=Record(LABEL,"",System.currentTimeMillis(),reduced).encode())
        }
    }
}

@Dao
interface Experiments {
    @Query("SELECT id, title, category, createdMs, favorite FROM experiments ORDER BY createdMs DESC, id DESC")
    fun history(): Flow<List<Summary>>

    @Query("UPDATE experiments SET favorite=:value WHERE id=:id")
    suspend fun favorite(id: Long, value: Boolean): Int

    // One full text column may exceed the device CursorWindow for a long 3D recording.
    @Query("SELECT substr(payload,:start,200000) FROM experiments WHERE id = :id")
    suspend fun chunk(id: Long,start: Int): String?

    @Transaction
    suspend fun payload(id: Long): String? {
        var piece=chunk(id,1) ?: return null
        if (piece.length<200000) return piece
        val out=StringBuilder()
        var start=1
        while (piece.isNotEmpty()) {
            out.append(piece)
            start+=200000
            piece=chunk(id,start) ?: error("Missing row")
        }
        return out.toString()
    }

    @Query("UPDATE experiments SET category='3D dice', payload=:next WHERE id=:id AND payload=:old")
    suspend fun replaceSpatial(id: Long,old: String,next: String): Int

    @Query("SELECT id FROM experiments WHERE category='3D dice' AND instr(payload,:stamp)>0")
    suspend fun spatialCandidates(stamp: String): List<Long>

    @Transaction
    suspend fun lockSpatial(id: Long,source: CameraStudy,forecast: SpatialForecast,time: Long): CameraStudy {
        val old=requireNotNull(payload(id))
        val record=Record.read(old)
        check(record.cameraStudy==source && source.trial==null)
        val path=SpatialPath.measured(source,forecast.setup.rig,forecast.setup.filtered)
        require(path.firstNs==forecast.firstNs && path.lastNs==forecast.lastNs)
        val stamp=requireNotNull(source.capture).startMs
        for (other in spatialCandidates("\"startMs\":$stamp")) {
            val oldCapture=Record.read(requireNotNull(payload(other))).cameraStudy?.capture
            check(oldCapture!=source.capture) { "This motion already has a prediction." }
        }
        val locked=source.copy(trial=SpatialTrial(forecast,time))
        check(replaceSpatial(id,old,record.copy(schema=11,cameraStudy=locked).encodeForStorage())==1)
        return locked
    }

    @Transaction
    suspend fun revealSpatial(id: Long,face: Int,time: Long): CameraStudy {
        val old=requireNotNull(payload(id))
        val record=Record.read(old)
        val study=requireNotNull(record.cameraStudy)
        val revealed=study.copy(trial=requireNotNull(study.trial).reveal(face,time))
        check(replaceSpatial(id,old,record.copy(cameraStudy=revealed).encodeForStorage())==1)
        return revealed
    }

    @Insert suspend fun save(entry: Entry): Long

    @Query("SELECT * FROM recovery WHERE slot=1")
    suspend fun draft(): Draft?

    @Insert(onConflict=OnConflictStrategy.REPLACE)
    suspend fun checkpoint(draft: Draft)

    @Query("DELETE FROM recovery WHERE slot=1")
    suspend fun clearDraft()

    @Transaction
    suspend fun saveAndClear(entry: Entry): Long {
        require(entry.category=="Observation")
        val id=save(entry)
        clearDraft()
        return id
    }

    @Query("SELECT id, payload FROM experiments WHERE category = 'Dice' ORDER BY id DESC LIMIT 100")
    fun recentDice(): Flow<List<DiceRow>>

    @Query("SELECT id, payload FROM experiments WHERE category = 'Dice' ORDER BY id DESC LIMIT :limit")
    suspend fun trainingRows(limit: Int): List<DiceRow>

    @Query("SELECT id FROM experiments WHERE category = 'Dice'")
    suspend fun diceIds(): List<Long>

    @Query("UPDATE experiments SET payload=:next WHERE id=:id AND category='Dice' AND payload=:previous")
    suspend fun replaceDice(id: Long, previous: String, next: String): Int

    @Transaction
    suspend fun lockDice(record: Record, trackId: Long?, studyId: Long? = null): Long {
        val trial = requireNotNull(record.dice)
        require(trial.result == null)
        if (studyId != null) {
            val saved = Record.read(requireNotNull(payload(studyId)))
            require(saved.proposeComparison(trial.forecast) == trial.comparison)
        } else require(trial.comparison == null)
        if (trial.measured) {
            val original = Record.read(requireNotNull(payload(requireNotNull(trackId))))
            val path = CupPath.measured(requireNotNull(original.track))
            require(path == trial.forecast.config.path)
            trial.forecast.observation?.let { require(it == DiceObservation.from(requireNotNull(original.track))) }
            for (id in diceIds()) {
                val old = Record.read(requireNotNull(payload(id))).dice
                check(old?.forecast?.config?.path != path) { "This track already has a lock." }
            }
        } else require(trackId == null)
        return save(Entry.from(record))
    }

    @Transaction
    suspend fun revealDice(id: Long, face: Int, time: Long): DiceTrial {
        val previous = requireNotNull(payload(id))
        val record = Record.read(previous)
        val revealed = requireNotNull(record.dice).reveal(face, time)
        val next = record.copy(dice = revealed).encodeForStorage()
        check(replaceDice(id, previous, next) == 1)
        return revealed
    }

    @Query("DELETE FROM experiments WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(entities = [Entry::class,Draft::class], version = 3, exportSchema = true)
abstract class LabDatabase : RoomDatabase() {
    abstract fun experiments(): Experiments

    companion object {
        private val upgrade = object : Migration(1,2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE experiments ADD COLUMN favorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("CREATE INDEX index_experiments_createdMs_id ON experiments(createdMs,id)")
                db.execSQL("CREATE INDEX index_experiments_category_id ON experiments(category,id)")
            }
        }

        private val recovery = object : Migration(2,3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS recovery (slot INTEGER NOT NULL PRIMARY KEY, payload TEXT NOT NULL)")
            }
        }

        fun open(context: Context, name: String = "lab.db") =
            Room.databaseBuilder(context,LabDatabase::class.java,name).addMigrations(upgrade,recovery).build()
    }
}

enum class ThemeChoice { System, Light, Dark }
private val Context.preferences by preferencesDataStore("appearance")

class Appearance(private val context: Context) {
    private val rigsKey=stringPreferencesKey("spatial_profiles_v1")
    val rigs=context.preferences.data.map { prefs ->
        prefs[rigsKey]?.let { Json.decodeFromString<Map<String,SpatialSetup>>(it) } ?: emptyMap()
    }
    suspend fun storeRig(name: String,setup: SpatialSetup?) {
        require(name.isNotBlank() && name.length<=60)
        context.preferences.edit { prefs ->
            val old=prefs[rigsKey]?.let { Json.decodeFromString<Map<String,SpatialSetup>>(it) } ?: emptyMap()
            val next=if (setup==null) old-name else old+(name to setup)
            require(next.size<=30)
            prefs[rigsKey]=Json.encodeToString(next)
        }
    }
    private val key = stringPreferencesKey("theme")
    val theme = context.preferences.data.map { data ->
        ThemeChoice.entries.find { it.name == data[key] } ?: ThemeChoice.System
    }
    suspend fun set(theme: ThemeChoice) {
        context.preferences.edit { it[key] = theme.name }
    }
}
