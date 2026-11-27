package com.worklog.shared

import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*
import java.nio.file.Files

class RepositoryTest {
    private fun services() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("No model in this test")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    private fun path() = Files.createTempDirectory("worklog-test").resolve("journal.db").toString()
    private suspend fun activity(r: Repository, note: RawNoteRow, minutes: String = "", project: String? = null) = r.saveActivity(null, note.currentRevisionId, null, project, "2026-11-26", ActivityData(workPerformed = "Investigated missing records"), minutes, "EXACT")
    @Test fun noteAndProjectAssociationSurviveReopening() = runBlocking {
        val path = path(); var db = openDatabase(path); var r = Repository(db, services()); r.initialize()
        r.project(null, "Energy", "Research"); val project = r.dao.projectList().single(); val note = r.capture("  Original wording, unchanged.\n"); val a = activity(r, note, "25", project.id)
        db.close(); db = openDatabase(path); r = Repository(db, services()); r.initialize()
        assertEquals("  Original wording, unchanged.\n", r.dao.revision(note.currentRevisionId)!!.text)
        assertEquals(project.id, r.dao.activity(a.id)!!.projectId); assertEquals(1500L, r.dao.activity(a.id)!!.durationSeconds)
        db.close()
    }
    @Test fun editingStructuredFieldsKeepsOriginalAndUpdatesTimestamp() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); val note = r.capture("Looked into the pipeline"); val a = activity(r, note)
        val edit = r.saveActivity(a.id, a.revisionId, null, null, a.workDate, a.details().copy(blockers = "Dataset unavailable"), "", "EXACT")
        assertEquals(a.createdAt, edit.createdAt); assertTrue(edit.updatedAt > a.updatedAt); assertEquals("Looked into the pipeline", r.dao.revision(a.revisionId)!!.text); db.close()
    }
    @Test fun rawRevisionPreservesHistoryAndExcludesStaleActivitiesFromReports() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); val n = r.capture("Original"); activity(r, n, "10"); r.revise(n.id, "Explicitly edited original")
        assertEquals("Original", r.dao.revision(n.currentRevisionId)!!.text); assertEquals(2, r.dao.revisions().first().size)
        assertTrue(r.dao.activityList().single().stale); assertTrue(buildReport("2026-11-26", "2026-11-26", r.dao.activityList(), emptyList()).activities.isEmpty()); db.close()
    }
    @Test fun invalidDurationAndDateRejectedWithoutLosingNote() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); val n = r.capture("Saved before validation")
        for (duration in listOf("0", "-1", "1.2", "abc", "2147483648", "99999999999999999999999")) assertThrows(IllegalArgumentException::class.java) { runBlocking { activity(r, n, duration) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(null, n.currentRevisionId, null, null, "2026-02-30", ActivityData(), "", "EXACT") } }
        assertNotNull(r.dao.note(n.id)); assertTrue(r.dao.activityList().isEmpty()); db.close()
    }
    @Test fun archivePreservesHistoryAndPreventsNewAssociation() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); r.project(null,"Project",""); val p = r.dao.projectList().single(); val n = r.capture("A note"); activity(r,n,project=p.id); r.archive(p)
        assertEquals(p.id,r.dao.activityList().single().projectId)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { activity(r, n, project=p.id) } }; r.archive(r.dao.project(p.id)!!); assertEquals("ACTIVE",r.dao.project(p.id)!!.status); db.close()
    }
    @Test fun tagRenameAndDeleteUpdateActivitiesButPreserveOriginalNotes() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize()
        val note = r.capture("Worked on the dashboard")
        val activity = r.saveActivity(null, note.currentRevisionId, null, null, "2026-11-26",
            ActivityData(workPerformed = "Updated dashboard", tags = listOf("design", "frontend")), "", "EXACT")
        val design = r.dao.tags().single { it.name == "design" }
        val renamed = r.saveTag(design.id, "Visual design")
        val afterRename = r.dao.activity(activity.id)!!
        assertEquals(renamed.id, design.id)
        assertEquals(listOf("visual design", "frontend"), afterRename.details().tags)
        assertTrue(r.dao.activityTags().any { it.activityId == activity.id && it.tagId == design.id })
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveTag(null, "FRONTEND") } }
        r.deleteTag(design.id)
        assertEquals(listOf("frontend"), r.dao.activity(activity.id)!!.details().tags)
        assertFalse(r.dao.tags().any { it.id == design.id })
        assertEquals("Worked on the dashboard", r.dao.revision(note.currentRevisionId)!!.text)
        db.close()
    }
    @Test fun starterTagsSeedOnceAndRespectLaterEdits() = runBlocking {
        val path = path(); var db = openDatabase(path); var r = Repository(db, services()); r.initialize()
        assertEquals(starterTags.toSet(), r.dao.tags().map { it.name }.toSet())
        val removed = r.dao.tags().first()
        r.deleteTag(removed.id)
        r.saveTag(null, "personal")
        db.close()
        db = openDatabase(path); r = Repository(db, services()); r.initialize()
        assertEquals((starterTags - removed.name + "personal").toSet(), r.dao.tags().map { it.name }.toSet())
        db.close()
    }
    @Test fun unusedWorkTypesCanBeDeletedButHistoryReferencedTypesAreProtected() = runBlocking {
        val path = path(); var db = openDatabase(path); var r = Repository(db, services()); r.initialize()
        val used = r.dao.workTypeList().single { it.name == "Develop" }
        val failure = assertThrows(IllegalArgumentException::class.java) { runBlocking { r.deleteWorkType(used.id) } }
        assertTrue(failure.message.orEmpty().contains("Archive it"))
        assertTrue(r.dao.workTypeList().any { it.id == used.id })
        r.saveWorkType(null, "Deep focus", 0xff7aa2f7L)
        val unused = r.dao.workTypeList().single { it.name == "Deep focus" }
        r.preference("captureType", unused.id)
        r.deleteWorkType(unused.id)
        assertNull(r.dao.preference("captureType"))
        db.close()
        db = openDatabase(path); r = Repository(db, services()); r.initialize()
        assertFalse(r.dao.workTypeList().any { it.id == unused.id })
        assertTrue(r.dao.workTypeList().any { it.id == used.id })
        db.close()
    }
    @Test fun failedInferenceLeavesRawNoteAndFailureRecord() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); val n = r.capture("No model can rewrite this"); r.preference("model","test.gguf"); val run = r.extract(n.currentRevisionId)
        assertEquals("FAILED",run.status); assertEquals("No model can rewrite this",r.dao.revision(n.currentRevisionId)!!.text); assertTrue(r.dao.activityList().isEmpty()); db.close()
    }
    @Test fun pausedSessionDoesNotAccrueAndOnlyOneCurrentSession() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); r.startSession(null); val s = r.dao.currentSession()!!
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.startSession(null) } }
        r.changeSession(s.id,"pause",s.revision); val paused = r.dao.currentSession()!!; val elapsed = r.elapsed(paused); Thread.sleep(40); assertEquals(elapsed,r.elapsed(paused))
        r.changeSession(s.id,"resume",s.revision) // stale action is ignored
        assertEquals("PAUSED",r.dao.currentSession()!!.state)
        r.changeSession(s.id,"end",paused.revision); assertNull(r.dao.currentSession()); db.close()
    }
    @Test fun rebootExcludesUnknownTimeAndRequestsReview() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); r.startSession(null); val s = r.dao.currentSession()!!; r.dao.putSession(s.copy(bootId="previous-boot",knownActiveMs=1000)); r.initialize(); val recovered=r.dao.currentSession()!!
        assertEquals("INTERRUPTED",recovered.state); assertTrue(recovered.recoveryRequired); assertEquals(1000L,r.elapsed(recovered)); db.close()
    }
    @Test fun deterministicReportsSeparateExactApproximateAndMissing() = runBlocking {
        val db = openDatabase(path()); val r = Repository(db, services()); r.initialize(); val n = r.capture("Time was explicitly entered"); activity(r,n,"5"); activity(r,n)
        r.saveActivity(null,n.currentRevisionId,null,null,"2026-11-26",ActivityData(),"20","APPROXIMATE")
        val report=buildReport("2026-11-26","2026-11-26",r.dao.activityList(),emptyList()); assertEquals(300L,report.exactSeconds); assertEquals(1200L,report.approximateSeconds); assertEquals(1,report.unknownDurationCount); assertTrue(report.markdown().contains(n.currentRevisionId)); assertEquals(report,worklogJson.decodeFromString<WorkReport>(report.json())); db.close()
    }
    @Test fun deletionCascadesOnlyExplicitlyDeletedNote() = runBlocking {
        val db=openDatabase(path());val r=Repository(db,services());r.initialize();val n=r.capture("Delete me explicitly");activity(r,n);val kept=r.capture("Keep me");r.deleteNote(n.id)
        assertNull(r.dao.revision(n.currentRevisionId));assertTrue(r.dao.activityList().isEmpty());assertNotNull(r.dao.note(kept.id));db.close()
    }
    @Test fun portableExportIncludesExactRawHistoryAndSessionRelationships() = runBlocking {
        val db=openDatabase(path());val r=Repository(db,services());r.initialize();val n=r.capture("  Export this exact text\n");val a=activity(r,n);r.startSession(null);val session=r.dao.currentSession()!!;r.linkSession(session.id,a.id)
        val export=worklogJson.decodeFromString<JournalExport>(r.exportJournal())
        assertEquals("  Export this exact text\n",export.revisions.single().text);assertEquals(n.id,export.notes.single().id);assertEquals(a.id,export.sessionActivities.single().activityId);assertEquals(1,export.intervals.size);db.close()
    }
    @Test fun approvalOfMultipleCandidatesIsExplicitAndDuplicateSafe() = runBlocking {
        val db=openDatabase(path());val r=Repository(db,services());r.initialize();val n=r.capture("Investigated a blocker and discussed next steps.");val rev=r.dao.revision(n.currentRevisionId)!!;val candidates = listOf(0, 1).map { Candidate(it, emptyList(), null, null, "UNKNOWN", "Investigated a blocker", null, null, "UNKNOWN", null, null, null, null, null, null, null, emptyList(), emptyList(), listOf(Grounding("workPerformed", "Investigated a blocker"))) };val run=ExtractionRow(newId(),rev.id,rev.hash,"test-model","READY",worklogJson.encodeToString(ExtractionResult(1,rev.id,candidates)),null,wallTime(),wallTime());r.dao.putRun(run)
        for (index in 0..1) r.saveActivity(null,rev.id,run.id,null,"2026-11-26",ActivityData(sourceCandidateIndex=index),"","EXACT")
        assertEquals(2,r.dao.activityList().size)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(null,rev.id,run.id,null,"2026-11-26",ActivityData(sourceCandidateIndex=0),"","EXACT") } }
        r.revise(n.id,"Explicit revision")
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(null,rev.id,run.id,null,"2026-11-26",ActivityData(sourceCandidateIndex=2),"","EXACT") } };db.close()
    }

    @Test fun plannedTimeCannotBecomeRecordedActivityTime() = runBlocking {
        val db=openDatabase(path());val r=Repository(db,services());r.initialize();val n=r.capture("Plan to spend two hours tomorrow.")
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(null,n.currentRevisionId,null,null,"2026-11-26",ActivityData(workStatus="PLANNED"),"120","EXACT") } }
        assertNotNull(r.dao.note(n.id));assertTrue(r.dao.activityList().isEmpty());db.close()
    }

}
