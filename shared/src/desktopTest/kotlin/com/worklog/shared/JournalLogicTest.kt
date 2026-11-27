package com.worklog.shared

import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*
import java.time.LocalDate
import java.time.ZoneId
import java.util.TimeZone

class JournalLogicTest {
    private fun activity(id: String, date: String, minutes: Long?, qualifier: String? = null, project: String? = "p", d: ActivityData = ActivityData()) = ActivityRow(id, "r", null, project, date, worklogJson.encodeToString(d), minutes?.times(60), qualifier, false, 1, 1)
    @Test fun allWorkTypeColoursUseArgbRatherThanPackedColourSpaceBits() {
        workTypeColors.forEach { value ->
            val tint = workTypeTint(value)
            assertEquals(.15f, tint.alpha, .01f)
            assertEquals(androidx.compose.ui.graphics.colorspace.ColorSpaces.Srgb, tint.colorSpace)
        }
    }
    @Test fun datesAreGroupedAndFiltersComposeAcrossProjectTypeTagAndOriginalNote() {
        val rows = listOf(activity("a", "2026-11-24", null, d = ActivityData(title = "Fixed query", blockers = "Need access", tags = listOf("SQL"))), activity("b", "2026-11-25", 10, "EXACT", project = null), activity("c", "2026-11-24", null))
        val data = JournalData(projects = listOf(ProjectRow("p", "Job prep", null, "ACTIVE", 1, 1)), revisions = listOf(RevisionRow("r","n",1,"Original wording about joins","hash",1)), activities = rows, types = listOf(WorkTypeRow("debug","Debug",0,0,false)), meta = listOf(ActivityMetaRow("a","debug",pinned = true), ActivityMetaRow("c", archived = true)))
        assertEquals(listOf("b","a"), data.filteredActivities(JournalFilter()).map { it.id })
        val f = JournalFilter(search = "Job prep", project = "p", workType = "debug", tag = "sql", from = "2026-11-24", to = "2026-11-24", pinned = true, blockers = true)
        assertEquals("a", data.filteredActivities(f).single().id)
        assertEquals(2, data.filteredActivities(JournalFilter(search = "joins")).size)
        assertEquals("b", data.filteredActivities(JournalFilter(project = "UNASSIGNED")).single().id)
        assertEquals("c", data.filteredActivities(JournalFilter(archived = true)).single().id)
        assertTrue(data.filteredActivities(f.copy(from = "2026-11-25", to = "2026-11-24")).isEmpty())
    }
    @Test fun rawNotesUseCaptureContextAndReadyStatusRatherThanLosingProjectUntilApproval() {
        val note = RawNoteRow("n","r",wallTime(),wallTime()); val data = JournalData(notes = listOf(note), revisions = listOf(RevisionRow("r","n",1,"Practised joins","hash",wallTime())), contexts = listOf(NoteContextRow("n","p","learn")), types = listOf(WorkTypeRow("learn","Learn",0,0,false)), runs = listOf(ExtractionRow("run","r","hash","model","READY","{}",null,1,1)))
        assertEquals("n",data.filteredNotes(JournalFilter(project = "p",workType = "learn",review = "Needs review")).single().id)
        assertTrue(data.filteredNotes(JournalFilter(project = "UNASSIGNED")).isEmpty())
        assertTrue(data.filteredNotes(JournalFilter(review = "Approved")).isEmpty())
    }
    @Test fun totalsKeepEstimatesAndUnknownSeparateAndNeverAddSessionTime() {
        val rows = listOf(activity("a","2026-11-24",10,"EXACT"),activity("b","2026-11-24",20,"APPROXIMATE"),activity("c","2026-11-24",null),activity("d","2026-11-24",15,"UNCERTAIN"),activity("e","2026-11-24",90,"EXACT").copy(stale=true))
        val t = activityTotals(rows);assertEquals(4,t.count);assertEquals(600L,t.explicitSeconds);assertEquals(1200L,t.estimatedSeconds);assertEquals(2,t.unknown);assertTrue(timeSummary(t).contains("unknown"))
    }
    @Test fun midnightPauseAndRebootIntervalsAreAllocatedWithoutUnknownGaps() {
        val start = dayBounds("2026-11-24").second - 30*60*1000
        val ended = SessionIntervalRow("i","s","boot",start,1000,start+60*60*1000,1000+60*60*1000,1000+60*60*1000,false)
        assertEquals(30*60*1000L,sessionTimeInRange(listOf(ended),"2026-11-24","2026-11-24","boot",99_999_999))
        assertEquals(30*60*1000L,sessionTimeInRange(listOf(ended),"2026-11-25","2026-11-25","boot",99_999_999))
        val interrupted = ended.copy(endedWall=null,endedMono=null,checkpointMono=1000+10*60*1000,interrupted=true)
        assertEquals(10*60*1000L,sessionTimeInRange(listOf(interrupted),"2026-11-24","2026-11-25","new-boot",99_999_999))
        val t = activityTotals(listOf(activity("a","2026-11-24",10,"EXACT")));assertEquals(600L,t.explicitSeconds)
    }
    @Test fun localBoundariesRespectDstAndDatePickerUsesUtcCalendarDate() {
        val original = TimeZone.getDefault()
        try {
            TimeZone.setDefault(TimeZone.getTimeZone("America/New_York"))
            val spring = dayBounds("2026-03-08"); val autumn = dayBounds("2026-11-01")
            assertEquals(23*60*60*1000L,spring.second-spring.first);assertEquals(25*60*60*1000L,autumn.second-autumn.first)
            val picker = LocalDate.parse("2026-03-08").atStartOfDay(ZoneId.of("UTC")).toInstant().toEpochMilli();assertEquals("2026-03-08",isoDateFromUtc(picker))
            assertEquals("2026-11-23",weekStart("2026-11-26"));assertEquals(7,daysInRange("2026-11-23","2026-11-29").size)
        } finally { TimeZone.setDefault(original) }
    }
}
