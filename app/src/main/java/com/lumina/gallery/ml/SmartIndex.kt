package com.lumina.gallery.ml

import android.content.Context
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import com.lumina.gallery.data.IndexDb
import com.lumina.gallery.data.LabelGroup
import com.lumina.gallery.data.Person
import com.lumina.gallery.data.SettingsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@Immutable
data class IndexProgress(val running: Boolean = false, val done: Int = 0, val total: Int = 0, val stage: String = "")

@Immutable
data class SmartState(
    val indexedCount: Int = 0,
    val labelsByMedia: Map<Long, List<String>> = emptyMap(),
    val labelGroups: List<LabelGroup> = emptyList(),
    val persons: List<Person> = emptyList(),
    val mediaByPerson: Map<Long, List<Long>> = emptyMap(),
    val personsByMedia: Map<Long, List<Long>> = emptyMap(),
    val faceCountByMedia: Map<Long, Int> = emptyMap(),
    val locations: Map<Long, Pair<Double, Double>> = emptyMap(),
)

/** Facade over the AI index: exposes UI state and edits (rename / hide / merge people). */
class SmartIndex(private val context: Context, val db: IndexDb, private val settings: SettingsStore) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val _state = MutableStateFlow(SmartState())
    val state: StateFlow<SmartState> = _state.asStateFlow()

    private val _progress = MutableStateFlow(IndexProgress())
    val progress: StateFlow<IndexProgress> = _progress.asStateFlow()

    fun setProgress(p: IndexProgress) {
        _progress.value = p
    }

    fun refresh() {
        scope.launch { refreshNow() }
    }

    fun refreshNow() {
        val s = runCatching { db.snapshot() }.onFailure { Log.e("SmartIndex", "snapshot", it) }.getOrNull() ?: return
        _state.value = SmartState(
            indexedCount = s.indexedCount,
            labelsByMedia = s.labelsByMedia,
            labelGroups = s.labelGroups,
            persons = s.persons,
            mediaByPerson = s.mediaByPerson,
            personsByMedia = s.personsByMedia,
            faceCountByMedia = s.faceCountByMedia,
            locations = s.locations,
        )
    }

    fun schedule(replace: Boolean = false) {
        val st = settings.settings.value
        val wm = WorkManager.getInstance(context)
        if (!st.aiEnabled) {
            wm.cancelUniqueWork(WORK)
            return
        }
        val req = OneTimeWorkRequestBuilder<IndexWorker>()
            .setConstraints(
                Constraints.Builder()
                    .setRequiresCharging(st.indexOnlyCharging)
                    .setRequiresBatteryNotLow(true)
                    .build()
            )
            .build()
        wm.enqueueUniqueWork(WORK, if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, req)
    }

    fun rename(personId: Long, name: String?) = scope.launch {
        db.renamePerson(personId, name?.trim()?.ifBlank { null }); refreshNow()
    }

    fun setHidden(personId: Long, hidden: Boolean) = scope.launch {
        db.setPersonHidden(personId, hidden); refreshNow()
    }

    fun merge(into: Long, from: Long) = scope.launch {
        db.mergePersons(into, from); refreshNow()
    }

    fun resetIndex() = scope.launch {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        db.clearAll()
        refreshNow()
        schedule(replace = true)
    }

    /** Re-runs clustering of existing embeddings with the current sensitivity, without re-scanning photos. */
    fun recluster() = scope.launch {
        _progress.value = IndexProgress(true, 0, 0, "Regrouping faces")
        FaceClusterer.reclusterAll(db, settings.settings.value.faceSensitivity)
        refreshNow()
        _progress.value = IndexProgress(false)
    }

    companion object {
        const val WORK = "lumina-ai-index"
    }
}
