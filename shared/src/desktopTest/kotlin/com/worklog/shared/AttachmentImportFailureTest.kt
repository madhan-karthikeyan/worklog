package com.worklog.shared

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files

class AttachmentImportFailureTest {
    private class Source(
        var remaining: Long = 128,
        val onRead: (Int) -> Unit = {},
        val onClose: () -> Unit = {},
    ) : InputStream() {
        var reads = 0
        var closes = 0
        override fun read(): Int = error("The importer should use bounded chunks")
        override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
            onRead(++reads)
            if (remaining == 0L) return -1
            val count = minOf(length.toLong(), remaining).toInt()
            buffer.fill(7, offset, offset + count)
            remaining -= count
            return count
        }
        override fun close() { closes++; onClose() }
    }

    private fun fixture(block: suspend (File, JournalFileStore) -> Unit) = runBlocking<Unit> {
        val root = Files.createTempDirectory("worklog-import-failure").toFile()
        try { block(root, JournalFileStore(root, ::openDatabase)) }
        finally { root.deleteRecursively() }
    }

    private fun assertNoNewFiles(root: File) {
        val files = File(root, "attachments").listFiles().orEmpty()
        assertEquals(listOf("existing-evidence"), files.map { it.name }.sorted())
        assertEquals("keep", files.single().readText())
    }

    private fun keepExisting(root: File) {
        File(root, "attachments/existing-evidence").apply { parentFile.mkdirs(); writeText("keep") }
    }

    @Test fun storageAllocationFailureClosesTheSelectedStream() = fixture { root, store ->
        File(root, "attachments").writeText("blocked directory")
        val input = Source()
        val failure = runCatching { store.importAttachment(input, "file.txt", "text/plain", null, null) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(1, input.closes)
        assertEquals(0, input.reads)
        assertEquals("blocked directory", File(root, "attachments").readText())
    }

    @Test fun failedProviderReadClosesInputAndRemovesPartialCopy() = fixture { root, store ->
        keepExisting(root)
        val input = Source(200_000, onRead = { if (it == 2) throw IOException("provider disconnected") })
        val failure = runCatching { store.importAttachment(input, "file.pdf", "application/pdf", null, null) }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals(1, input.closes)
        assertNoNewFiles(root)
    }

    @Test fun revokedProviderAccessRemovesPartialCopyAndPreservesOtherEvidence() = fixture { root, store ->
        keepExisting(root)
        val input = Source(200_000, onRead = { if (it == 2) throw SecurityException("access revoked") })
        val failure = runCatching { store.importAttachment(input, "file.pdf", "application/pdf", null, null) }.exceptionOrNull()
        assertTrue(failure is SecurityException)
        assertEquals(1, input.closes)
        assertNoNewFiles(root)
    }

    @Test fun oversizedInputIsBoundedAndLeavesNoPartialOrFinalFile() = fixture { root, store ->
        keepExisting(root)
        val limit = 50L * 1024 * 1024
        val input = Source(limit + 1)
        val failure = runCatching { store.importAttachment(input, "large.bin", "application/octet-stream", null, null) }.exceptionOrNull()
        assertTrue(failure is IllegalArgumentException)
        assertEquals(1, input.closes)
        assertEquals(0L, input.remaining)
        assertNoNewFiles(root)
    }

    @Test fun cancellationDuringCopyStopsReadingAndRemovesPartialFile() = fixture { root, store ->
        keepExisting(root)
        val job = Job()
        val input = Source(200_000, onRead = { job.cancel() })
        try {
            val failure = runCatching { withContext(job) { store.importAttachment(input, "cancel.txt", "text/plain", null, null) } }.exceptionOrNull()
            assertTrue(failure is CancellationException)
            assertEquals(1, input.reads)
            assertEquals(1, input.closes)
            assertNoNewFiles(root)
        } finally { job.cancel() }
    }

    @Test fun cancellationAfterRenameCleansUndeliveredResult() = fixture { root, store ->
        keepExisting(root)
        val job = Job()
        // use closes the source after the target was promoted, before withContext delivers it.
        val input = Source(onClose = { job.cancel() })
        try {
            val failure = runCatching { withContext(job) { store.importAttachment(input, "cancel.txt", "text/plain", null, null) } }.exceptionOrNull()
            assertTrue(failure is CancellationException)
            assertEquals(1, input.closes)
            assertNoNewFiles(root)
        } finally { job.cancel() }
    }
}
