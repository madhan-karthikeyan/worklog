package com.worklog.shared

import org.junit.Assert.*
import org.junit.Test
import kotlinx.serialization.encodeToString

class FinalWorkflowTest {
    private val date = "2026-11-27"
    private val midday = dayBounds(date).first + 12 * 60 * 60 * 1000
    private fun fixture(): JournalData {
        val notes = listOf(RawNoteRow("a", "ra", midday, midday), RawNoteRow("b", "rb", midday + 1, midday + 1))
        return JournalData(notes = notes,
            revisions = notes.map { RevisionRow(it.currentRevisionId, it.id, 1, if (it.id == "a") "Fixed parser" else "Read database docs", "hash", it.createdAt) },
            contexts = notes.map { NoteContextRow(it.id, "p", "debug", sessionId = "s") },
            sessions = listOf(SessionRow("s", "p", "ENDED", midday - 1000, midday + 1000, 2000, "boot", null, 1, false, workTypeId = "debug")))
    }
    @Test fun capturesOnlyNeverHidesSessionLinkedNotes() {
        val data = fixture(); val result = data.timeline(JournalFilter(capturesOnly = true))
        assertEquals(setOf("a", "b"), result.notes.map { it.id }.toSet()); assertEquals(2, result.noteCount)
        assertTrue(result.sessions.isEmpty()); assertTrue(result.activities.isEmpty())
    }
    @Test fun searchExpandsOnlyTheMatchingNoteAndUnmatchedSearchShowsNoSession() {
        val result = fixture().timeline(JournalFilter(search = "parser"))
        assertEquals("a", result.sessions.single().notes.single().id); assertTrue(result.notes.isEmpty())
        assertTrue(fixture().timeline(JournalFilter(search = "nonexistent")).sessions.isEmpty())
    }
    @Test fun orphanAndChangedContextNotesRemainVisibleOutsideSession() {
        val data = fixture()
        assertEquals(2, data.copy(sessions = emptyList()).timeline(JournalFilter()).notes.size)
        val reassigned = data.copy(contexts = data.contexts.map { if (it.noteId == "a") it.copy(projectId = "other") else it })
        val result = reassigned.timeline(JournalFilter(project = "other"))
        assertTrue(result.sessions.isEmpty()); assertEquals("a", result.notes.single().id)
    }
    @Test fun recordFiltersDoNotLeakUnrelatedSessionCards() {
        for (filter in listOf(JournalFilter(pinned = true), JournalFilter(blockers = true), JournalFilter(evidence = true), JournalFilter(review = "Could not organise"))) {
            val result = fixture().timeline(filter); assertTrue(result.sessions.isEmpty()); assertTrue(result.notes.isEmpty())
        }
    }
    @Test fun midnightCaptureKeepsItsOwnDayAndSelectedSessionIsClampedToScope() {
        val original = fixture(); val nextDay = shiftDate(date, 1); val next = dayBounds(nextDay).first + 1000
        val data = original.copy(notes = original.notes.map { if (it.id == "b") it.copy(createdAt = next) else it },
            sessions = original.sessions.map { it.copy(endedAt = next + 1000) })
        val all = data.timeline(JournalFilter())
        assertEquals("b", all.notes.single().id); assertEquals("a", all.sessions.single().notes.single().id)
        val day = data.timeline(JournalFilter(from = nextDay, to = nextDay))
        assertEquals(nextDay, day.sessions.single().day); assertEquals("b", day.sessions.single().notes.single().id)
    }
    @Test fun organisedNotesStayVisibleInsideTheirSessionButNotUnorganisedInbox() {
        val data = fixture().let { it.copy(activities = listOf(ActivityRow("activity", "ra", null, "p", date, worklogJson.encodeToString(ActivityData(title = "Parser fix")), null, null, false, midday, midday))) }
        val all = data.timeline(JournalFilter())
        assertEquals(2, all.sessions.single().notes.size); assertEquals(2, all.noteCount)
        assertEquals("b", data.timeline(JournalFilter(capturesOnly = true, review = "Unorganised")).notes.single().id)
        assertEquals("a", data.timeline(JournalFilter(capturesOnly = true, review = "Organised")).notes.single().id)
    }
    @Test fun recentProjectsIncludeRawCaptureAndSessionTimeWithoutAi() {
        val p = ProjectRow("p", "Parser", null, "ACTIVE", 1, 1)
        val data = fixture(); assertEquals(midday + 1000, data.projectLastWorkedAt(p))
        assertEquals(midday + 1, data.copy(sessions = emptyList()).projectLastWorkedAt(p))
        assertEquals(1, JournalData().projectLastWorkedAt(p))
    }
    @Test fun countLabelsHandleSingularAndActivityPlural() {
        assertEquals("1 note", countLabel(1, "note")); assertEquals("0 notes", countLabel(0, "note"))
        assertEquals("2 activities", countLabel(2, "activity", "activities"))
    }
}
