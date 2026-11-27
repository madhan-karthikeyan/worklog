package com.worklog.app.feature.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.domain.model.Project
import com.worklog.app.ui.LoadState
import com.worklog.app.ui.asLoadState
import java.time.LocalDate
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(repository: WorklogRepository) : ViewModel() {
    private val revision = MutableStateFlow(0)
    val entries = revision.flatMapLatest {
        repository.observeEntries().asLoadState("Could not load your journal. Your records have not been changed.")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState<List<JournalEntry>>())
    val projects = revision.flatMapLatest {
        repository.observeProjects().asLoadState("Could not load projects.")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState<List<Project>>())
    val today = flow {
        while (currentCoroutineContext().isActive) {
            emit(LocalDate.now())
            delay(60_000)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LocalDate.now())

    fun retry() { revision.value += 1 }
}

