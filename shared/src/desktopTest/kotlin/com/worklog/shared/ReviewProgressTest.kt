package com.worklog.shared

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.file.Files

class ReviewProgressTest {
    private val text = "Investigated a blocker. Discussed next steps."
    private fun candidate(index: Int) = Candidate(index, emptyList(), null, null, "UNKNOWN", "Investigated a blocker", null, null, "UNKNOWN", null, null, null, null, null, null, null, emptyList(), emptyList(), listOf(Grounding("workPerformed", "Investigated a blocker")))
    private fun platform() = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    private suspend fun fixture(block: suspend (Repository, File) -> Unit) {
        val dir = Files.createTempDirectory("worklog-review-progress").toFile()
        val db = openDatabase(File(dir, "journal.db").path)
        try { val r = Repository(db, platform()); r.initialize(); block(r, dir) } finally { db.close(); dir.deleteRecursively() }
    }
    private suspend fun proposal(r: Repository, indices: List<Int> = listOf(2, 7)): ExtractionRow {
        val note = r.capture(text); val revision = r.dao.revision(note.currentRevisionId)!!
        return ExtractionRow(newId(), revision.id, revision.hash, "fixture", "READY", worklogJson.encodeToString(ExtractionResult(1, revision.id, indices.map(::candidate))), null, wallTime(), wallTime()).also { r.dao.putRun(it) }
    }
    private suspend fun save(r: Repository, run: ExtractionRow, index: Int) = r.saveActivity(null, run.revisionId, run.id, null, today(), candidate(index).toData(), "", "EXACT")
    private suspend fun journal(r: Repository) = JournalData(notes = r.dao.noteList(), revisions = r.dao.revisionList(), runs = r.dao.runList(), activities = r.dao.activityList(), reviewDecisions = r.dao.reviewDecisionList())

