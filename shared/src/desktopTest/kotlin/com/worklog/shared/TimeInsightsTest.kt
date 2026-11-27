package com.worklog.shared

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class TimeInsightsTest {
    private val day = "2026-11-24"
    private fun span(id: String, start: Long, duration: Long, project: String? = "p", item: String? = "task", type: String? = "debug"): Pair<SessionRow, SessionIntervalRow> {
        val session = SessionRow(id, project, "ENDED", start, start + duration, duration, "boot", null, 2, false, item, type)
        return session to SessionIntervalRow("interval-$id", id, "boot", start, 1_000, start + duration, 1_000 + duration, 1_000 + duration, false)
    }
    private fun manual(id: String, source: String, seconds: Long = 600, date: String = day, project: String? = "p", item: String? = "task", type: String? = "debug") =
        ManualTimeRow(id, project, item, type, date, seconds, source, "", false, 1, 1)
    private fun review(session: SessionRow, sequence: Int, cutoff: Long? = null, excluded: Boolean = false) =
        SessionReviewRow("review-$sequence", session.id, sequence, "", cutoff, excluded, "SUMMARY", sequence.toLong())
    private fun sum(totals: List<WorkTimeTotals>) = WorkTimeTotals(totals.sumOf { it.timerMs }, totals.sumOf { it.manualExactSeconds }, totals.sumOf { it.estimatedSeconds })
    private fun assertConsistent(report: TimeInsights) {
        assertEquals(report.totals, sum(report.days.map { it.totals }))
        assertEquals(report.totals, sum(report.projects.map { it.totals }))
        assertEquals(report.totals, sum(report.workItems.map { it.totals }))
        assertEquals(report.totals, sum(report.workTypes.map { it.totals }))
    }

    @Test fun sourcesStaySeparateAndActivityDurationsCannotDoubleTheTimer() {
        val (session, interval) = span("timer", dayBounds(day).first + 3_600_000, 900_000)
        val activity = ActivityRow("activity", "revision", null, "p", day, "{}", 900, "EXACT", false, 1, 1)
        val data = JournalData(sessions = listOf(session), intervals = listOf(interval), activities = listOf(activity),
            manualTimes = listOf(manual("exact", "MANUAL_EXACT", 1_800), manual("estimate", "USER_ESTIMATE", 3_600),
                manual("deleted", "MANUAL_EXACT", 99_999).copy(deleted = true)))
        val report = data.timeInsights(TimeInsightScope(day, day), currentBoot = "boot", nowMono = Long.MAX_VALUE)
        assertEquals(WorkTimeTotals(900_000, 1_800, 3_600), report.totals)
        assertEquals(listOf("timer"), report.drillDown.sessionIds)
        assertEquals(listOf("estimate", "exact"), report.drillDown.manualTimeIds)
        assertEquals(data.workTimeTotals(day, day), report.totals)
        assertConsistent(report)
    }

    @Test fun midnightIsSplitWithoutRoundingAndRangeClipsTheFirstDay() {
        val start = dayBounds(day).second - 30_001
        val (session, interval) = span("midnight", start, 90_005)
        val data = JournalData(sessions = listOf(session), intervals = listOf(interval))
        val next = shiftDate(day, 1)
        val full = data.timeInsights(TimeInsightScope(day, next))
        assertEquals(listOf(day, next), full.days.map { it.date })
        assertEquals(listOf(30_001L, 60_004L), full.days.map { it.totals.timerMs })
        assertEquals(60_004L, data.timeInsights(TimeInsightScope(next, next)).totals.timerMs)
        assertEquals(30_001L, data.timeInsights(TimeInsightScope(day, day)).totals.timerMs)
        assertEquals(listOf("midnight"), full.days.last().drillDown.sessionIds)
        assertConsistent(full)
    }

    @Test fun springAndAutumnDstDaysUseTheirActualCalendarLength() {
        val previous = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            for ((date, hours) in listOf("2026-03-08" to 23L, "2026-11-01" to 25L)) {
                val bounds = dayBounds(date)
                val (session, interval) = span(date, bounds.first - 60_000, bounds.second - bounds.first + 120_000)
                val data = JournalData(sessions = listOf(session), intervals = listOf(interval))
                val report = data.timeInsights(TimeInsightScope(shiftDate(date, -1), shiftDate(date, 1)))
                assertEquals(listOf(60_000L, hours * 3_600_000, 60_000L), report.days.map { it.totals.timerMs })
                assertEquals(data.workTimeTotals(date, date), data.timeInsights(TimeInsightScope(date, date)).totals)
                assertConsistent(report)
            }
        } finally { TimeZone.setDefault(previous) }
    }

    @Test fun pausesCutoffsAndLatestExclusionKeepOriginalMeasurementsUntouched() {
        val start = dayBounds(day).first + 9 * 3_600_000
        val (session, first) = span("paused", start, 600_000)
        val second = first.copy(id = "second", startedWall = start + 1_800_000, startedMono = 1_801_000,
            endedWall = start + 3_000_000, endedMono = 3_001_000, checkpointMono = 3_001_000)
        val original = listOf(first, second)
        val data = JournalData(sessions = listOf(session.copy(endedAt = start + 3_000_000, knownActiveMs = 1_800_000)), intervals = original,
            sessionReviews = listOf(review(session, 2, start + 2_100_000), review(session, 1, excluded = true)))
        assertEquals(900_000L, data.timeInsights(TimeInsightScope(day, day)).totals.timerMs)
        val excluded = data.copy(sessionReviews = data.sessionReviews + review(session, 3, excluded = true)).timeInsights(TimeInsightScope(day, day))
        assertEquals(0L, excluded.totals.timerMs)
        assertTrue(excluded.days.isEmpty())
        assertTrue(excluded.drillDown.sessionIds.isEmpty())
        val restored = data.copy(sessionReviews = data.sessionReviews + review(session, 4)).timeInsights(TimeInsightScope(day, day))
        assertEquals(1_800_000L, restored.totals.timerMs)
        assertEquals(original, data.intervals)
        assertConsistent(restored)
    }

    @Test fun openCurrentBootGrowsButPausedInterruptedAndOldBootStopAtCheckpoints() {
        val start = dayBounds(day).first
        val (base, interval) = span("open", start, 60_000)
        val open = interval.copy(endedWall = null, endedMono = null)
        val data = JournalData(sessions = listOf(base.copy(state = "ACTIVE", endedAt = null)), intervals = listOf(open))
        val scope = TimeInsightScope(day, day)
        assertEquals(120_000L, data.timeInsights(scope, 121_000, "boot").totals.timerMs)
        assertEquals(60_000L, data.timeInsights(scope, 121_000, "new-boot").totals.timerMs)
        assertEquals(60_000L, data.copy(intervals = listOf(open.copy(interrupted = true))).timeInsights(scope, 121_000, "boot").totals.timerMs)
        assertEquals(60_000L, data.copy(sessions = listOf(base.copy(state = "PAUSED"))).timeInsights(scope, 121_000, "boot").totals.timerMs)
    }

    @Test fun archivedAndMissingIdsRetainTheirOwnBucketsBesideUnassigned() {
        val data = JournalData(
            projects = listOf(ProjectRow("archived", "Past work", null, "ARCHIVED", 1, 1)),
            workItems = listOf(WorkItemRow("archived", "archived", "Past task", "", "DONE", null, "", false, true, 1, 1)),
            types = listOf(WorkTypeRow("archived", "Past type", 0, 0, true)),
            manualTimes = listOf(manual("none", "MANUAL_EXACT", project = null, item = null, type = null),
                manual("old", "MANUAL_EXACT", project = "archived", item = "archived", type = "archived"),
                manual("missing", "MANUAL_EXACT", project = "missing", item = "missing", type = "missing")))
        val report = data.timeInsights(TimeInsightScope(day, day))
        for (buckets in listOf(report.projects, report.workItems, report.workTypes)) {
            assertEquals(listOf(null, "archived", "missing"), buckets.map { it.id })
            assertTrue(buckets[1].archived)
            assertFalse(buckets[1].missing)
            assertTrue(buckets[2].missing)
            assertFalse(buckets[0].missing)
            assertEquals(600L, buckets[2].totals.manualExactSeconds)
        }
        assertEquals("Past work", report.projects[1].label)
        assertEquals("Past task", report.workItems[1].label)
        assertEquals("Past type", report.workTypes[1].label)
        assertConsistent(report)
    }

    @Test fun filtersComposeAndEveryDrillDownReproducesTheShownContribution() {
        val start = dayBounds(day).second - 600_000
        val (session, interval) = span("cross", start, 1_200_000)
        val next = shiftDate(day, 1)
        val data = JournalData(sessions = listOf(session), intervals = listOf(interval), manualTimes = listOf(
            manual("included", "MANUAL_EXACT", date = next), manual("other-project", "MANUAL_EXACT", project = "other"),
            manual("none", "USER_ESTIMATE", project = null, item = null, type = null)))
        val scope = TimeInsightScope(day, next)
        val report = data.timeInsights(scope)
        for (bucket in report.days.map { it.totals to it.drillDown } + report.projects.map { it.totals to it.drillDown } +
            report.workItems.map { it.totals to it.drillDown } + report.workTypes.map { it.totals to it.drillDown }) {
            val drilled = data.timeInsights(bucket.second.scope)
            assertEquals(bucket.first, drilled.totals)
            assertEquals(bucket.second.sessionIds, drilled.drillDown.sessionIds)
            assertEquals(bucket.second.manualTimeIds, drilled.drillDown.manualTimeIds)
        }
        val combined = data.timeInsights(scope.copy(project = "p", workItem = "task", workType = "debug"))
        assertEquals(WorkTimeTotals(1_200_000, 600, 0), combined.totals)
        assertEquals(WorkTimeTotals(0, 0, 600), data.timeInsights(scope.copy(project = "UNASSIGNED", workItem = "UNASSIGNED", workType = "UNLABELLED")).totals)
        assertEquals(WorkTimeTotals(0, 0, 0), data.timeInsights(scope.copy(project = "p", workItem = "missing")).totals)
        assertConsistent(combined)
    }

    @Test fun emptyLongRangesStaySparseAndMalformedRangesAreRejected() {
        val data = JournalData(manualTimes = listOf(manual("one", "MANUAL_EXACT")))
        val report = data.timeInsights(TimeInsightScope("1900-01-01", "2100-12-31"))
        assertEquals(listOf(day), report.days.map { it.date })
        val empty = JournalData().timeInsights(TimeInsightScope(day, day))
        assertEquals(WorkTimeTotals(0, 0, 0), empty.totals)
        assertTrue(empty.projects.isEmpty())
        assertThrows(IllegalArgumentException::class.java) { data.timeInsights(TimeInsightScope("2026-02-30", day)) }
        assertThrows(IllegalArgumentException::class.java) { data.timeInsights(TimeInsightScope(day, "2026-01-01")) }
        assertConsistent(report)
    }

    @Test fun resultOrderAndReferencesDoNotDependOnDaoInputOrder() {
        val (a, first) = span("z-session", dayBounds(day).first, 1_000)
        val (b, second) = span("a-session", dayBounds(day).second, 2_000, project = "a-project")
        val data = JournalData(sessions = listOf(a, b), intervals = listOf(first, second), manualTimes = listOf(
            manual("z-manual", "MANUAL_EXACT"), manual("a-manual", "USER_ESTIMATE", date = shiftDate(day, 1))))
        val scope = TimeInsightScope(day, shiftDate(day, 1))
        assertEquals(data.timeInsights(scope), data.copy(sessions = data.sessions.reversed(), intervals = data.intervals.reversed(), manualTimes = data.manualTimes.reversed()).timeInsights(scope))
        assertEquals(listOf("a-session", "z-session"), data.timeInsights(scope).drillDown.sessionIds)
    }
}
