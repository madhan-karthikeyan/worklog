package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class CaptureFirstTest {
    private fun services(store: JournalFileStore) = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("AI is unnecessary for capture")
        override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    @Test fun draftAndFilesSurviveReopenThenSaveAtomicallyWithOriginalTextAndSource() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-capture-first").toFile(); val path = File(root, "journal.db").path
        var db = openDatabase(path); val store = JournalFileStore(root, ::openDatabase); var r = Repository(db, services(store))
        try {
            r.initialize(); r.project(null, "Job prep", ""); val project = r.dao.projectList().single(); val type = r.dao.workTypeList().first { it.name == "Learn" }
            val id = newId(); val text = "  Notes about a shared reference 👩‍💻\n"
            r.saveDraft(CaptureDraftRow(id, text, project.id, type.id, "Reference", "https://example.invalid/reference", "org.example.reader", wallTime()))
            val file = store.importAttachment(ByteArrayInputStream("offline document".toByteArray()), "reference.txt", "text/plain", null, null)
            r.attachDraftFile(id, file); r.draftImportState(id, true)
            db.close(); db = openDatabase(path); r = Repository(db, services(store)); r.initialize()
            val draft = r.dao.draft(id)!!; assertEquals(text, draft.text); assertFalse(draft.importing); assertNotNull(draft.importError)
            val saved = r.captureDraft(id); val note = saved.note
            assertEquals(text, r.dao.revision(note.currentRevisionId)!!.text); assertEquals(project.id, r.dao.context(note.id)!!.projectId)
            assertEquals(type.id, r.dao.context(note.id)!!.workTypeId); assertEquals("Reference", r.dao.sourceList().single().title)
            assertEquals(note.id, r.dao.attachmentList().single().noteId); assertNull(r.dao.attachmentList().single().draftId)
            assertEquals("offline document", store.resolve(file.storageName).readText()); assertTrue(r.dao.activityList().isEmpty()); assertTrue(r.dao.runList().isEmpty())
            assertTrue(saved.draft.closed)
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.captureDraft(id) } }; assertEquals(1, r.dao.noteList().size)
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun attachmentOnlyNoteIsSearchableAndCountedWithoutInventingTextOrTime() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-file-only").toFile(); val db = openDatabase(File(root, "journal.db").path); val store = JournalFileStore(root, ::openDatabase); val r = Repository(db, services(store))
        try {
            r.initialize(); val draft = r.ensureDraft(); val file = store.importAttachment(ByteArrayInputStream(byteArrayOf(1,2,3)), "whiteboard.png", "image/png", null, null)
            r.attachDraftFile(draft.id, file); val note = r.captureDraft(draft.id).note
            assertEquals("", r.dao.revision(note.currentRevisionId)!!.text)
            val data = JournalData(notes = r.dao.noteList(), revisions = r.dao.revisionList(), contexts = r.dao.contextList(), attachments = r.dao.attachmentList())
            assertEquals(note.id, data.filteredNotes(JournalFilter(search = "whiteboard", evidence = true, workType = "UNLABELLED")).single().id)
            assertEquals("whiteboard.png", data.noteTitle(note)); assertEquals("Saved", data.reviewStatus(note)); assertEquals(1, data.notesInRange(today(), today()).size)
            assertTrue(r.dao.activityList().isEmpty()); assertEquals(0L, activityTotals(data.activities).explicitSeconds)
            r.preference("model", "unused.gguf"); assertThrows(IllegalArgumentException::class.java) { runBlocking { r.enqueueExtraction(note.currentRevisionId) } }
            assertNotNull(r.dao.note(note.id)); r.deleteNote(note.id); assertFalse(File(root, file.storageName).exists())
        } finally { db.close(); root.deleteRecursively() }
    }

    @Test fun rawNoteCanBeSavedAndSearchedWithNoSessionOrOptionalMetadata() = runBlocking<Unit> {
        val directory = Files.createTempDirectory("worklog-session-free-capture").toFile(); val db = openDatabase(File(directory, "journal.db").path)
        try {
            val r = Repository(db, services(JournalFileStore(directory, ::openDatabase))); r.initialize()
            val draft = r.ensureDraft(); r.saveDraft(draft.copy(text = "Fixed the missing monthly records", updatedAt = draft.updatedAt + 1))
            val saved = r.captureDraft(draft.id)
            assertEquals("Fixed the missing monthly records", r.dao.revision(saved.note.currentRevisionId)!!.text)
            assertNull(r.dao.context(saved.note.id)!!.sessionId)
            assertEquals(saved.note, r.dao.noteList().single())
        } finally { db.close(); directory.deleteRecursively() }
    }
    @Test fun captureLinksContextAndTagsToItsSessionAndRejectsSavingAfterThatSessionEnds() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-session-capture").toFile(); val db = openDatabase(File(root, "journal.db").path)
        val r = Repository(db, services(JournalFileStore(root, ::openDatabase)))
        try {
            r.initialize()
            val project = r.project(null, "Pipeline", "")
            val type = r.dao.workTypeList().first { it.name == "Debug" }
            val tag = r.saveTag(null, "handoff")
            val session = r.startSession(project.id, null, type.id)
            val draft = r.ensureDraft()
            r.saveDraft(draft.copy(text = "Prepared the release handoff", projectId = null, workTypeId = null, tagIds = tag.id, updatedAt = draft.updatedAt + 1))

            val note = r.captureDraft(draft.id, session.id).note
            val context = r.dao.context(note.id)!!
            assertEquals(session.id, context.sessionId); assertEquals(project.id, context.projectId); assertEquals(type.id, context.workTypeId)
            assertNull(context.workItemId); assertEquals(listOf(NoteTagRow(note.id, tag.id)), r.dao.noteTagList())
            val data = JournalData(notes = listOf(note), revisions = r.dao.revisionList(), contexts = listOf(context), tags = listOf(tag), noteTags = r.dao.noteTagList())
            assertEquals(note, data.filteredNotes(JournalFilter(capturesOnly = true, tag = "handoff")).single())

            r.changeSession(session.id, "end", session.revision)
            val nextDraft = r.ensureDraft(); r.saveDraft(nextDraft.copy(text = "This must not attach to an ended session", updatedAt = nextDraft.updatedAt + 1))
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.captureDraft(nextDraft.id, session.id) } }
            assertEquals(1, r.dao.noteList().size)
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun delayedDraftWritesCannotResurrectCapturedTextAndValidationKeepsDraft() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-draft-order").toFile(); val db = openDatabase(File(root, "journal.db").path); val r = Repository(db, services(JournalFileStore(root, ::openDatabase)))
        try {
            r.initialize(); val blank = r.ensureDraft(); assertThrows(IllegalArgumentException::class.java) { runBlocking { r.captureDraft(blank.id) } }
            val first = blank.copy(text = "First version", updatedAt = blank.updatedAt + 1); val second = first.copy(text = "Latest version", updatedAt = first.updatedAt + 1)
            r.saveDraft(second); r.saveDraft(first); assertEquals(second.text, r.dao.draft(blank.id)!!.text)
            r.draftImportState(blank.id, true); assertThrows(IllegalArgumentException::class.java) { runBlocking { r.captureDraft(blank.id) } }; assertTrue(r.dao.noteList().isEmpty())
            r.draftImportState(blank.id, false); r.captureDraft(blank.id); r.saveDraft(second)
            assertEquals("", r.dao.draft(blank.id)!!.text); assertEquals("Latest version", r.dao.revisionList().single().text)
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun backupRestoresRawNoteAttachmentsCaptionsAndUnfinishedSharedDrafts() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-capture-backup").toFile(); val database = File(root, "journal.db"); val db = openDatabase(database.path); val store = JournalFileStore(root, ::openDatabase); val r = Repository(db, services(store))
        try {
            r.initialize(); val d = r.ensureDraft(); r.saveDraft(d.copy(text = "Saved evidence note", updatedAt = d.updatedAt + 1))
            val a = store.importAttachment(ByteArrayInputStream("evidence".toByteArray()), "evidence.txt", "text/plain", null, null); r.attachDraftFile(d.id, a)
            val note = r.captureDraft(d.id).note; r.attachmentCaption(a.id, "Original evidence")
            val pending = CaptureDraftRow(newId(), "Unfinished shared note", sourceUrl = "https://example.invalid", updatedAt = wallTime()); r.saveDraft(pending)
            val b = store.importAttachment(ByteArrayInputStream("draft file".toByteArray()), "draft.txt", "text/plain", null, null); r.attachDraftFile(pending.id, b)
            val archive = store.createBackup(database); r.deleteNote(note.id); r.discardDraft(pending.id)
            val snapshot = store.prepareRestore(archive.inputStream()); r.restoreBackup(snapshot)
            assertEquals("Saved evidence note", r.dao.revision(note.currentRevisionId)!!.text); assertEquals("Unfinished shared note", r.dao.draft(pending.id)!!.text)
            val files = r.dao.attachmentList(); assertEquals("Original evidence", files.first { it.id == a.id }.caption)
            assertEquals("draft file", store.resolve(files.first { it.id == b.id }.storageName).readText()); assertEquals(note.id, files.first { it.id == a.id }.noteId)
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun failedOrCancelledAiNeverHidesSavedNotesFromSearchOrDayCounts() {
        val n = RawNoteRow("n", "r", wallTime(), wallTime()); val revision = RevisionRow("r", "n", 1, "Research note", "hash", n.createdAt)
        val run = ExtractionRow("run", "r", "hash", "model", "FAILED", null, "Could not process", 1, 1)
        val data = JournalData(notes = listOf(n), revisions = listOf(revision), runs = listOf(run))
        assertEquals("Could not organise", data.reviewStatus(n)); assertEquals(n, data.filteredNotes(JournalFilter(search = "Research", review = "Unorganised")).single())
        assertEquals(1, data.notesInRange(today(), today()).size)
        assertEquals("Saved", data.copy(runs = listOf(run.copy(status = "CANCELLED"))).reviewStatus(n))
        assertEquals(n, data.filteredNotes(JournalFilter(review = "Retry available")).single())
    }
    @Test fun captureCountDrillDownUsesCaptureDateEvenAfterActivityWorkDateWasChanged() {
        val note = RawNoteRow("n", "r", wallTime(), wallTime()); val revision = RevisionRow("r", "n", 1, "Earlier work recorded today", "hash", note.createdAt)
        val activity = ActivityRow("a", "r", null, "p", shiftDate(today(), -1), "{}", null, null, false, 1, 1)
        val data = JournalData(notes = listOf(note), revisions = listOf(revision), activities = listOf(activity))
        assertEquals(1, data.notesInRange(today(), today(), "p").size)
        val filter = JournalFilter(project = "p", from = today(), to = today(), capturesOnly = true)
        assertEquals(note, data.filteredNotes(filter).single()); assertTrue(data.filteredActivities(filter).isEmpty())
        assertTrue(data.filteredNotes(filter.copy(project = "UNASSIGNED")).isEmpty())
    }
}
