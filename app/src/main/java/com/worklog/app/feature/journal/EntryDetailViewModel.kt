package com.worklog.app.feature.journal

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.ui.LoadState
import com.worklog.app.ui.asLoadState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@OptIn(ExperimentalCoroutinesApi::class)
class EntryDetailViewModel(private val id: String, private val repository: WorklogRepository) : ViewModel() {
    private val revision = MutableStateFlow(0)
    val entry = revision.flatMapLatest {
        repository.observeEntry(id).asLoadState("Could not load this entry.")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LoadState<JournalEntry?>())
    var deleting by mutableStateOf(false)
        private set
    var deleted by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun retry() { revision.value += 1 }
    fun delete() {
        if (deleting || deleted) return
        deleting = true
        error = null
        viewModelScope.launch {
            try {
                repository.deleteEntry(id)
                deleted = true
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                error = "Could not delete this entry. Try again."
            } finally { deleting = false }
        }
    }
}
