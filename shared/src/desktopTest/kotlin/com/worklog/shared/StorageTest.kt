package com.worklog.shared

import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.nio.file.Files

class StorageTest {
    private fun old(file: File): File = file.apply { assertTrue(setLastModified(wallTime() - 48L * 60 * 60 * 1000)) }

    @Test fun cleanupRemovesOnlyAgedUnreferencedImportsAndKeepsRestoreModelsAndFreshFiles() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-storage").toFile(); val store = JournalFileStore(root, ::openDatabase)
        fun fixture(path: String, aged: Boolean = true) = File(root, path).apply { parentFile.mkdirs(); writeText("fixture"); if (aged) old(this) }
        try {
            val referenced = store.importAttachment(ByteArrayInputStream(byteArrayOf(1, 2)), "saved.txt", "text/plain", null, null)
            old(store.resolve(referenced.storageName))
            val orphan = fixture("attachments/${newId()}")
            val partial = fixture("attachments/import-12345.part")
            val modelPartial = fixture("models/import-67890.part")
            val fresh = fixture("attachments/${newId()}", false)
            val future = fixture("attachments/${newId()}").apply { setLastModified(wallTime() + 100_000) }
            val model = fixture("models/selected.gguf")
            val otherModel = fixture("models/disabled.gguf")
            val restore = fixture("attachments/restore-${newId()}/${newId()}")
            val backup = fixture("backup-staging/journal.worklog")
            val unknown = fixture("attachments/user-file.txt")
            val usage = store.localStorageUsage(listOf(referenced))
            assertEquals(3, usage.recoverableFiles); assertEquals(21L, usage.recoverableBytes)
            assertEquals(7, usage.attachmentFiles); assertEquals(21L, usage.modelBytes)
            val cleaned = store.cleanStaleImports(listOf(referenced))
            assertEquals(StorageCleanup(3, 21), cleaned)
            listOf(orphan, partial, modelPartial).forEach { assertFalse(it.exists()) }
            listOf(store.resolve(referenced.storageName), fresh, future, model, otherModel, restore, backup, unknown).forEach { assertTrue(it.exists()) }
            assertEquals(StorageCleanup(0, 0), store.cleanStaleImports(listOf(referenced)))
        } finally { root.deleteRecursively() }
    }

    @Test fun storageNeverFollowsSymlinksOrTouchesFilesOutsideItsManagedFolders() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-storage-links").toFile()
        val outside = Files.createTempDirectory("worklog-storage-outside").toFile()
        try {
            val privateFile = old(File(outside, newId()).apply { writeText("keep outside") })
            val attachments = File(root, "attachments").apply { mkdirs() }
            Files.createSymbolicLink(File(attachments, newId()).toPath(), privateFile.toPath())
            Files.createSymbolicLink(File(root, "models").toPath(), outside.toPath())
            val store = JournalFileStore(root, ::openDatabase)
            assertEquals(LocalStorageUsage(0, 0, 0, 0, 0), store.localStorageUsage(emptyList()))
            assertEquals(StorageCleanup(0, 0), store.cleanStaleImports(emptyList()))
            assertEquals("keep outside", privateFile.readText())
        } finally { root.deleteRecursively(); outside.deleteRecursively() }
    }

    @Test fun repositoryRejectsCleanupDuringFileImportAndPassesCurrentReferencesAfterwards() = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-storage-guard").toFile(); val db = openDatabase(File(root, "journal.db").path)
        var cleaned = false; var actual = emptyList<AttachmentRow>()
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
            override suspend fun cleanStaleImports(current: List<AttachmentRow>): StorageCleanup { cleaned = true; actual = current; return StorageCleanup(0, 0) }
        }
        try {
            val r = Repository(db, platform); r.initialize(); val draft = r.ensureDraft()
            val file = JournalFileStore(root, ::openDatabase).importAttachment(ByteArrayInputStream(byteArrayOf(3)), "draft.txt", "text/plain", null, null)
            r.attachDraftFile(draft.id, file); r.draftImportState(draft.id, true)
            assertThrows(IllegalArgumentException::class.java) { runBlocking { r.cleanStaleImports() } }; assertFalse(cleaned)
            r.draftImportState(draft.id, false); r.cleanStaleImports()
            assertTrue(cleaned); assertEquals(listOf(file.id), actual.map { it.id }); assertTrue(File(root, file.storageName).exists())
        } finally { db.close(); root.deleteRecursively() }
    }
}
