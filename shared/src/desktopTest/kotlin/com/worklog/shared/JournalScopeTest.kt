package com.worklog.shared

import org.junit.Assert.*
import org.junit.Test

class JournalScopeTest {
    @Test fun datePresetsReplaceOnlyDatesAndRetainSearchAndContext() {
        val original = JournalFilter(search = "retry", project = "p", workItem = "task", workType = "type",
            tag = "release", from = "2020-02-01", to = "2020-03-01", evidence = true, capturesOnly = true)
        val reference = "2026-01-01"
        val all = original.withDatePreset("All dates", reference)
        assertEquals(original.copy(from = "", to = ""), all)
        assertEquals(original.copy(from = "2025-12-29", to = reference), original.withDatePreset("This week", reference))
        assertEquals(original.copy(from = "2025-12-31", to = "2025-12-31"), original.withDatePreset("Yesterday", reference))
        assertEquals(original.copy(from = "2026-01-01", to = reference), original.withDatePreset("This month", reference))
        assertEquals(original, original.withDatePreset("Custom range", reference))
    }

    @Test fun scopeLabelsExposeOpenBoundsAndUnassignedValuesWithoutInternalSentinels() {
        val filter = JournalFilter(project = "UNASSIGNED", workItem = "UNASSIGNED", workType = "UNLABELLED", from = "", to = "2026-11-27", review = "Needs review")
        val description = filter.scopeDescription(JournalData())
        assertTrue(description.contains("Any date – 2026-11-27"))
        assertTrue(description.contains("No project")); assertTrue(description.contains("No work item")); assertTrue(description.contains("Unlabelled"))
        assertTrue(description.contains("Needs review")); assertFalse(description.contains("UNASSIGNED"))
        assertEquals("All dates", JournalFilter().scopeDescription(JournalData()))
    }
}
