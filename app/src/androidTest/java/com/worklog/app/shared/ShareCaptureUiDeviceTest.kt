package com.worklog.app.shared

import android.content.Intent
import android.graphics.pdf.PdfDocument
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import com.worklog.app.ShareCaptureActivity
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import java.io.File

class ShareCaptureUiDeviceTest {
    @get:Rule val compose = createComposeRule()
    private fun ensureCaptureAvailable(r: Repository): String? {
        val existing = runBlocking { r.dao.currentSession()?.id }
        if (existing != null) {
            compose.waitUntil(15000) { compose.onAllNodesWithTag("capture-note").fetchSemanticsNodes().isNotEmpty() }
            return null
        }
        compose.waitUntil(15000) { compose.onAllNodesWithText("Start a work session before capturing a note.").fetchSemanticsNodes().isNotEmpty() }
        compose.onNodeWithText("OK").performClick()
        compose.onNodeWithText("Start session").performScrollTo().performClick()
        compose.waitUntil(15000) { compose.onAllNodesWithTag("capture-note").fetchSemanticsNodes().isNotEmpty() }
        return runBlocking { r.dao.currentSession()?.id }
    }

    @Test fun externalTextShareCreatesSeparateRecoverableDraftAndPreservesQuickDraft() {
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>(); val r = app.sharedRepository
        val original = runBlocking { r.initialize(); r.ensureDraft() }
        val text = "Synthetic shared text ${newId()}\nhttps://example.invalid/worklog-reference"
        var draftId: String? = null; var createdSession: String? = null
        try {
            app.startActivity(Intent(app, ShareCaptureActivity::class.java).setAction(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text).putExtra(Intent.EXTRA_SUBJECT, "Synthetic reference").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            createdSession = ensureCaptureAvailable(r)
            compose.waitUntil(15000) { compose.onAllNodesWithTag("capture-note").fetchSemanticsNodes().any { it.config.getOrElse(androidx.compose.ui.semantics.SemanticsProperties.EditableText) { androidx.compose.ui.text.AnnotatedString("") }.text == text } }
            val draft = runBlocking { r.dao.draftList().single { it.text == text } }; draftId = draft.id
            assertEquals("Synthetic reference", draft.sourceTitle); assertEquals("https://example.invalid/worklog-reference", draft.sourceUrl)
            assertEquals(original.text, runBlocking { r.dao.draft(QUICK_DRAFT)!!.text }); assertNotEquals(QUICK_DRAFT, draft.id)
            assertTrue(runBlocking { r.dao.revisionList().none { it.text == text } })
        } finally { runBlocking {
            r.dao.draftList().filter { it.text == text }.forEach { if (it.importing) r.draftImportState(it.id, false); r.discardDraft(it.id) }
            createdSession?.let { id -> r.dao.currentSession()?.takeIf { it.id == id }?.let { r.changeSession(id, "end", it.revision) } }
        } }
    }
    @Test fun externalPdfShareCanSaveWithoutTextThenOpenInAppPreviewWithoutAi() {
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>(); val r = app.sharedRepository; runBlocking { r.initialize() }
        val filename = "Worklog-share-verification-${newId()}.pdf"; val source = File(app.cacheDir, "capture/$filename").apply { parentFile.mkdirs() }
        PdfDocument().let { doc -> try { val page = doc.startPage(PdfDocument.PageInfo.Builder(240, 320, 1).create()); page.canvas.drawColor(android.graphics.Color.WHITE); doc.finishPage(page); source.outputStream().use { doc.writeTo(it) } } finally { doc.close() } }
        var fileId: String? = null; var noteId: String? = null; var draftId: String? = null; var createdSession: String? = null
        try {
            val uri = FileProvider.getUriForFile(app, app.packageName + ".files", source, filename)
            app.startActivity(Intent(app, ShareCaptureActivity::class.java).setAction(Intent.ACTION_SEND).setType("application/pdf").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION))
            compose.waitUntil(15000) { runBlocking { r.dao.attachmentList().any { it.name == filename } } }
            createdSession = ensureCaptureAvailable(r)
            compose.waitUntil(15000) { compose.onAllNodesWithText(filename).fetchSemanticsNodes().isNotEmpty() }
            val imported = runBlocking { r.dao.attachmentList().single { it.name == filename } }; fileId = imported.id; draftId = imported.draftId
            source.delete()
            compose.onNodeWithText("Save note").performScrollTo().performClick()
            compose.waitUntil(10000) { runBlocking { r.dao.attachmentList().find { it.id == imported.id }?.noteId != null } }
            val file = runBlocking { r.dao.attachmentList().single { it.id == imported.id } }; noteId = file.noteId
            runBlocking { val note = r.dao.note(noteId!!)!!; assertEquals("", r.dao.revision(note.currentRevisionId)!!.text); assertTrue(r.dao.runList().none { it.revisionId == note.currentRevisionId }) }
            compose.onNodeWithText("Open note").performClick()
            compose.onNodeWithText("Attachment capture · no text added").performScrollTo().assertIsDisplayed()
            compose.onNodeWithTag("attachment-${file.id}").performScrollTo().performClick()
            compose.waitUntil(10000) { compose.onAllNodesWithText("First page · open original for all pages").fetchSemanticsNodes().isNotEmpty() }
            compose.onNodeWithText("Open original").assertIsDisplayed()
        } finally {
            runBlocking {
                val owned = r.dao.attachmentList().filter { it.name == filename }
                owned.mapNotNull { it.noteId }.distinct().forEach { r.deleteNote(it) }
                owned.mapNotNull { it.draftId }.distinct().forEach { if (r.dao.draft(it)?.importing == true) r.draftImportState(it, false); r.discardDraft(it) }
                noteId?.let { r.deleteNote(it) }
                draftId?.let { r.discardDraft(it) }
                createdSession?.let { id -> r.dao.currentSession()?.takeIf { it.id == id }?.let { r.changeSession(id, "end", it.revision) } }
            }; source.delete()
        }
    }
}
