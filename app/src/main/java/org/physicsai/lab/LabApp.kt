package org.physicsai.lab

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.physicsai.core.Record
import org.physicsai.core.Track
import org.physicsai.core.CameraStudy
import org.physicsai.core.SpatialSetup
import org.physicsai.core.SpatialForecast
import org.physicsai.core.schema
import org.physicsai.lab.device.CaptureLog
import org.physicsai.core.writePoseCsv
import org.physicsai.core.observationCsv
import org.physicsai.core.DiskLab
import org.physicsai.core.writeCsv
import org.physicsai.core.GapResult
import org.physicsai.core.Occlusion
import org.physicsai.core.writeGapCsv
import org.physicsai.core.DiceForecast
import org.physicsai.core.DiceTrial
import org.physicsai.core.TrainingPool
import org.physicsai.core.Lighting
import org.physicsai.core.TrialComparison
import org.physicsai.core.writeLearningCsv
import org.physicsai.core.toCsv
import org.physicsai.lab.data.*

class LabApp : Application() {
    val experiments by lazy { LabDatabase.open(this).experiments() }
    val appearance by lazy { Appearance(this) }
}

class LabModel(application: Application) : AndroidViewModel(application) {
    private val app = application as LabApp
    private val events = Channel<String>(Channel.BUFFERED)
    val messages = events.receiveAsFlow()
    private val dao = app.experiments
    val dice = dao.recentDice().distinctUntilChanged().map { rows ->
        rows.map { it.id to requireNotNull(Record.read(it.payload).dice) }
    }.flowOn(Dispatchers.Default).catch { events.send("Could not read recent dice trials.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val history = dao.history().distinctUntilChanged().catch { events.send("Could not load the journal.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val theme = app.appearance.theme.catch { events.send("Could not read theme settings.") }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), ThemeChoice.System)
    val saving = MutableStateFlow(false)
    private val pending = MutableStateFlow<Track?>(null)
    val pendingTrack = pending.asStateFlow()
    private val cup=MutableStateFlow<CameraStudy?>(null)
    val pendingCup=cup.asStateFlow()
    fun finishCup(study: CameraStudy) { cup.compareAndSet(null,study) }
    internal val captureLog=CaptureLog(java.io.File(application.filesDir,"motion-recovery.log"))
    fun clearCup(study: CameraStudy) {
        if (cup.compareAndSet(study,null)) study.capture?.let { run ->
            runAction("Could not remove recovery copy.") { withContext(Dispatchers.IO) { captureLog.clear(run.startMs) } }
        }
    }
    val profiles=app.appearance.rigs.catch { events.send("Cannot open equipment profiles.") }
        .stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000),emptyMap())
    fun storeEquipment(name: String,setup: SpatialSetup?)=runAction("Profile change failed. Check storage or the 30 profile limit.") {
        app.appearance.storeRig(name,setup)
        events.send(if (setup==null) "Profile removed" else "Equipment profile saved")
    }

    suspend fun saveMotion(study: CameraStudy): Long=withContext(Dispatchers.IO) {
        require(study.capture!=null && study.trial==null)
        val now=System.currentTimeMillis()
        val record=Record("3D motion · ${java.time.Instant.ofEpochMilli(now)}","",now,
            schema=study.schema,cameraStudy=study)
        dao.save(Entry.from(record))
    }

    fun lockMotion(id: Long,source: CameraStudy,forecast: SpatialForecast,done: (CameraStudy)->Unit) {
        if (!saving.compareAndSet(false,true)) return
        runAction("Cannot lock. Reopen the saved track and check for an existing lock.") {
            try {
                done(withContext(Dispatchers.IO) { dao.lockSpatial(id,source,forecast,System.currentTimeMillis()) })
                events.send("Prediction locked in Journal")
            } finally { saving.value=false }
        }
    }

    fun revealMotion(id: Long,face: Int,done: (CameraStudy)->Unit) {
        if (!saving.compareAndSet(false,true)) return
        runAction("Outcome unavailable. Check the saved trial.") {
            try {
                done(withContext(Dispatchers.IO) { dao.revealSpatial(id,face,System.currentTimeMillis()) })
                events.send("Outcome saved")
            } finally { saving.value=false }
        }
    }
    private val writes=Mutex()
    private val checking=MutableStateFlow(true)
    val checkingRecovery=checking.asStateFlow()
    private val protectedDraft=MutableStateFlow(false)
    val hasDraft=protectedDraft.asStateFlow()
    private val failedDraft=MutableStateFlow(false)
    val recoveryError=failedDraft.asStateFlow()

    init {
        viewModelScope.launch {
            try {
                try {
                    withContext(Dispatchers.IO) { captureLog.restore() }?.let { finishCup(it) }
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { events.trySend("Could not restore an interrupted 3D recording.") }
                val restored=withContext(Dispatchers.IO) { dao.draft()?.track() }
                if (restored!=null && pending.compareAndSet(null,restored)) {
                    protectedDraft.value=true
                    events.send("An incomplete track is ready in Live.")
                }
            } catch (cancel: CancellationException) { throw cancel }
            catch (_: Exception) { failedDraft.value=true }
            finally { checking.value=false }
        }
    }

    /** Camera callbacks post to Main in order. Serialize DB operations across suspensions so
     * a late checkpoint cannot replace a completed save or undo a discard. */
    fun checkpoint(track: Track) = runAction("Could not update recovery. The latest positions may be missing.") {
        writes.withLock {
            withContext(Dispatchers.IO) { dao.checkpoint(Draft.from(track)) }
            protectedDraft.value=true
        }
    }

    fun forgetUnreadable() = runAction("Could not clear recovery. Check device storage.") {
        if (failedDraft.value) writes.withLock {
            dao.clearDraft()
            failedDraft.value=false
        }
    }

    fun finishTrack(track: Track, autoSave: Boolean) {
        pending.value = track
        if (autoSave) viewModelScope.launch {
            val now = System.currentTimeMillis()
            save(Record("Motion trial · ${track.samples.size} samples", "", now, track)) {
                clearTrack(track)
            }
        }
    }

    fun clearTrack(track: Track) {
        runAction("Could not discard the draft. Check device storage.") {
            writes.withLock {
                if (pending.value==track) {
                    if (protectedDraft.value) dao.clearDraft()
                    protectedDraft.value=false
                    pending.compareAndSet(track,null)
                }
            }
        }
    }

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

    fun favorite(id: Long, value: Boolean) = runAction("Could not change favorite. Reopen Journal and try again.") {
        check(dao.favorite(id,value)==1)
    }

    fun save(record: Record, done: () -> Unit) {
        require(record.dice == null)
        if (!saving.compareAndSet(false, true)) return
        runAction("Save failed. Check free space and try again.") {
            try {
                if (record.track!=null && pending.value==record.track) {
                    writes.withLock {
                        check(pending.value==record.track)
                        withContext(Dispatchers.IO) { dao.saveAndClear(Entry.from(record)) }
                        protectedDraft.value=false
                    }
                } else withContext(Dispatchers.IO) { dao.save(Entry.from(record)) }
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

    /** Only called by the explicit Load recorded trials action. */
    suspend fun trainingPool() = withContext(Dispatchers.IO) {
        val records = dao.trainingRows(TrainingPool.MAX)
        val decoded = records.mapNotNull { row ->
            ensureActive()
            try {
                row.id to requireNotNull(Record.read(row.payload).dice)
            } catch (_: IllegalArgumentException) { null }
        }
        TrainingPool.prepare(decoded,records.size-decoded.size)
    }

    fun lock(forecast: DiceForecast, trackId: Long?, done: (Long) -> Unit,
             studyId: Long? = null, comparison: TrialComparison? = null, light: Lighting = Lighting.UNKNOWN) {
        if (!saving.compareAndSet(false,true)) return
        runAction("Lock failed. Use a new saved track and check free space.") {
            try {
                val id = withContext(Dispatchers.IO) {
                    val now = System.currentTimeMillis()
                    val trial = DiceTrial(forecast, now,comparison = comparison,light = light)
                    val title = if (trial.measured) "Cup track · ${java.time.Instant.ofEpochMilli(now)}" else "Dice practice · ${java.time.Instant.ofEpochMilli(now)}"
                    dao.lockDice(Record(title, "", now, dice = trial), trackId,studyId)
                }
                done(id)
                events.send("Locked in Journal")
            } finally { saving.value = false }
        }
    }

    fun reveal(id: Long, face: Int, done: (DiceTrial) -> Unit) {
        if (!saving.compareAndSet(false,true)) return
        runAction("Could not record the outcome. Reopen this trial in Journal.") {
            try {
                val trial = withContext(Dispatchers.IO) { dao.revealDice(id, face, System.currentTimeMillis()) }
                done(trial)
                events.send("Outcome saved")
            } finally { saving.value = false }
        }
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
            val dice = record.dice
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
                    csv && record.cameraStudy != null -> requireNotNull(record.cameraStudy).writePoseCsv(it)
                    csv && record.study != null -> requireNotNull(record.study).writeLearningCsv(it)
                    csv && record.mechanics != null -> requireNotNull(record.mechanics).simulate().writeCsv(it)
                    csv && dice != null -> it.write(dice.toCsv())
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
