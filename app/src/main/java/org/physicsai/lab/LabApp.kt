package org.physicsai.lab

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import org.physicsai.core.Record
import org.physicsai.core.Track
import org.physicsai.core.observationCsv
import org.physicsai.core.DiskLab
import org.physicsai.core.writeCsv
import org.physicsai.core.GapResult
import org.physicsai.core.Occlusion
import org.physicsai.core.writeGapCsv
import org.physicsai.lab.data.*

class LabApp : Application() {
    val experiments by lazy { Room.databaseBuilder(this, LabDatabase::class.java, "lab.db").build().experiments() }
    val appearance by lazy { Appearance(this) }
}

class LabModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LabApp
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()
    private val dao = app.experiments
    val history = dao.history().catch { events.send("Could not load the journal.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val theme = app.appearance.theme.catch { events.send("Could not read theme settings.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeChoice.System)
    val saving = MutableStateFlow(false)
    private val pending = MutableStateFlow<Track?>(null)
    val pendingTrack = pending.asStateFlow()

    fun finishTrack(track: Track, autoSave: Boolean) {
        pending.value = track
        if (autoSave) viewModelScope.launch {
            val now = System.currentTimeMillis()
            save(Record("Motion trial · ${track.samples.size} samples", "", now, track)) {
                clearTrack(track)
            }
        }
    }

    fun clearTrack(track: Track) { pending.compareAndSet(track, null) }

    private fun runAction(failure: String, block: suspend () -> Unit) = viewModelScope.launch {
        try {
            block()
        } catch (cancel: CancellationException) {
            throw cancel
        } catch (_: Exception) {
            events.send(failure)
        }
    }

    fun setTheme(choice: ThemeChoice) = runAction("Could not save the theme.") { app.appearance.set(choice) }

    fun save(record: Record, done: () -> Unit) {
        if (!saving.compareAndSet(false, true)) return
        runAction("Save failed. Check free space and try again.") {
            try {
                withContext(Dispatchers.IO) { dao.save(Entry.from(record)) }
                done()
                events.send("Saved to journal")
            } finally {
                saving.value = false
            }
        }
    }

    suspend fun read(id: Long) = withContext(Dispatchers.IO) {
        dao.payload(id)?.let { Record.read(it) }
    }

    fun delete(id: Long, done: () -> Unit) = runAction("Could not delete this entry.") {
        dao.delete(id)
        done()
        events.send("Entry deleted")
    }

    fun export(id: Long, uri: Uri, csv: Boolean = false) = runAction("Export failed. Check the destination and retry.") {
        withContext(Dispatchers.IO) {
            val json = checkNotNull(dao.payload(id))
            val record = Record.read(json)
            val collision = record.collision
            val gap = record.gap
            val prior = if (csv && gap != null) {
                val context = currentCoroutineContext()
                Occlusion.predict(gap.input) { context.ensureActive() } as GapResult.Prediction
            } else null
            val trial = if (csv && collision != null) {
                val context = currentCoroutineContext()
                DiskLab.simulate(collision.config) { context.ensureActive() }
            } else null
            checkNotNull(app.contentResolver.openOutputStream(uri, "wt")).bufferedWriter().use {
                when {
                    prior != null -> prior.writeGapCsv(it)
                    trial != null -> trial.writeCsv(it)
                    csv -> it.write(checkNotNull(record.track).observationCsv())
                    else -> it.write(if (record.track?.frames.isNullOrEmpty()) json else record.encode())
                }
            }
        }
        events.send(if (csv) "CSV file exported" else "JSON file exported")
    }
}
