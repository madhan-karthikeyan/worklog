package com.worklog.app.shared

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.room.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.test.core.app.ApplicationProvider
import com.worklog.app.WorklogApplication
import com.worklog.app.platform.parseSharedCapture
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class CaptureIntakeDeviceTest {
    @Test fun shareParsingPreservesTextTitleUrlsAndDeduplicatesMultipleContentUris() {
        val raw = "  Selected text\nhttps://example.invalid/reference  "
        val single = parseSharedCapture(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, raw).putExtra(Intent.EXTRA_SUBJECT, "Reference title"), "org.example.browser")
        assertEquals(raw, single.text); assertEquals("Reference title", single.title); assertEquals("https://example.invalid/reference", single.url); assertEquals("org.example.browser", single.sourceApp)
        val uri = Uri.parse("content://fixture/photo"); val other = Uri.parse("content://fixture/document")
        val multiple = Intent(Intent.ACTION_SEND_MULTIPLE).setType("*/*").putParcelableArrayListExtra(Intent.EXTRA_STREAM, arrayListOf(uri, other))
        multiple.clipData = ClipData.newRawUri("photo", uri)
        assertEquals(listOf(uri, other), parseSharedCapture(multiple).files)
        assertThrows(IllegalArgumentException::class.java) { parseSharedCapture(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_STREAM, Uri.parse("file:///private/file"))) }
        assertThrows(IllegalArgumentException::class.java) { parseSharedCapture(Intent(Intent.ACTION_SEND).putExtra(Intent.EXTRA_TEXT, "x".repeat(100_001))) }
        assertThrows(IllegalArgumentException::class.java) { parseSharedCapture(Intent(Intent.ACTION_SEND)) }
    }
    @Test fun importedImageAndPdfRemainReadableWithoutOriginalAndRenderBoundedPreviews() = runBlocking<Unit> {
        val context = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val directory = File(context.cacheDir, "capture/intake-${newId()}").apply { mkdirs() }
        val image = File(directory, "whiteboard.png"); val pdf = File(directory, "specification.pdf")
        Bitmap.createBitmap(96, 48, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.BLUE); image.outputStream().use { compress(Bitmap.CompressFormat.PNG, 100, it) }; recycle() }
        PdfDocument().let { doc -> try { val page = doc.startPage(PdfDocument.PageInfo.Builder(240, 320, 1).create()); page.canvas.drawColor(android.graphics.Color.WHITE); doc.finishPage(page); pdf.outputStream().use { doc.writeTo(it) } } finally { doc.close() } }
        val db = Room.inMemoryDatabaseBuilder<WorklogDatabase>(context).setDriver(BundledSQLiteDriver()).setQueryCoroutineContext(Dispatchers.IO).build()
        val store = JournalFileStore(context.filesDir) { openDatabase(context, it) }
        val platform = object : PlatformServices {
            override val platformName = "test"
            override suspend fun importModel(): String? = null
            override suspend fun export(name: String, content: String, mime: String): String? = null
            override suspend fun infer(model: String, prompt: String, grammar: String): String = error("unused")
            override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
            override fun sessionChanged() = Unit
            override fun requestNotifications() = Unit
        }
        val r = Repository(db, platform); var note: RawNoteRow? = null
        try {
            r.initialize(); val draft = r.ensureDraft()
            for (source in listOf(image, pdf)) { val row = store.importAttachment(source.inputStream(), source.name, if (source == image) "image/png" else "application/pdf", null, null); r.attachDraftFile(draft.id, row) }
            note = r.captureDraft(draft.id).note; image.delete(); pdf.delete()
            val files = r.dao.attachmentList(); assertEquals(2, files.size)
            for (file in files) {
                val preview = context.services.attachmentPreview(file, 256); assertNotNull(preview); assertTrue(maxOf(preview!!.width, preview.height) <= 256)
                val uri = FileProvider.getUriForFile(context, context.packageName + ".files", store.resolve(file.storageName), file.name)
                assertTrue(context.contentResolver.openInputStream(uri)!!.use { it.read() } >= 0)
            }
            assertEquals("", r.dao.revision(note.currentRevisionId)!!.text); assertTrue(r.dao.activityList().isEmpty())
            r.deleteNote(note.id); assertTrue(files.none { File(context.filesDir, it.storageName).exists() }); note = null
        } finally { note?.let { r.deleteNote(it.id) }; db.close(); directory.deleteRecursively() }
    }
}
