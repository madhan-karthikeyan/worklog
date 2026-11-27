package com.worklog.app.feature.capture

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryErrors
import com.worklog.app.domain.model.EntryValidation
import com.worklog.app.domain.model.Project
import com.worklog.app.ui.LoadState
import com.worklog.app.ui.asLoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.ExperimentalCoroutinesApi

data class CaptureState(
    val draft: EntryDraft = EntryDraft(), val loading: Boolean = false, val saving: Boolean = false,
    val errors: EntryErrors = EntryErrors(), val error: String? = null,
    val missing: Boolean = false, val savedId: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModel(private val saved: SavedStateHandle, private val repository: WorklogRepository) : ViewModel() {
    val entryId: String? = saved["entryId"]
    private val projectRevision = MutableStateFlow(0)
    val projects = projectRevision.flatMapLatest {
        repository.observeProjects().asLoadState("Could not load projects. Retry before saving an assigned entry.")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState<List<Project>>())

    var state by mutableStateOf(CaptureState(draft = restoreDraft(), savedId = saved["savedId"]))
        private set
    var dirty by mutableStateOf(saved.get<Boolean>("dirty") ?: false)
        private set

    init { if (entryId != null && saved.get<Boolean>("initialized") != true) loadEntry() }

    private fun restoreDraft(): EntryDraft {
        val defaults = EntryDraft()
        return defaults.copy(
            rawNote = saved["rawNote"] ?: defaults.rawNote, projectId = saved["projectId"],
            workDate = saved["workDate"] ?: defaults.workDate, title = saved["title"] ?: "",
            category = saved["category"] ?: "", duration = saved["duration"] ?: "",
            workCompleted = saved["workCompleted"] ?: "", outcome = saved["outcome"] ?: "",
            blockers = saved["blockers"] ?: "", nextSteps = saved["nextSteps"] ?: "", evidence = saved["evidence"] ?: "",
        )
    }

    private fun persistDraft(draft: EntryDraft) {
        saved["initialized"] = true
        saved["rawNote"] = draft.rawNote
        saved["projectId"] = draft.projectId
        saved["workDate"] = draft.workDate
        saved["title"] = draft.title
        saved["category"] = draft.category
        saved["duration"] = draft.duration
        saved["workCompleted"] = draft.workCompleted
        saved["outcome"] = draft.outcome
        saved["blockers"] = draft.blockers
        saved["nextSteps"] = draft.nextSteps
        saved["evidence"] = draft.evidence
    }

    fun loadEntry() = viewModelScope.launch {
        val id = entryId ?: return@launch
        state = state.copy(loading = true, error = null)
        try {
            val entry = repository.getEntry(id)
            if (entry == null) state = state.copy(loading = false, missing = true)
            else {
                val draft = EntryDraft.from(entry)
                persistDraft(draft)
                state = state.copy(draft = draft, loading = false, missing = false)
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            state = state.copy(loading = false, missing = true, error = "Could not load this entry. Try again.")
        }
    }

    fun update(draft: EntryDraft) {
        if (state.saving || state.loading || state.missing) return
        val safeDraft = if (entryId != null) draft.copy(rawNote = state.draft.rawNote) else draft
        persistDraft(safeDraft)
        dirty = true
        saved["dirty"] = true
        state = state.copy(draft = safeDraft, errors = EntryErrors(), error = null)
    }

    fun retryProjects() { projectRevision.value += 1 }

    fun save() {
        if (state.saving || state.loading || state.missing || state.savedId != null) return
        val errors = EntryValidation.validate(state.draft)
        if (errors.hasErrors) {
            state = state.copy(errors = errors)
            return
        }
        state = state.copy(saving = true, error = null)
        viewModelScope.launch {
            try {
                val id = repository.saveEntry(state.draft, entryId)
                saved["savedId"] = id
                dirty = false
                saved["dirty"] = false
                state = state.copy(saving = false, savedId = id)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                state = state.copy(saving = false, error = "Could not save this entry. Your draft is still here. Try again.")
            }
        }
    }
}

