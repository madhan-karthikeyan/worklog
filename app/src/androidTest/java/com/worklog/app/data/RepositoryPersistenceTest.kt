package com.worklog.app.data

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.worklog.app.data.local.database.WorklogDatabase
import com.worklog.app.data.repository.RoomWorklogRepository
import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryFilter
import com.worklog.app.domain.model.ProjectStatus
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.UUID
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryPersistenceTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val databaseName = "worklog-test-${UUID.randomUUID()}.db"
    private val clock = Clock.fixed(Instant.parse("2026-11-26T08:00:00Z"), ZoneOffset.UTC)
    private lateinit var database: WorklogDatabase
    private lateinit var repository: RoomWorklogRepository

    @Before fun setUp() { open() }
    private fun open() {
        database = Room.databaseBuilder(context, WorklogDatabase::class.java, databaseName).build()
        repository = RoomWorklogRepository(database, clock)
    }
    @After fun tearDown() { database.close(); context.deleteDatabase(databaseName) }

    @Test fun noteOnlyEntrySurvivesDatabaseReopen() = runBlocking {
        val raw = "  Investigated the failing migration.\nStill investigating.  "
        val id = repository.saveEntry(EntryDraft(rawNote = raw))
        database.close()
        open()
        val restored = repository.getEntry(id)!!
        assertEquals(raw, restored.rawNote)
        assertNull(restored.projectId)
        assertNull(restored.durationMinutes)
        assertNull(restored.outcome)
    }

    @Test fun editsPreserveOriginalAndCreationTime() = runBlocking {
        val id = repository.saveEntry(EntryDraft(rawNote = "Original wording"))
        val before = repository.getEntry(id)!!
        repository.saveEntry(EntryDraft(rawNote = "Attempted replacement", title = "Migration", outcome = "Confirmed behavior"), id)
        val after = repository.getEntry(id)!!
        assertEquals("Original wording", after.rawNote)
        assertEquals(before.createdAt, after.createdAt)
        assertTrue(after.updatedAt > before.updatedAt)
        assertEquals("Confirmed behavior", after.outcome)
    }

    @Test fun associationAndHistorySurviveArchivingAndReopening() = runBlocking {
        val project = repository.saveProject("Internal tools", "Maintenance")
        val id = repository.saveEntry(EntryDraft(rawNote = "Added a migration", projectId = project))
        repository.setProjectArchived(project, true)
        database.close()
        open()
        assertEquals(project, repository.getEntry(id)!!.projectId)
        assertEquals(ProjectStatus.ARCHIVED, repository.observeProjects().first().single().status)
        assertEquals("Internal tools", repository.observeEntries(EntryFilter(projectId = project)).first().single().projectName)
        repository.setProjectArchived(project, false)
        repository.saveProject("Tools", "Updated description", project)
        assertEquals("Tools", repository.observeEntries().first().single().projectName)
        assertEquals(ProjectStatus.ACTIVE, repository.observeProjects().first().single().status)
    }

    @Test fun archivedProjectKeepsExistingAssociationButRejectsNewAssociation() = runBlocking {
        val project = repository.saveProject("Archived work", "")
        val id = repository.saveEntry(EntryDraft(rawNote = "Original", projectId = project))
        repository.setProjectArchived(project, true)
        repository.saveEntry(EntryDraft(rawNote = "Original", projectId = project, title = "Updated"), id)
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = "New", projectId = project)) }
        assertEquals(project, repository.getEntry(id)!!.projectId)
    }

    @Test fun foreignKeyPreventsDeletingProjectsWithHistory() = runBlocking {
        val project = repository.saveProject("Preserved", "")
        val id = repository.saveEntry(EntryDraft(rawNote = "Recorded work", projectId = project))
        assertThrows(SQLiteConstraintException::class.java) {
            database.openHelper.writableDatabase.execSQL("DELETE FROM projects WHERE id = ?", arrayOf(project))
        }
        assertNotNull(repository.getEntry(id))
    }

    @Test fun filtersOrderAndLiteralSearchReturnCorrectEntries() = runBlocking {
        val project = repository.saveProject("Research", "")
        val older = repository.saveEntry(EntryDraft(rawNote = "Investigated 100%_ready", projectId = project, workDate = "2026-11-24"))
        val newer = repository.saveEntry(EntryDraft(rawNote = "Investigated 100XXready", workDate = "2026-11-26"))
        assertEquals(listOf(newer, older), repository.observeEntries().first().map { it.entry.id })
        assertEquals(older, repository.observeEntries(EntryFilter(keyword = "100%_ready")).first().single().entry.id)
        assertEquals(older, repository.observeEntries(EntryFilter(projectId = project)).first().single().entry.id)
        assertEquals(newer, repository.observeEntries(EntryFilter(unassignedOnly = true)).first().single().entry.id)
        assertEquals(newer, repository.observeEntries(EntryFilter(fromDate = "2026-11-25", toDate = "2026-11-26")).first().single().entry.id)
    }

    @Test fun searchIncludesEveryPromisedTextField() = runBlocking {
        val id = repository.saveEntry(EntryDraft(rawNote = "rawtoken", title = "titletoken", workCompleted = "completedtoken",
            outcome = "outcometoken", blockers = "blockertoken", nextSteps = "nexttoken"))
        listOf("rawtoken", "titletoken", "completedtoken", "outcometoken", "blockertoken", "nexttoken").forEach {
            assertEquals(id, repository.observeEntries(EntryFilter(keyword = it)).first().single().entry.id)
        }
    }

    @Test fun invalidInputCannotEnterThroughRepository() = runBlocking {
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = " ")) }
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = "Note", duration = "0")) }
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = "Note", duration = "-1")) }
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = "Note", workDate = "2026-02-30")) }
        expectInvalid { repository.saveEntry(EntryDraft(rawNote = "Note", projectId = "missing")) }
        expectInvalid { repository.saveProject(" ", "") }
        assertTrue(repository.observeEntries().first().isEmpty())
    }

    @Test fun deletingEntryPersistsWithoutDeletingProject() = runBlocking {
        val project = repository.saveProject("Keep project", "")
        val id = repository.saveEntry(EntryDraft(rawNote = "Remove entry", projectId = project))
        repository.deleteEntry(id)
        database.close()
        open()
        assertNull(repository.getEntry(id))
        assertEquals(project, repository.observeProjects().first().single().id)
    }

    private suspend fun expectInvalid(action: suspend () -> Unit) {
        try { action(); fail("Expected invalid input to be rejected") }
        catch (_: IllegalArgumentException) { /* Expected validation failure. */ }
    }
}

