package org.physicsai.lab.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.physicsai.core.Record
import org.physicsai.core.CupPath
import org.physicsai.core.DiceTrial
import org.physicsai.core.proposeComparison

@Entity(tableName = "experiments")
data class Entry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String, val category: String, val createdMs: Long, val payload: String
) {
    companion object {
        fun from(record: Record) = Entry(
            title = record.title, category = record.category,
            createdMs = record.createdMs, payload = record.encodeForStorage()
        )
    }
}

data class Summary(val id: Long, val title: String, val category: String, val createdMs: Long)
data class DiceRow(val id: Long, val payload: String)

@Dao
interface Experiments {
    @Query("SELECT id, title, category, createdMs FROM experiments ORDER BY createdMs DESC, id DESC")
    fun history(): Flow<List<Summary>>

    @Query("SELECT payload FROM experiments WHERE id = :id")
    suspend fun payload(id: Long): String?

    @Insert suspend fun save(entry: Entry): Long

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

@Database(entities = [Entry::class], version = 1, exportSchema = true)
abstract class LabDatabase : RoomDatabase() {
    abstract fun experiments(): Experiments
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
