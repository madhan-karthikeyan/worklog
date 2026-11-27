package com.worklog.app.feature.journal

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.EntryFilter
import com.worklog.app.domain.model.EntryValidation
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.ui.LoadState
import com.worklog.app.ui.asLoadState
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn

const val ALL_PROJECTS = "all"
const val UNASSIGNED_PROJECT = "unassigned"

data class JournalFilters(
    val search: String = "", val project: String = ALL_PROJECTS,
    val from: String = "", val to: String = "", val revision: Int = 0,
) {
    val dateError: String? get() = EntryValidation.dateRangeError(from, to)
    fun toQuery() = EntryFilter(
        keyword = search,
        projectId = project.takeUnless { it == ALL_PROJECTS || it == UNASSIGNED_PROJECT },
        unassignedOnly = project == UNASSIGNED_PROJECT,
        fromDate = from.takeIf { it.isNotBlank() }, toDate = to.takeIf { it.isNotBlank() },
    )
}

@OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
class JournalViewModel(private val saved: SavedStateHandle, repository: WorklogRepository) : ViewModel() {
    private val search = saved.getStateFlow("search", "")
    private val project = saved.getStateFlow("project", saved.get<String>("projectId") ?: ALL_PROJECTS)
    private val from = saved.getStateFlow("from", "")
    private val to = saved.getStateFlow("to", "")
    private val revision = MutableStateFlow(0)
    private val query = combine(search, project, from, to, revision) { s, p, f, t, r -> JournalFilters(s, p, f, t, r) }
    val filters = query.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000),
        JournalFilters(search.value, project.value, from.value, to.value),
    )
    val entries = query.debounce(200).flatMapLatest { filter ->
        if (filter.dateError != null) flowOf(LoadState(value = emptyList<JournalEntry>(), loading = false))
        else repository.observeEntries(filter.toQuery()).asLoadState("Could not search your journal. Try again.")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState<List<JournalEntry>>())

    fun search(value: String) { saved["search"] = value }
    fun project(value: String) { saved["project"] = value }
    fun from(value: String) { saved["from"] = value }
    fun to(value: String) { saved["to"] = value }
    fun clear() {
        saved["search"] = ""
        saved["project"] = ALL_PROJECTS
        saved["from"] = ""
        saved["to"] = ""
    }
    fun retry() { revision.value += 1 }
}

