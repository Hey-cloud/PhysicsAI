package org.physicsai.lab.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.physicsai.core.Record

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

@Dao
interface Experiments {
    @Query("SELECT id, title, category, createdMs FROM experiments ORDER BY createdMs DESC, id DESC")
    fun history(): Flow<List<Summary>>

    @Query("SELECT payload FROM experiments WHERE id = :id")
    suspend fun payload(id: Long): String?

    @Insert suspend fun save(entry: Entry): Long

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
