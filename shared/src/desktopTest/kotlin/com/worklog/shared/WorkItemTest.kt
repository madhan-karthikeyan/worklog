package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.*
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class WorkItemTest {
    private fun platform() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    private suspend fun fixture(block: suspend (Repository, File) -> Unit) {
        val directory = Files.createTempDirectory("worklog-tasks").toFile(); val db = openDatabase(File(directory, "journal.db").path)
        try { val r = Repository(db, platform()); r.initialize(); block(r, directory) } finally { db.close(); directory.deleteRecursively() }
    }
    @Test fun versionFourMigratesAllOriginalColumnsWithoutChangingNotesDraftsAttachmentsOrSessions() = runBlocking<Unit> {
        val directory = Files.createTempDirectory("worklog-v5-migration").toFile(); val path = File(directory, "journal.db").path
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/4.json").readText()).jsonObject["database"]!!.jsonObject
        BundledSQLiteDriver().open(path).use { c ->
            schema["entities"]!!.jsonArray.forEach { value -> val e = value.jsonObject; val name = e["tableName"]!!.jsonPrimitive.content
                c.execSQL(e["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name)); e["indices"]?.jsonArray?.forEach { c.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", name)) }
            }
            c.execSQL("INSERT INTO projects VALUES ('p','Keep project','Original','ACTIVE',10,20)")
            c.execSQL("INSERT INTO raw_notes VALUES ('n','r',10,20)")
            c.prepare("INSERT INTO raw_revisions VALUES ('r','n',1,?,?,10)").use { s -> s.bindText(1,"  Keep exact raw note 👩‍💻\n"); s.bindText(2,sha256("  Keep exact raw note 👩‍💻\n")); s.step() }
            c.execSQL("INSERT INTO note_context VALUES ('n','p',NULL)")
            c.execSQL("INSERT INTO capture_drafts VALUES ('draft','Keep unfinished','p',NULL,NULL,NULL,NULL,30,0,NULL,0)")
            c.execSQL("INSERT INTO attachments VALUES ('file',NULL,NULL,'keep.txt','text/plain','attachments/file','hash',4,30,'n',NULL,'Keep caption',NULL)")
            c.execSQL("INSERT INTO work_sessions VALUES ('session','p','PAUSED',10,NULL,1234,'boot',NULL,7,0)")
            c.execSQL("PRAGMA user_version=4")
        }
        val db = openDatabase(path)
        try {
            val d = db.dao(); assertEquals("  Keep exact raw note 👩‍💻\n", d.revision("r")!!.text); assertEquals("Keep unfinished", d.draft("draft")!!.text)
            assertEquals("Keep caption", d.attachmentList().single().caption); assertEquals(1234L, d.session("session")!!.knownActiveMs); assertEquals(7L, d.session("session")!!.revision)
            assertNull(d.context("n")!!.workItemId); assertNull(d.session("session")!!.workItemId); assertNull(d.session("session")!!.workTypeId); assertNull(d.draft("draft")!!.workItemId)
            assertTrue(d.workItemList().isEmpty()); assertTrue(d.manualTimeList().isEmpty())
        } finally { db.close(); directory.deleteRecursively() }
    }
    @Test fun draftAndDirectCaptureKeepTaskContextAndRejectMismatchedProjects() = runBlocking<Unit> { fixture { r, _ ->
        r.project(null, "Job prep", ""); val p = r.dao.projectList().single(); val task = r.saveWorkItem(null, p.id, "Learn Pandas")
        val draft = r.ensureDraft(); r.saveDraft(draft.copy(text = "Practised groupby", projectId = p.id, workItemId = task.id, updatedAt = draft.updatedAt + 1))
        val saved = r.captureDraft(draft.id); assertEquals(task.id, r.dao.context(saved.note.id)!!.workItemId); assertNull(saved.draft.workItemId)
        assertEquals(task.id, r.dao.context(r.capture("Another note", p.id, workItemId = task.id).id)!!.workItemId)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.capture("Wrong context", workItemId = task.id) } }
        assertEquals(2, r.dao.noteList().size)
        r.changeNoteContext(saved.note.id, p.id, null); assertEquals(task.id, r.dao.context(saved.note.id)!!.workItemId)
        r.changeNoteContext(saved.note.id, p.id, null, ""); assertNull(r.dao.context(saved.note.id)!!.workItemId)
    } }
    @Test fun sessionLinkedCaptureRetainsItsTaskContext() = runBlocking<Unit> { fixture { r, _ ->
        r.project(null, "Job Prep", ""); val project = r.dao.projectList().single(); val task = r.saveWorkItem(null, project.id, "Learn Pandas")
        val session = r.startSession(project.id, task.id)
        val draft = r.ensureDraft(); r.saveDraft(draft.copy(text = "Practised groupby", projectId = project.id, workItemId = task.id, updatedAt = draft.updatedAt + 1))
        val saved = r.captureDraft(draft.id, session.id)
        assertEquals(task.id, r.dao.context(saved.note.id)!!.workItemId)
        assertEquals(session.id, r.dao.context(saved.note.id)!!.sessionId)
        assertEquals(task.id, r.dao.session(session.id)!!.workItemId)
    } }
    @Test fun archivingAndDeletionPreserveTaskHistoryAndPreventReparenting() = runBlocking<Unit> { fixture { r, _ ->
        r.project(null, "Project", ""); val p = r.dao.projectList().single(); val task = r.saveWorkItem(null, p.id, "Investigate parser")
        val note = r.capture("Found a missing header", p.id, workItemId = task.id)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.deleteEmptyWorkItem(task.id) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveWorkItem(task.id, null, "Moved") } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.deleteEmptyProject(p) } }
        r.archiveWorkItem(task.id, true); assertNotNull(r.dao.note(note.id)); assertTrue(r.dao.workItem(task.id)!!.archived)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.startSession(p.id, task.id) } }
        r.archiveWorkItem(task.id, false); assertFalse(r.dao.workItem(task.id)!!.archived)
    } }
    @Test fun taskSwitchIsAtomicAndRejectsStaleOrInvalidDestinationsWithoutEndingCurrentSession() = runBlocking<Unit> { fixture { r, _ ->
        val first = r.saveWorkItem(null, null, "First"); val second = r.saveWorkItem(null, null, "Second")
        r.startSession(null, first.id); val session = r.dao.currentSession()!!
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.switchSession(session.id, session.revision, null, "missing", null) } }
        assertEquals(session, r.dao.currentSession())
        r.changeSession(session.id, "pause", session.revision); val paused = r.dao.currentSession()!!
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.switchSession(session.id, session.revision, null, second.id, null) } }
        assertEquals(paused, r.dao.currentSession())
        val next = r.switchSession(paused.id, paused.revision, null, second.id, null)
        assertEquals("ENDED", r.dao.session(paused.id)!!.state); assertEquals(second.id, next.workItemId)
        assertEquals(1, r.dao.sessionList().count { it.state != "ENDED" }); assertEquals(1, r.dao.intervals().count { it.endedMono == null })
    } }
    @Test fun concurrentStartsCannotCreateOverlappingTimers() = runBlocking<Unit> { fixture { r, _ ->
        val results = coroutineScope { List(2) { async(Dispatchers.Default) { runCatching { r.startSession(null) }.isSuccess } }.awaitAll() }
        assertEquals(1, results.count { it }); assertEquals(1, r.dao.sessionList().size)
    } }
    @Test fun rebootRecoveryClosesOldIntervalBeforeResumeSoPausedTimeCannotKeepGrowing() = runBlocking<Unit> { fixture { r, _ ->
        val task = r.saveWorkItem(null, null, "Interrupted task"); val s = r.startSession(null, task.id)
        val oldInterval = r.dao.intervals().single()
        r.dao.putSession(s.copy(bootId = "previous-boot", knownActiveMs = 1000))
        r.dao.putInterval(oldInterval.copy(bootId = "previous-boot", checkpointMono = oldInterval.startedMono + 1000))
        r.initialize()
        val recovered = r.dao.currentSession()!!; assertEquals("INTERRUPTED", recovered.state); assertTrue(recovered.recoveryRequired)
        assertEquals(oldInterval.startedMono + 1000, r.dao.intervals().single().endedMono)
        r.changeSession(s.id, "resume", recovered.revision)
        assertEquals(1, r.dao.intervals().count { it.endedMono == null })
        val resumed = r.dao.currentSession()!!; r.changeSession(s.id, "pause", resumed.revision)
        val intervals = r.dao.intervals(); assertTrue(intervals.all { it.endedMono != null })
        assertEquals(sessionTimeInRange(intervals, today(), today()), sessionTimeInRange(intervals, today(), today(), nowMono = monotonicTime() + 3_600_000))
        assertEquals(task.id, r.dao.currentSession()!!.workItemId)
    } }
    @Test fun manualExactEstimatedEditsAndRemovalHaveAuditHistoryAndValidation() = runBlocking<Unit> { fixture { r, _ ->
        val item = r.saveWorkItem(null, null, "Research")
        val exact = r.saveManualTime(null, null, item.id, null, today(), "45", "MANUAL_EXACT", "Forgot timer")
        val estimate = r.saveManualTime(null, null, item.id, null, today(), "120", "USER_ESTIMATE", "Around two hours")
        assertEquals(2700L, exact.durationSeconds); assertEquals("USER_ESTIMATE", estimate.source)
        for (bad in listOf("0", "-1", "abc", "1.5", "1501")) assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveManualTime(null, null, null, null, today(), bad, "MANUAL_EXACT", "") } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveManualTime(null, null, null, null, shiftDate(today(), 1), "20", "MANUAL_EXACT", "") } }
        val edited = r.saveManualTime(exact.id, null, item.id, null, today(), "50", "MANUAL_EXACT", "Correction")
        assertEquals(exact.createdAt, edited.createdAt); assertTrue(edited.updatedAt > exact.updatedAt)
        r.removeManualTime(exact.id); assertTrue(r.dao.manualTime(exact.id)!!.deleted); assertEquals(4, r.dao.timeEditList().size)
        val snap = snapshotDatabase(r.db); validateSnapshot(snap)
        r.restoreBackup(snap); assertEquals(4, r.dao.timeEditList().size); assertTrue(r.dao.manualTime(exact.id)!!.deleted)
    } }
    @Test fun taskTimeSeparatesSourcesAndNeverAddsActivityOrDuplicateSessionLinks() = runBlocking<Unit> { fixture { r, _ ->
        val item = r.saveWorkItem(null, null, "Learn SQL"); val n = r.capture("Worked for 30 minutes", workItemId = item.id)
        val a = r.saveActivity(null, n.currentRevisionId, null, null, today(), ActivityData(), "30", "EXACT")
        val started = dayBounds(today()).first + 3_600_000
        val session = SessionRow(newId(), null, "ENDED", started, started + 900_000, 900_000, "test-boot", null, 2, false, item.id)
        val interval = SessionIntervalRow(newId(), session.id, "test-boot", started, 1000, started + 900_000, 901000, 901000, false)
        r.dao.putSession(session); r.dao.putInterval(interval); r.linkSession(session.id, a.id); r.linkSession(session.id, a.id)
        r.saveManualTime(null, null, item.id, null, today(), "45", "MANUAL_EXACT", ""); r.saveManualTime(null, null, item.id, null, today(), "120", "USER_ESTIMATE", "")
        val d = JournalData(notes = r.dao.noteList(), revisions = r.dao.revisionList(), contexts = r.dao.contextList(), activities = r.dao.activityList(), workItems = r.dao.workItemList(), sessions = r.dao.sessionList(), intervals = r.dao.intervals(), manualTimes = r.dao.manualTimeList())
        assertEquals(WorkTimeTotals(900_000, 2700, 7200), d.workTimeTotals(today(), today(), workItem = item.id))
        assertEquals(1, d.filteredActivities(JournalFilter(workItem = item.id)).size)
        assertEquals(1, d.filteredNotes(JournalFilter(workItem = item.id, capturesOnly = true)).size)
        assertEquals(1, d.filteredActivities(JournalFilter(search = "Learn SQL")).size)
    } }
    @Test fun midnightCrossingTaskTimeAndWorkTypeFiltersKeepDateAndSourceBoundaries() = runBlocking<Unit> { fixture { r, _ ->
        val item = r.saveWorkItem(null, null, "Cross-midnight investigation"); val type = r.dao.workTypeList().first { it.name == "Debug" }
        val start = dayBounds(today()).first - 600_000
        val s = SessionRow(newId(), null, "ENDED", start, start + 1_200_000, 1_200_000, "test", null, 2, false, item.id, type.id)
        r.dao.putSession(s); r.dao.putInterval(SessionIntervalRow(newId(), s.id, "test", start, 1000, start + 1_200_000, 1_201_000, 1_201_000, false))
        r.saveManualTime(null, null, item.id, type.id, today(), "15", "MANUAL_EXACT", "")
        val data = JournalData(sessions = r.dao.sessionList(), intervals = r.dao.intervals(), manualTimes = r.dao.manualTimeList())
        assertEquals(WorkTimeTotals(600_000, 900, 0), data.workTimeTotals(today(), today(), workItem = item.id, workType = type.id))
        assertEquals(WorkTimeTotals(600_000, 0, 0), data.workTimeTotals(shiftDate(today(), -1), shiftDate(today(), -1), workItem = item.id, workType = type.id))
        assertEquals(WorkTimeTotals(0, 0, 0), data.workTimeTotals(today(), today(), workType = "UNLABELLED"))
    } }
    @Test fun anExplicitStandaloneTaskBlocksModelProjectReassignmentAndKeepsItsProvenance() = runBlocking<Unit> {
        val directory = Files.createTempDirectory("worklog-task-ai-context").toFile(); val db = openDatabase(File(directory, "journal.db").path)
        var observedPrompt = ""; var observedGrammar = ""
        val r = Repository(db, object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String {
                observedPrompt = prompt; observedGrammar = grammar
                return """{"title":"SQL joins","type":"Learn","tags":["SQL"],"project":null,"facts":[{"kind":"work","quote":"Practised SQL joins"}]}"""
            }
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        })
        try {
            r.initialize(); r.project(null, "A tempting project", ""); val p = r.dao.projectList().single(); val task = r.saveWorkItem(null, null, "Standalone SQL practice")
            r.preference("model", "fake.gguf"); val note = r.capture("Practised SQL joins", workItemId = task.id)
            val run = r.extract(note.currentRevisionId)
            assertEquals("READY", run.status); assertFalse(observedPrompt.contains(p.id)); assertFalse(observedGrammar.contains(p.id))
            val candidate = decodeExtraction(run.json!!).activities.single(); assertTrue(candidate.projectCandidateIds.isEmpty())
            val activity = r.saveActivity(null, note.currentRevisionId, run.id, null, today(), candidate.toData(), "", "EXACT")
            assertNull(activity.projectId); assertEquals(task.id, r.dao.context(note.id)!!.workItemId)
        } finally { db.close(); directory.deleteRecursively() }
    }
}