    @Test fun partialProgressUsesStableIndicesAndSurvivesReopening() = runBlocking<Unit> { fixture { r, dir ->
        val run = proposal(r)
        val initial = r.extractionReviewProgress(run.id)
        assertEquals(2, initial.remaining); assertEquals(2, initial.nextCandidateIndex)
        val activity = save(r, run, 2)
        val partial = r.extractionReviewProgress(run.id)
        assertEquals(1, partial.saved); assertEquals(1, partial.remaining); assertEquals(7, partial.nextCandidateIndex)
        assertEquals(activity.id, partial.candidates.first().activityId)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.finishExtractionReview(run.id) } }
        val other = openDatabase(File(dir, "journal.db").path)
        try { assertEquals(partial, Repository(other, platform()).extractionReviewProgress(run.id)) } finally { other.close() }
        val complete = r.skipReviewCandidate(run.id, 7)
        assertTrue(complete.complete); assertEquals(1, complete.saved); assertEquals(1, complete.skipped); assertNull(complete.nextCandidateIndex)
        assertEquals(1, r.dao.activityList().size)
        r.finishExtractionReview(run.id)
        assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
        assertEquals(run.json, r.dao.run(run.id)!!.json)
    } }

    @Test fun allSkippedIsReviewedWithoutInventingAnApprovedActivity() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        r.skipReviewCandidate(run.id, 2); val once = r.skipReviewCandidate(run.id, 7)
        assertEquals(once, r.skipReviewCandidate(run.id, 7))
        val complete = r.finishExtractionReview(run.id)
        assertEquals(0, complete.saved); assertEquals(2, complete.skipped); assertTrue(complete.complete)
        assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
        assertTrue(r.dao.activityList().isEmpty()); assertEquals(2, r.dao.reviewDecisionList().size)
        val data = journal(r); val note = data.notes.single()
        assertEquals("Suggestions reviewed", data.reviewStatus(note))
        assertEquals(note.id, data.filteredNotes(JournalFilter(capturesOnly = true)).single().id)
        assertTrue(data.filteredActivities(JournalFilter(review = "Approved")).isEmpty())
    } }

    @Test fun partialAndLegacyReviewRemainsDiscoverableAfterTheFirstSavedActivity() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        save(r, run, 2)
        var data = journal(r); var note = data.notes.single()
        assertEquals("Needs review", data.reviewStatus(note)); assertEquals(note.id, data.unorganised().single().id)
        assertEquals(note.id, data.filteredNotes(JournalFilter(review = "Needs review")).single().id)
        r.skipReviewCandidate(run.id, 7); r.finishExtractionReview(run.id)
        data = journal(r); note = data.notes.single()
        assertEquals("Organised", data.reviewStatus(note)); assertTrue(data.filteredNotes(JournalFilter(review = "Needs review")).isEmpty())
    } }

    @Test fun staleRevisionHashAndInvalidIndexCannotWriteAnyDecision() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        for (index in listOf(0, 1, 9)) assertThrows(IllegalArgumentException::class.java) { runBlocking { r.skipReviewCandidate(run.id, index) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { save(r, run, 0) } }
        r.dao.putRun(run.copy(sourceHash = "different"))
        assertFalse(r.extractionReviewProgress(run.id).current)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.skipReviewCandidate(run.id, 2) } }
        r.dao.putRun(run)
        val revision = r.dao.revision(run.revisionId)!!
        r.revise(revision.noteId, "Updated original note")
        assertFalse(r.extractionReviewProgress(run.id).current)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { save(r, run, 2) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.skipReviewCandidate(run.id, 2) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.finishExtractionReview(run.id) } }
        assertTrue(r.dao.reviewDecisionList().isEmpty()); assertTrue(r.dao.activityList().isEmpty())
    } }

    @Test fun concurrentSaveSaveAndSaveSkipCommitOneDecisionAndAtMostOneActivity() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        val saved = coroutineScope { List(2) { async(Dispatchers.Default) { runCatching { save(r, run, 2) }.isSuccess } }.awaitAll() }
        assertEquals(1, saved.count { it }); assertEquals(1, r.dao.activityList().size)
        val mixed = coroutineScope { listOf(async(Dispatchers.Default) { runCatching { save(r, run, 7) }.isSuccess },
            async(Dispatchers.Default) { runCatching { r.skipReviewCandidate(run.id, 7) }.isSuccess }).awaitAll() }
        assertEquals(1, mixed.count { it })
        val progress = r.extractionReviewProgress(run.id)
        assertTrue(progress.complete); assertEquals(2, r.dao.reviewDecisionList().size)
        assertEquals(progress.saved, r.dao.activityList().size)
    } }

    @Test fun savedActivityDeletionLeavesATombstoneAndDoesNotRecreateTheSuggestion() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r, listOf(7)); val activity = save(r, run, 7)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(activity.id, activity.revisionId, null, null, today(), activity.details(), "", "EXACT") } }
        val edited = r.saveActivity(activity.id, activity.revisionId, run.id, null, today(), activity.details().copy(title = "Reviewed title"), "", "EXACT")
        assertEquals(activity.id, edited.id); assertEquals(1, r.dao.reviewDecisionList().size)
        r.deleteActivity(activity.id)
        val progress = r.extractionReviewProgress(run.id)
        assertEquals(1, progress.saved); assertEquals(1, progress.removedSaved); assertTrue(progress.complete)
        assertNull(progress.candidates.single().activityId); assertFalse(progress.candidates.single().legacy)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { save(r, run, 7) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.skipReviewCandidate(run.id, 7) } }
        assertThrows(IllegalArgumentException::class.java) { runBlocking { r.saveActivity(activity.id, activity.revisionId, run.id, null, today(), activity.details(), "", "EXACT") } }
        assertTrue(r.dao.activityList().isEmpty())
        val data = journal(r); assertEquals("Suggestions reviewed", data.reviewStatus(data.notes.single()))
    } }

    @Test fun oldApprovalsAreInferredButUnknownOldSkipsAreNeverInvented() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        val legacy = ActivityRow(newId(), run.revisionId, run.id, null, today(), worklogJson.encodeToString(candidate(7).toData()), null, null, false, 1, 1)
        r.dao.putActivity(legacy); r.dao.putRun(run.copy(status = "APPROVED"))
        val progress = r.extractionReviewProgress(run.id)
        assertEquals(1, progress.saved); assertEquals(1, progress.remaining); assertEquals(0, progress.skipped); assertEquals(2, progress.nextCandidateIndex)
        assertTrue(progress.candidates.last().legacy); assertTrue(r.dao.reviewDecisionList().isEmpty())
        assertThrows(IllegalArgumentException::class.java) { runBlocking { save(r, run, 7) } }
        val data = journal(r); assertEquals("Needs review", data.reviewStatus(data.notes.single()))
        assertEquals(1, data.filteredNotes(JournalFilter(review = "Needs review")).size)
        val revision = r.dao.revision(run.revisionId)!!; r.revise(revision.noteId, "New note revision")
        assertFalse(r.extractionReviewProgress(run.id).current)
        val newest = journal(r); assertEquals("Saved", newest.reviewStatus(newest.notes.single()))
    } }

    @Test fun deletingAnInferredLegacyApprovalPreservesOnlyItsDemonstrableSavedDecision() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r)
        val legacy = ActivityRow(newId(), run.revisionId, run.id, null, today(), worklogJson.encodeToString(candidate(7).toData()), null, null, false, 1, 1)
        r.dao.putActivity(legacy); r.deleteActivity(legacy.id)
        val progress = r.extractionReviewProgress(run.id)
        assertEquals(1, progress.saved); assertEquals(1, progress.removedSaved); assertEquals(1, progress.remaining); assertEquals(0, progress.skipped)
        assertEquals(2, progress.nextCandidateIndex); assertEquals(1, r.dao.reviewDecisionList().size)
        assertThrows(IllegalArgumentException::class.java) { runBlocking { save(r, run, 7) } }
    } }

    @Test fun invalidAndDuplicateBackupDecisionsAreRejectedAndRestorableSnapshotsKeepProgress() = runBlocking<Unit> { fixture { r, _ ->
        val run = proposal(r); val activity = save(r, run, 2); r.skipReviewCandidate(run.id, 7)
        val original = snapshotDatabase(r.db); validateSnapshot(original)
        val saved = original.reviewDecisions.first { it.decision == "SAVED" }
        for (bad in listOf(saved.copy(candidateIndex = 1), saved.copy(sourceHash = "wrong"), saved.copy(decision = "SKIPPED"), saved.copy(activityId = "missing"))) {
            assertThrows(IllegalArgumentException::class.java) { validateSnapshot(original.copy(reviewDecisions = listOf(bad))) }
        }
        assertThrows(IllegalArgumentException::class.java) { validateSnapshot(original.copy(reviewDecisions = listOf(saved, saved))) }
        r.deleteActivity(activity.id)
        r.restoreBackup(original)
        assertEquals(original.reviewDecisions, r.dao.reviewDecisionList())
        assertEquals(1, r.extractionReviewProgress(run.id).saved); assertEquals(1, r.extractionReviewProgress(run.id).skipped)
        val oldFormat = worklogJson.encodeToJsonElement(original).jsonObject.toMutableMap().also { it.remove("reviewDecisions") }
        assertTrue(worklogJson.decodeFromString<BackupSnapshot>(JsonObject(oldFormat).toString()).reviewDecisions.isEmpty())
    } }

    @Test fun localBackupArchiveRoundTripRetainsDecisionsAndDeletedSavedActivity() = runBlocking<Unit> { fixture { r, dir ->
        val run = proposal(r); val activity = save(r, run, 2); r.skipReviewCandidate(run.id, 7); r.deleteActivity(activity.id)
        val store = JournalFileStore(dir, ::openDatabase)
        val archive = store.createBackup(File(dir, "journal.db"))
        val restored = store.prepareRestore(archive.inputStream())
        assertEquals(2, restored.reviewDecisions.size); assertNull(restored.reviewDecisions.first { it.decision == "SAVED" }.activityId)
        r.restoreBackup(restored)
        val progress = r.extractionReviewProgress(run.id)
        assertEquals(1, progress.saved); assertEquals(1, progress.skipped); assertEquals(1, progress.removedSaved)
    } }

    @Test fun genuineSchemaSixMigrationKeepsRawProposalAndLegacyApprovalWithoutInventingSkips() = runBlocking<Unit> {
        val dir = Files.createTempDirectory("worklog-review-migration").toFile(); val file = File(dir, "journal.db")
        val schema = worklogJson.parseToJsonElement(File("schemas/com.worklog.shared.WorklogDatabase/6.json").readText()).jsonObject["database"]!!.jsonObject
        val originalJson = worklogJson.encodeToString(ExtractionResult(1, "revision", listOf(candidate(2), candidate(7))))
        BundledSQLiteDriver().open(file.path).use { connection ->
            schema["entities"]!!.jsonArray.forEach { value -> val entity = value.jsonObject; val table = entity["tableName"]!!.jsonPrimitive.content
                connection.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)); entity["indices"]?.jsonArray?.forEach { connection.execSQL(it.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table)) }
            }
            connection.execSQL("INSERT INTO raw_notes VALUES ('note','revision',1,1)")
            connection.prepare("INSERT INTO raw_revisions VALUES ('revision','note',1,?,?,1)").use { it.bindText(1,text); it.bindText(2,sha256(text)); it.step() }
            connection.prepare("INSERT INTO extraction_runs VALUES ('run','revision',?,'fixture','APPROVED',?,NULL,1,1)").use { it.bindText(1,sha256(text)); it.bindText(2,originalJson); it.step() }
            connection.prepare("INSERT INTO activities VALUES ('activity','revision','run',NULL,?,?,NULL,NULL,0,1,1)").use { it.bindText(1,today()); it.bindText(2,worklogJson.encodeToString(candidate(7).toData())); it.step() }
            connection.execSQL("PRAGMA user_version=6")
        }
        val db = openDatabase(file.path)
        try {
            val r = Repository(db, platform())
            assertEquals(text, r.dao.revision("revision")!!.text); assertEquals(originalJson, r.dao.run("run")!!.json)
            assertTrue(r.dao.reviewDecisionList().isEmpty())
            val progress = r.extractionReviewProgress("run")
            assertEquals(1, progress.saved); assertEquals(1, progress.remaining); assertEquals(0, progress.skipped); assertEquals(2, progress.nextCandidateIndex)
            r.skipReviewCandidate("run", 2); assertTrue(r.finishExtractionReview("run").complete)
            assertEquals(1, r.dao.activityList().size)
        } finally { db.close(); dir.deleteRecursively() }
    }
}
