package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class AttachmentCleanupTest {
    private fun platform(store: JournalFileStore, import: (suspend (String?, String?) -> AttachmentRow?)? = null) = object : PlatformServices {
        override val platformName = "test"
        override suspend fun importModel(): String? = null
        override suspend fun export(name: String, content: String, mime: String): String? = null
        override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
        override suspend fun importAttachment(activityId: String?, projectId: String?) = import?.invoke(activityId, projectId)
        override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
        override fun sessionChanged() = Unit
        override fun requestNotifications() = Unit
    }
    @Test fun deletingNoteRemovesItsPrivateEvidenceAndPreservesOtherProjectFiles() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-file-deletion").toFile(); val db = openDatabase(File(root, "journal.db").path)
        val store = JournalFileStore(root, ::openDatabase); val r = Repository(db, platform(store))
        try {
            r.initialize(); r.project(null, "Keep project", ""); val project = r.dao.projectList().single()
            val note = r.capture("Evidence for this note")
            val activity = r.saveActivity(null, note.currentRevisionId, null, null, today(), ActivityData(title = "Evidence"), "", "EXACT")
            val removed = store.importAttachment(ByteArrayInputStream(byteArrayOf(1, 2)), "private.txt", "text/plain", activity.id, null)
            val kept = store.importAttachment(ByteArrayInputStream(byteArrayOf(3, 4)), "project.txt", "text/plain", null, project.id)
            r.dao.putAttachment(removed); r.dao.putAttachment(kept)
            r.deleteNote(note.id)
            assertFalse(File(root, removed.storageName).exists()); assertEquals(listOf(kept), r.dao.attachmentList())
            assertArrayEquals(byteArrayOf(3, 4), store.resolve(kept.storageName).readBytes())
            r.removeAttachment(kept.id)
            assertFalse(File(root, kept.storageName).exists()); assertNotNull(r.dao.project(project.id))
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun failedParentAssociationCleansImportedFileWithoutCreatingOrphanRecord() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-file-import-race").toFile(); val db = openDatabase(File(root, "journal.db").path)
        val store = JournalFileStore(root, ::openDatabase); lateinit var r: Repository; var imported: AttachmentRow? = null
        r = Repository(db, platform(store) { activityId, projectId ->
            r.dao.deleteActivity(requireNotNull(activityId))
            store.importAttachment(ByteArrayInputStream(byteArrayOf(5)), "late.txt", "text/plain", activityId, projectId).also { imported = it }
        })
        try {
            r.initialize(); val n = r.capture("Note survives a cancelled file association")
            val a = r.saveActivity(null, n.currentRevisionId, null, null, today(), ActivityData(), "", "EXACT")
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.addAttachment(a.id, null) } }
            assertTrue(r.dao.attachmentList().isEmpty()); assertNotNull(r.dao.note(n.id)); assertFalse(File(root, imported!!.storageName).exists())
        } finally { db.close(); root.deleteRecursively() }
    }
    @Test fun cleanupPreservesReferencedFilesAndRejectsPathsOutsidePrivateAttachments() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-file-cleanup-boundary").toFile(); val store = JournalFileStore(root, ::openDatabase)
        try {
            val file = store.importAttachment(ByteArrayInputStream(byteArrayOf(6)), "kept.txt", "text/plain", "activity", null)
            store.removeUnusedAttachments(listOf(file), listOf(file)); assertTrue(store.resolve(file.storageName).exists())
            val outside = File(root, "journal.db").apply { writeText("keep") }
            assertThrows(IllegalArgumentException::class.java) { runBlocking { store.removeUnusedAttachments(listOf(file.copy(storageName = "attachments/../journal.db")), emptyList()) } }
            assertEquals("keep", outside.readText())
            store.removeUnusedAttachments(listOf(file), emptyList()); store.removeUnusedAttachments(listOf(file), emptyList())
        } finally { root.deleteRecursively() }
    }
}
