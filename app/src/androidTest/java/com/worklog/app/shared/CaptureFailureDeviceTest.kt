package com.worklog.app.shared

import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.app.platform.CaptureFiles
import com.worklog.shared.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Exercises Android resolver failures using synthetic streams and an isolated files root/database. */
class CaptureFailureDeviceTest {
    private class Fixture : AutoCloseable {
        val app: Context = ApplicationProvider.getApplicationContext()
        val root = File(app.cacheDir, "capture-failure-${newId()}").apply { check(mkdirs()) }
        val context = object : ContextWrapper(app) { override fun getFilesDir(): File = root }
        val database = Room.inMemoryDatabaseBuilder<WorklogDatabase>(context)
            .setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        private val store = JournalFileStore(root) { error("No backup database is needed") }
        val repository = Repository(database, object : PlatformServices {
            override val platformName = "isolated Android capture failure test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) {
                store.removeUnusedAttachments(candidates, current)
            }
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        })
        val capture = CaptureFiles(context) { repository }
        suspend fun draft(): CaptureDraftRow {
            repository.initialize()
            val draft = repository.ensureDraft(newId())
            return repository.saveDraft(draft.copy(text = "Synthetic evidence capture", updatedAt = draft.updatedAt + 1))
        }
        fun uri(mode: String, name: String = "fixture.txt") = Uri.parse("content://com.worklog.app.test.capture-failure/$mode/$name")
        fun importedFiles() = File(root, "attachments").listFiles().orEmpty().filter { it.isFile }
        suspend fun assertPreserved(draft: CaptureDraftRow) {
            val current = repository.dao.draft(draft.id)!!
            assertEquals(draft.text, current.text)
            assertFalse(current.importing)
            assertFalse(current.closed)
        }
        override fun close() { database.close(); check(root.deleteRecursively()) }
    }

    @Test fun partialBatchRetainsValidFilesAndDraftAfterMissingAndRevokedSources() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            f.repository.draftImportState(draft.id, true)
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("good", "first.txt"), f.uri("revoked"), f.uri("missing"), f.uri("good", "last.txt")))
            f.assertPreserved(draft)
            val error = f.repository.dao.draft(draft.id)!!.importError.orEmpty()
            assertTrue(error.contains("Access to a selected file expired"))
            assertTrue(error.contains("Could not copy a selected file"))
            val attachments = f.repository.dao.attachmentList()
            assertEquals(setOf("first.txt", "last.txt"), attachments.map { it.name }.toSet())
            assertEquals(2, f.importedFiles().size)
            assertTrue(attachments.all { File(f.root, it.storageName).readText() == "Synthetic provider evidence" })
            val note = f.repository.captureDraft(draft.id).note
            assertEquals(draft.text, f.repository.dao.revision(note.currentRevisionId)!!.text)
            assertTrue(f.repository.dao.attachmentList().all { it.noteId == note.id && it.draftId == null })
            assertTrue(f.repository.dao.activityList().isEmpty())
        }
    }

    @Test fun failedAdditionToSavedNoteKeepsOriginalRevisionAndPreviouslyImportedEvidence() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("good")))
            val note = f.repository.captureDraft(draft.id).note
            val before = f.repository.dao.attachmentList()
            val message = async(start = CoroutineStart.UNDISPATCHED) { withTimeout(5_000) { f.capture.messages.first() } }
            f.capture.importNow("note/${note.id}", listOf(f.uri("missing"), f.uri("revoked")))
            assertTrue(message.await().contains("Access to a selected file expired"))
            assertEquals(note, f.repository.dao.note(note.id))
            assertEquals(draft.text, f.repository.dao.revision(note.currentRevisionId)!!.text)
            assertEquals(before, f.repository.dao.attachmentList())
            assertEquals(1, f.importedFiles().size)
            assertTrue(File(f.root, before.single().storageName).isFile)
        }
    }

    @Test fun oversizedAndroidProviderInputReleasesDraftAndLeavesNoPartialFile() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            f.repository.draftImportState(draft.id, true)
            withTimeout(30_000) { f.capture.importNow("draft/${draft.id}", listOf(f.uri("oversized", "large.bin"))) }
            f.assertPreserved(draft)
            assertTrue(f.repository.dao.draft(draft.id)!!.importError.orEmpty().contains("size limit"))
            assertTrue(f.repository.dao.attachmentList().isEmpty())
            assertTrue(f.importedFiles().isEmpty())
            assertEquals(draft.text, f.repository.dao.revision(f.repository.captureDraft(draft.id).note.currentRevisionId)!!.text)
        }
    }

    @Test fun corruptImageAndPdfPreviewFailuresKeepOriginalEvidenceAndNoteReadable() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("corrupt-image", "image.png"), f.uri("corrupt-pdf", "document.pdf")))
            val note = f.repository.captureDraft(draft.id).note
            val attachments = f.repository.dao.attachmentList()
            assertEquals(2, attachments.size)
            for (attachment in attachments) {
                val bytes = File(f.root, attachment.storageName).readBytes()
                val result = runCatching { f.capture.preview(attachment, 256) }
                assertTrue("Invalid media must not produce a usable preview", result.isFailure || result.getOrNull() == null)
                assertArrayEquals(bytes, File(f.root, attachment.storageName).readBytes())
            }
            assertEquals(draft.text, f.repository.dao.revision(note.currentRevisionId)!!.text)
            assertEquals(attachments, f.repository.dao.attachmentList())
        }
    }

    @Test fun cancellingSlowProviderImportRetainsEarlierFileAndAllowsRetry() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("good")))
            val original = f.repository.dao.attachmentList().single()
            f.repository.draftImportState(draft.id, true)
            val import = launch(Dispatchers.IO) { f.capture.importNow("draft/${draft.id}", listOf(f.uri("slow", "slow.bin"))) }
            withTimeout(10_000) {
                while (f.importedFiles().none { it.name.endsWith(".part") && it.length() > 0 }) delay(10)
            }
            withTimeout(10_000) { import.cancelAndJoin() }
            f.assertPreserved(draft)
            assertTrue(f.repository.dao.draft(draft.id)!!.importError.orEmpty().contains("Import interrupted"))
            assertEquals(listOf(original), f.repository.dao.attachmentList())
            assertEquals(listOf(original.id), f.importedFiles().map { it.name })
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("good", "retry.txt")))
            assertNull(f.repository.dao.draft(draft.id)!!.importError)
            assertEquals(2, f.repository.dao.attachmentList().size)
            assertNotNull(f.repository.captureDraft(draft.id).note)
        }
    }

    @Test fun attachmentDirectoryAllocationFailureDoesNotBlockSavingRawText() = runBlocking<Unit> {
        Fixture().use { f ->
            val draft = f.draft()
            File(f.root, "attachments").writeText("Synthetic blocked attachment directory")
            f.repository.draftImportState(draft.id, true)
            f.capture.importNow("draft/${draft.id}", listOf(f.uri("good")))
            f.assertPreserved(draft)
            assertNotNull(f.repository.dao.draft(draft.id)!!.importError)
            assertTrue(f.repository.dao.attachmentList().isEmpty())
            assertEquals("Synthetic blocked attachment directory", File(f.root, "attachments").readText())
            assertEquals(draft.text, f.repository.dao.revision(f.repository.captureDraft(draft.id).note.currentRevisionId)!!.text)
        }
    }
}
