package com.worklog.shared

import org.junit.Assert.*
import org.junit.Test

class TimePieChartTest {
    private fun bucket(id: Int, timer: Long, manual: Long = 0, estimate: Long = 0) = TimeInsightBucket(
        id.toString(), "Project $id", false, false, WorkTimeTotals(timer, manual, estimate),
        TimeInsightDrillDown(TimeInsightScope("2026-11-01", "2026-11-30", project = id.toString()), listOf("session-$id"), listOf("manual-$id")))

    @Test fun pieKeepsSourcesSeparateAndExcludesUnrecordedTime() {
        val rows = listOf(bucket(1, 3_600_000, 600), bucket(2, 0, 1800, 900), bucket(3, 0))
        assertEquals(listOf(3600L), timePieEntries(rows, "Timer").map { it.seconds })
        assertEquals(listOf(1800L, 600L), timePieEntries(rows, "Manual exact").map { it.seconds })
        assertEquals(listOf(900L), timePieEntries(rows, "Estimates").map { it.seconds })
        assertTrue(timePieEntries(emptyList(), "Timer").isEmpty())
    }
    @Test fun longLegendUsesOtherWithoutLosingTimeOrSourceIdentities() {
        val rows = (1..30).map { bucket(it, it * 1000L) }
        val entries = timePieEntries(rows, "Timer")
        assertEquals(20, entries.size)
        assertEquals((1..30).sum().toLong(), entries.sumOf { it.seconds })
        val other = entries.last(); assertEquals("Other", other.label)
        assertEquals((1..11).map { "session-$it" }.toSet(), other.sources.sessionIds.toSet())
        assertNull(other.sources.scope.project)
        assertEquals("2026-11-01", other.sources.scope.from)
        assertEquals((1..30).map { "session-$it" }.toSet(), entries.flatMap { it.sources.sessionIds }.toSet())
    }
    @Test fun everyProjectIconHasAValidVectorAndTheCollectionContainsDistinctWorkSymbols() {
        assertEquals(listOf("briefcase-business", "database", "chart-no-axes-combined", "graduation-cap", "book-open", "code", "workflow", "brain-circuit", "zap", "folder"), projectIconChoices)
        assertEquals("folder", projectIconName("Projects"))
        assertEquals("code", projectIconName("Terminal"))
        assertEquals("database", projectIconName("Database"))
        projectIconChoices.forEach { assertEquals(24f, navIcon(it).viewportWidth) }
        assertEquals(projectIconChoices.size, projectIconChoices.map { projectGlyphPaths[it] }.distinct().size)
        assertNotEquals(navIcon("Star"), navIcon("StarFilled"))
    }
}
