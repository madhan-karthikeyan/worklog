package com.worklog.shared

import kotlinx.coroutines.*
import kotlinx.serialization.encodeToString
import org.junit.Test
import org.junit.Assert.*
import java.nio.file.Files

class CaptureQueueTest {
    private fun path() = Files.createTempDirectory("worklog-queue").resolve("journal.db").toString()
    private fun platform(infer: suspend (String) -> String) = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = infer(prompt)
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    private fun emptyResult(prompt: String): String {
        return """{"title":null,"type":null,"tags":[],"project":null,"facts":[]}"""
    }
    @Test fun selectedProjectAndTypeAreSavedBeforeAiAndAdoptedAtApproval() = runBlocking {
        var sentPrompt = ""
        val db = openDatabase(path()); val r = Repository(db, platform { sentPrompt = it; emptyResult(it) }); r.initialize(); r.project(null, "Job prep", "")
        val p = r.dao.projectList().single(); val type = r.dao.workTypeList().first { it.name == "Learn" }
        val n = r.capture("Practised SQL joins", p.id, type.id)
        assertEquals(p.id, r.dao.context(n.id)!!.projectId); assertEquals(type.id, r.dao.context(n.id)!!.workTypeId)
        r.preference("model", "test.gguf"); r.enqueueExtraction(n.currentRevisionId); r.processPending()
        assertTrue(sentPrompt.contains("The user has already selected a project")); assertTrue(sentPrompt.contains("Projects: \n")); assertFalse(sentPrompt.contains(p.id))
        val a = r.saveActivity(null, n.currentRevisionId, null, null, today(), ActivityData(), "", "EXACT")
        assertEquals(p.id, a.projectId); assertEquals(type.id, r.dao.meta(a.id)!!.workTypeId)
        val changed = r.saveActivity(a.id, a.revisionId, null, "", today(), a.details(), "", "EXACT", "")
        assertNull(changed.projectId); assertNull(r.dao.meta(a.id)!!.workTypeId); db.close()
    }
    @Test fun inferenceDoesNotBlockAnotherCaptureOrInitializationAndIsNeverAutoApproved() = runBlocking {
        val entered = CompletableDeferred<Unit>(); val release = CompletableDeferred<Unit>()
        val db = openDatabase(path()); val r = Repository(db, platform { entered.complete(Unit); release.await(); emptyResult(it) }); r.initialize(); r.preference("model", "test.gguf")
        val n = r.capture("First raw note"); val queued = r.enqueueExtraction(n.currentRevisionId)
        assertEquals("QUEUED", r.dao.run(queued.id)!!.status)
        val processing = launch { r.processPending() }; entered.await()
        withTimeout(1000) { r.capture("Second raw note while model is busy"); r.initialize() }
        assertEquals("RUNNING", r.dao.run(queued.id)!!.status); assertEquals(2, r.dao.noteList().size)
        release.complete(Unit); processing.join(); assertEquals("NO_SUGGESTIONS", r.dao.run(queued.id)!!.status); assertTrue(r.dao.activityList().isEmpty()); db.close()
    }
    @Test fun queueDeduplicatesAndCancellingOneJobAllowsNextSavedNoteToProcess() = runBlocking {
        var calls = 0; val entered = CompletableDeferred<Unit>()
        val db = openDatabase(path()); val r = Repository(db, platform { if (++calls == 1) { entered.complete(Unit); awaitCancellation() }; emptyResult(it) }); r.initialize(); r.preference("model", "test.gguf")
        val first = r.capture("Cancel this inference, preserve this note"); val second = r.capture("Next note")
        val one = r.enqueueExtraction(first.currentRevisionId); assertEquals(one.id, r.enqueueExtraction(first.currentRevisionId).id)
        val two = r.enqueueExtraction(second.currentRevisionId); val processing = launch { r.processPending() }; entered.await(); r.cancelExtraction(one.id)
        withTimeout(3000) { processing.join() }
        assertEquals("CANCELLED", r.dao.run(one.id)!!.status); assertEquals("NO_SUGGESTIONS", r.dao.run(two.id)!!.status); assertEquals(2, r.dao.noteList().size); db.close()
    }
    @Test fun queueAndCaptureContextSurviveDatabaseReopen() = runBlocking {
        val file = path(); var db = openDatabase(file); var r = Repository(db, platform { emptyResult(it) }); r.initialize(); r.project(null, "Job prep", ""); val p = r.dao.projectList().single(); val n = r.capture("Persisted note", p.id); r.preference("model", "test.gguf"); val run = r.enqueueExtraction(n.currentRevisionId); db.close()
        db = openDatabase(file); r = Repository(db, platform { emptyResult(it) }); r.initialize()
        assertEquals("QUEUED", r.dao.run(run.id)!!.status); assertEquals(p.id, r.dao.context(n.id)!!.projectId); r.processPending(); assertEquals("NO_SUGGESTIONS", r.dao.run(run.id)!!.status); db.close()
    }
}
