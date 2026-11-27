package com.worklog.app.domain

import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.EntryValidation
import com.worklog.app.domain.model.JournalEntry
import com.worklog.app.domain.model.WorkEntry
import com.worklog.app.domain.model.literalSearchPattern
import com.worklog.app.domain.model.summarizeDay
import java.time.LocalDate
import org.junit.Assert.*
import org.junit.Test

class EntryValidationTest {
    @Test fun onlyANoteIsRequired() {
        assertFalse(EntryValidation.validate(EntryDraft(rawNote = "Reviewed the implementation")).hasErrors)
    }

    @Test fun invalidDurationsAreRejected() {
        listOf("0", "-5", "1.5", "abc", "2147483648", " 20 ").forEach { value ->
            assertNotNull("Accepted invalid duration: $value", EntryValidation.validate(EntryDraft(rawNote = "Note", duration = value)).duration)
        }
        listOf("", " ", "1", "120").forEach { value ->
            assertNull(EntryValidation.validate(EntryDraft(rawNote = "Note", duration = value)).duration)
        }
    }

    @Test fun blankNotesAreRejected() {
        assertNotNull(EntryValidation.validate(EntryDraft(rawNote = " \n\t")).note)
    }

    @Test fun datesAreRealIsoDates() {
        assertTrue(EntryValidation.isIsoDate("2024-02-29"))
        listOf("2025-02-29", "2026-11-31", "26/11/2026", "2026-1-02", "tomorrow").forEach {
            assertFalse(EntryValidation.isIsoDate(it))
        }
        assertNotNull(EntryValidation.dateRangeError("2026-12-01", "2026-11-01"))
        assertNull(EntryValidation.dateRangeError("", "2026-11-26"))
    }

    @Test fun summaryCountsUnknownDurationWithoutInventingTime() {
        val today = LocalDate.of(2026, 11, 26)
        fun entry(id: String, date: String, duration: Int?) = JournalEntry(WorkEntry(
            id, null, date, 0, 0, "note", durationMinutes = duration,
        ), null)
        val summary = summarizeDay(listOf(entry("1", today.toString(), 30), entry("2", today.toString(), null),
            entry("3", "2026-11-25", 90)), today)
        assertEquals(2, summary.entryCount)
        assertEquals(30L, summary.durationMinutes)
    }

    @Test fun totalsDoNotOverflowInt() {
        val date = LocalDate.of(2026, 11, 26)
        val entry = JournalEntry(WorkEntry("1", null, date.toString(), 0, 0, "note", durationMinutes = Int.MAX_VALUE), null)
        assertEquals(Int.MAX_VALUE.toLong() * 2, summarizeDay(listOf(entry, entry), date).durationMinutes)
    }

    @Test fun userSearchWildcardsAreLiteral() {
        assertEquals("%100\\%\\_\\\\done%", literalSearchPattern(" 100%_\\done "))
    }
}

