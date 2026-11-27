package com.worklog.app.feature

import androidx.lifecycle.SavedStateHandle
import com.worklog.app.data.repository.WorklogRepository
import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryFilter
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.WorkEntry
import com.worklog.app.feature.capture.CaptureViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CaptureViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() { Dispatchers.resetMain() }

    @Test fun validationFailurePreservesDraftAndDoesNotCallRepository() = runTest(dispatcher) {
        val repository = RecordingRepository()
        val model = CaptureViewModel(SavedStateHandle(), repository)
        val draft = EntryDraft(rawNote = "My draft", duration = "-10")
        model.update(draft)
        model.save()
        advanceUntilIdle()
        assertEquals(draft, model.state.draft)
        assertNotNull(model.state.errors.duration)
        assertNull(repository.saved)
    }

    @Test fun savedStateRestoresDraftWithoutSavingItToJournal() {
        val saved = SavedStateHandle()
        val repository = RecordingRepository()
        CaptureViewModel(saved, repository).update(EntryDraft(rawNote = "Unfinished note", outcome = "Still unknown", projectId = "project"))
        val restored = CaptureViewModel(saved, repository)
        assertEquals("Unfinished note", restored.state.draft.rawNote)
        assertEquals("project", restored.state.draft.projectId)
        assertTrue(restored.dirty)
        assertNull(repository.saved)
    }

    @Test fun saveFailureLeavesDraftEditableAndRetryCanSucceed() = runTest(dispatcher) {
        val repository = RecordingRepository().apply { fail = true }
        val model = CaptureViewModel(SavedStateHandle(), repository)
        model.update(EntryDraft(rawNote = "Original draft"))
        model.save()
        advanceUntilIdle()
        assertNotNull(model.state.error)
        assertFalse(model.state.saving)
        assertEquals("Original draft", model.state.draft.rawNote)
        repository.fail = false
        model.save()
        model.save()
        advanceUntilIdle()
        assertEquals("saved-id", model.state.savedId)
        assertEquals(2, repository.attempts)
    }

    private class RecordingRepository : WorklogRepository {
        var saved: EntryDraft? = null
        var fail = false
        var attempts = 0
        override fun observeProjects() = flowOf(emptyList<Project>())
        override fun observeEntries(filter: EntryFilter) = flowOf(emptyList<JournalEntry>())
        override fun observeEntry(id: String) = flowOf<JournalEntry?>(null)
        override suspend fun getEntry(id: String): WorkEntry? = null
        override suspend fun saveEntry(draft: EntryDraft, id: String?): String {
            attempts++
            if (fail) error("Simulated write failure")
            saved = draft
            return "saved-id"
        }
        override suspend fun deleteEntry(id: String) = Unit
        override suspend fun saveProject(name: String, description: String, id: String?) = "project-id"
        override suspend fun setProjectArchived(id: String, archived: Boolean) = Unit
    }
}

