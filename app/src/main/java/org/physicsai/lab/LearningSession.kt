package org.physicsai.lab

import android.content.ContentResolver
import android.net.Uri

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.physicsai.core.*

data class LearningState(
    val pool: TrainingPool? = null,
    val cohort: Cohort = Cohort.ALL,
    val study: LearningStudy? = null,
    val working: String? = null,
    val error: String? = null,
    val imported: Boolean = false,
    val pending: LearningStudy? = null
)

/** Explicit actions only. Activity recreation must not silently re-run a fit. */
class LearningSession : ViewModel() {
    private val mutable = MutableStateFlow(LearningState())
    val state = mutable.asStateFlow()
    private var job: Job? = null

    fun clear() {
        job?.cancel()
        mutable.value = LearningState()
    }

    fun load(model: LabModel,synthetic: Boolean) {
        clear()
        mutable.value = LearningState(working = "Preparing dataset")
        job = viewModelScope.launch {
            try {
                val pool = if (synthetic) withContext(Dispatchers.Default) { TrainingPool.example() }
                    else model.trainingPool()
                ensureActive()
                mutable.value = LearningState(pool)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = LearningState(error = "Could not read the dataset. Reopen the journal and try again.") }
        }
    }

    fun select(cohort: Cohort) {
        val current = state.value
        if (current.working == null) mutable.value = current.copy(cohort = cohort,error = null,study = null)
    }

    fun openFile(resolver: ContentResolver, uri: Uri) {
        clear()
        mutable.value = LearningState(working="Reading study")
        job = viewModelScope.launch {
            try {
                val study = withContext(Dispatchers.IO) {
                    require(uri.scheme == ContentResolver.SCHEME_CONTENT)
                    val context = currentCoroutineContext()
                    requireNotNull(resolver.openInputStream(uri)).use {
                        StudyExchange.read(it) { context.ensureActive() }
                    }
                }
                ensureActive()
                mutable.value = LearningState(pending=study)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                mutable.value = LearningState(error="Cannot open this study. Choose an exported study JSON file up to 512 KiB.")
            }
        }
    }

    fun verify() {
        val study = state.value.pending ?: return
        mutable.value = LearningState(working="Checking saved model")
        job = viewModelScope.launch {
            try {
                val checked = withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    StudyExchange.verify(study) { context.ensureActive() }
                }
                ensureActive()
                mutable.value = LearningState(study=checked,imported=true)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) {
                mutable.value = LearningState(error="Study rejected. The model or validation results could not be reproduced.")
            }
        }
    }

    fun train() {
        val start = state.value
        val pool = start.pool ?: return
        if (start.working != null) return
        mutable.value = start.copy(working = "Fitting three candidates",error = null)
        job = viewModelScope.launch {
            try {
                val study = withContext(Dispatchers.Default) {
                    val context = currentCoroutineContext()
                    LearningStudy.fit(pool,start.cohort) { context.ensureActive() }
                }
                ensureActive()
                mutable.value = start.copy(study = study,error = null)
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { mutable.value = start.copy(error = "Training failed. Review the selected dataset.") }
        }
    }
}
