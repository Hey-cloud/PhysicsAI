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

    @Query("SELECT payload FROM experiments WHERE id = :id")
    suspend fun payload(id: Long): String?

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
    private val key = stringPreferencesKey("theme")
    val theme = context.preferences.data.map { data ->
        ThemeChoice.entries.find { it.name == data[key] } ?: ThemeChoice.System
    }
    suspend fun set(theme: ThemeChoice) {
        context.preferences.edit { it[key] = theme.name }
    }
}
