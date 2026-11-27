package com.worklog.shared

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test
import java.nio.file.Files

class AutoOrganisationTest {
    private suspend fun fixture(response: String = """{"title":"Parser investigation","type":"Debug","tags":[],"project":null,"facts":[{"kind":"work","quote":"Investigated parser retries"}]}""", block: suspend (Repository) -> Unit) {
        val dir = Files.createTempDirectory("worklog-auto-organisation").toFile()
        val db = openDatabase(dir.resolve("journal.db").path)
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = response
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        try { val r = Repository(db, platform); r.initialize(); r.preference("model", "fixture.gguf"); block(r) }
        finally { db.close(); dir.deleteRecursively() }
    }
    @Test fun batchSavesOnceWithoutReviewAndPreservesManualChoicesAndUnknownFields() = runBlocking<Unit> {
        fixture { r ->
            r.project(null, "Job prep", ""); val project = r.dao.projectList().single()
            val type = r.dao.workTypeList().first { it.name == "Learn" }
            val note = r.capture("Investigated parser retries", project.id, type.id)
            val tag = r.dao.tags().first(); r.dao.putNoteTag(NoteTagRow(note.id, tag.id))
            assertEquals(1, r.organiseAllNotes().queued)
            assertEquals(1, r.organiseAllNotes().queued); assertEquals(1, r.dao.runList().size)
            r.processPending()
            val activity = r.dao.activityList().single()
            assertEquals(project.id, activity.projectId); assertEquals(type.id, r.dao.meta(activity.id)!!.workTypeId)
            assertEquals(listOf(tag.name), activity.details().tags)
            assertEquals("", activity.details().outcome); assertEquals("", activity.details().impact)
            assertEquals("", activity.details().blockers); assertNull(activity.durationSeconds)
            assertEquals("Investigated parser retries", r.dao.revision(note.currentRevisionId)!!.text)
            assertEquals("REVIEWED", r.dao.runList().single().status)
            assertTrue(r.extractionReviewProgress(r.dao.runList().single().id).complete)
            assertEquals(0, r.organiseAllNotes().queued)
            r.processPending(); assertEquals(1, r.dao.activityList().size)
        }
    }
    @Test fun invalidOutputDoesNotCreateFactsOrLoseRawText() = runBlocking<Unit> {
        fixture("invalid model response") { r ->
            val note = r.capture("Investigated parser retries")
            r.organiseAllNotes(); r.processPending()
            assertEquals("FAILED", r.dao.runList().single().status); assertTrue(r.dao.activityList().isEmpty())
            assertEquals("Investigated parser retries", r.dao.revision(note.currentRevisionId)!!.text)
        }
    }
    @Test fun batchKeepsManualEntriesSkipsLongNotesAndCanBeStopped() = runBlocking<Unit> {
        fixture { r ->
            val manual = r.capture("Manually organised")
            r.saveActivity(null, manual.currentRevisionId, null, null, today(), ActivityData(workPerformed = "User wording"), "", "EXACT")
            r.capture("x".repeat(12_001)); r.capture("Investigated parser retries")
            val batch = r.organiseAllNotes()
            assertEquals(1, batch.queued); assertEquals(1, batch.alreadyOrganised); assertEquals(1, batch.skipped)
            r.cancelAllOrganisation(); r.processPending()
            assertEquals("CANCELLED", r.dao.runList().single().status)
            assertEquals("User wording", r.dao.activityList().single().details().workPerformed)
        }
    }
    @Test fun individualAutoSavingRequiresOptIn() = runBlocking<Unit> {
        fixture { r ->
            val first = r.capture("Investigated parser retries")
            r.enqueueExtraction(first.currentRevisionId); r.processPending()
            assertEquals("READY", r.dao.runList().single().status); assertTrue(r.dao.activityList().isEmpty())
            r.preference("autoSaveOrganisation", "true")
            val second = r.capture("Investigated parser retries")
            r.enqueueExtraction(second.currentRevisionId); r.processPending()
            assertEquals(second.currentRevisionId, r.dao.activityList().single().revisionId)
        }
    }
    @Test fun legacyMultiTagDraftSavesOneAndClearsNextSelection() = runBlocking<Unit> {
        fixture { r ->
            val tags = r.dao.tags().take(2); assertEquals(2, tags.size)
            val draft = r.ensureDraft()
            r.saveDraft(draft.copy(text = "Single tag", tagIds = tags.joinToString(",") { it.id }, updatedAt = draft.updatedAt + 1))
            val result = r.captureDraft(draft.id)
            assertEquals(listOf(NoteTagRow(result.note.id, tags.last().id)), r.dao.noteTagList())
            assertEquals("", result.draft.tagIds)
        }
    }
    @Test fun bulkResumesPartialReviewWithoutDuplicatingOrChangingTheSavedCandidate() = runBlocking<Unit> {
        fixture { r ->
            val note = r.capture("Investigated parser retries. Documented retry behaviour.")
            val run = r.extract(note.currentRevisionId)
            val first = decodeExtraction(run.json!!).activities.single()
            val second = first.copy(candidateIndex = 1, title = "Documented retry behaviour", workPerformed = "Documented retry behaviour",
                grounding = listOf(Grounding("title", "Documented retry behaviour"), Grounding("workPerformed", "Documented retry behaviour")))
            r.dao.putRun(run.copy(json = worklogJson.encodeToString(ExtractionResult(1, note.currentRevisionId, listOf(first, second)))))
            val saved = r.saveActivity(null, note.currentRevisionId, run.id, null, today(), first.toData().copy(title = "My edited title"), "", "EXACT")
            assertEquals(1, r.organiseAllNotes().queued)
            r.processPending()
            assertEquals(2, r.dao.activityList().size)
            assertEquals("My edited title", r.dao.activity(saved.id)!!.details().title)
            assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
            assertEquals(2, r.extractionReviewProgress(run.id).saved)
        }
    }

    @Test fun retryAllOnlyQueuesCurrentFailedNotesAndSavesThemAutomatically() = runBlocking<Unit> {
        fixture { r ->
            val failed = r.capture("Investigated parser retries")
            val revision = r.dao.revision(failed.currentRevisionId)!!
            r.dao.putRun(ExtractionRow(newId(), revision.id, revision.hash, "fixture", "FAILED", null, "Synthetic failure", 1, 1))
            val untouched = r.capture("A note never queued")
            val batch = r.organiseAllNotes(retryOnly = true)
            assertEquals(1, batch.queued)
            r.processPending()
            assertEquals(failed.currentRevisionId, r.dao.activityList().single().revisionId)
            assertTrue(r.dao.runList().none { it.revisionId == untouched.currentRevisionId })
            assertEquals(0, r.organiseAllNotes(retryOnly = true).queued)
        }
    }
    @Test fun saveAllSuggestionsNeedsNoModelAndNeverRepeatsASavedCandidate() = runBlocking<Unit> {
        fixture { r ->
            val note = r.capture("Investigated parser retries")
            val run = r.extract(note.currentRevisionId)
            r.removeModel()
            assertEquals(1, r.saveAllOrganisationSuggestions())
            assertEquals("REVIEWED", r.dao.run(run.id)!!.status)
            assertEquals(1, r.dao.activityList().size)
            assertEquals(0, r.saveAllOrganisationSuggestions())
            assertEquals(1, r.dao.activityList().size)
        }
    }

}
