package com.worklog.app.shared

import android.app.Activity
import android.app.Instrumentation
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.MediaStore
import androidx.test.core.app.ActivityScenario
import androidx.core.content.FileProvider
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.worklog.app.MainActivity
import com.worklog.app.WorklogApplication
import com.worklog.shared.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.io.File

/** Exercises real ActivityResult/import callbacks via platform services; no OEM picker UI or physical camera. */
class CapturePickerDeviceTest {
    @Test fun systemPhotoAndDocumentPickersCancelCleanlyAfterActivityRecreation() {
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val r = app.sharedRepository
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val id = newId()
        val text = "Generated system picker cancellation $id"
        val original = runBlocking { r.initialize(); r.ensureDraft() }
        runBlocking { val draft = r.ensureDraft(id); r.saveDraft(draft.copy(text = text, updatedAt = draft.updatedAt + 1)) }
        val launches = java.util.concurrent.atomic.AtomicInteger(0)
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                if (intent.action in listOf(MediaStore.ACTION_PICK_IMAGES, Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT, "androidx.activity.result.contract.action.PICK_IMAGES")) launches.incrementAndGet()
                return null // Launch the actual system picker; never select or inspect the user's files.
            }
        }
        var scenario: ActivityScenario<MainActivity>? = null
        instrumentation.addMonitor(monitor)
        try {
            scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).setAction("com.worklog.OPEN_DRAFT").putExtra("draftId", id))
            for ((index, kind) in listOf("PHOTO", "DOCUMENT").withIndex()) {
                scenario.recreate()
                app.services.chooseCaptureFiles(id, kind)
                val deadline = System.currentTimeMillis() + 10000
                while (launches.get() <= index) { check(System.currentTimeMillis() < deadline) { "System picker did not launch." }; Thread.sleep(50) }
                val pauseDeadline = System.currentTimeMillis() + 10000
                while (scenario.state == androidx.lifecycle.Lifecycle.State.RESUMED) { check(System.currentTimeMillis() < pauseDeadline) { "System picker did not open above Worklog." }; Thread.sleep(50) }
                // Return without touching any gallery/document item. A second Back also handles an OEM picker keyboard.
                repeat(2) {
                    if (runBlocking { r.dao.draft(id)?.importing == true }) {
                        instrumentation.uiAutomation.executeShellCommand("input keyevent BACK").close()
                        val until = System.currentTimeMillis() + 2000
                        while (runBlocking { r.dao.draft(id)?.importing == true } && System.currentTimeMillis() < until) Thread.sleep(50)
                    }
                }
                runBlocking {
                    assertFalse("Cancellation must release the composer", r.dao.draft(id)!!.importing)
                    assertNull(r.dao.draft(id)!!.importError); assertEquals(text, r.dao.draft(id)!!.text)
                    assertTrue(r.dao.attachmentList().none { it.draftId == id })
                    assertEquals(original.text, r.dao.draft(QUICK_DRAFT)!!.text)
                }
                instrumentation.sendStatus(0, android.os.Bundle().apply { putString("stream", "SYSTEM_PICKER_CANCEL $kind preservedDraft=true\n") })
            }
        } finally {
            instrumentation.removeMonitor(monitor); scenario?.close()
            runBlocking { if (r.dao.draft(id)?.importing == true) r.draftImportState(id, false); r.discardDraft(id) }
        }
    }

    @Test fun photoDocumentAndCameraResultsImportPrivatelyAndCancellationAllowsAnotherPick() {
        val app = ApplicationProvider.getApplicationContext<WorklogApplication>()
        val r = app.sharedRepository
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val id = newId()
        val original = runBlocking { r.initialize(); r.ensureDraft() }
        val title = "Generated picker verification $id"
        runBlocking { val draft = r.ensureDraft(id); r.saveDraft(draft.copy(sourceTitle = title, updatedAt = draft.updatedAt + 1)) }
        val directory = File(app.cacheDir, "capture").apply { mkdirs() }
        val image = File(directory, "Worklog-picker-$id.png")
        val pdf = File(directory, "Worklog-picker-$id.pdf")
        val bitmap = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply { eraseColor(android.graphics.Color.rgb(40, 100, 85)) }
        image.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        PdfDocument().let { doc -> try { val page = doc.startPage(PdfDocument.PageInfo.Builder(120, 160, 1).create()); page.canvas.drawColor(android.graphics.Color.WHITE); doc.finishPage(page); pdf.outputStream().use { doc.writeTo(it) } } finally { doc.close() } }
        val pending = java.util.concurrent.atomic.AtomicReference<String?>(null)
        val cancelCamera = java.util.concurrent.atomic.AtomicBoolean(true)
        val intercepted = java.util.concurrent.atomic.AtomicInteger(0)
        var noteId: String? = null
        var scenario: ActivityScenario<MainActivity>? = null
        val outputs = mutableListOf<Uri>()
        val ownedFileIds = mutableSetOf<String>()
        val monitor = object : Instrumentation.ActivityMonitor() {
            override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
                val kind = pending.get() ?: return null
                if (kind == "CAMERA" && intent.action == MediaStore.ACTION_IMAGE_CAPTURE) {
                    val uri = intent.getParcelableExtra(MediaStore.EXTRA_OUTPUT, Uri::class.java)!!
                    outputs.add(uri); intercepted.incrementAndGet(); pending.set(null)
                    if (cancelCamera.get()) return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
                    app.contentResolver.openOutputStream(uri).use { bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it!!) }
                    return Instrumentation.ActivityResult(Activity.RESULT_OK, null)
                }
                if (kind != "CAMERA" && intent.action in listOf(MediaStore.ACTION_PICK_IMAGES, Intent.ACTION_OPEN_DOCUMENT, Intent.ACTION_GET_CONTENT, "androidx.activity.result.contract.action.PICK_IMAGES")) {
                    val source = if (kind == "PHOTO") image else pdf
                    val uri = FileProvider.getUriForFile(app, app.packageName + ".files", source)
                    intercepted.incrementAndGet(); pending.set(null)
                    return Instrumentation.ActivityResult(Activity.RESULT_OK, Intent().apply { data = uri; clipData = ClipData.newRawUri("Generated test file", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) })
                }
                return null
            }
        }
        instrumentation.addMonitor(monitor)
        fun waitFor(message: String, condition: () -> Boolean) {
            val deadline = System.currentTimeMillis() + 15000
            while (!condition()) { if (System.currentTimeMillis() > deadline) throw AssertionError(message); Thread.sleep(50) }
        }
        fun pick(kind: String) {
            pending.set(kind)
            instrumentation.sendStatus(0, android.os.Bundle().apply { putString("stream", "PICKER_STAGE $kind\n") })
            app.services.chooseCaptureFiles(id, kind)
            waitFor("Generated picker result was not intercepted") { pending.get() == null }
            instrumentation.waitForIdleSync()
        }
        fun waitFiles(count: Int) {
            waitFor("Expected generated imports: $count") { runBlocking { r.dao.attachmentList().count { it.draftId == id } == count && r.dao.draft(id)?.importing != true } }
            ownedFileIds.addAll(runBlocking { r.dao.attachmentList().filter { it.draftId == id }.map { it.id } })
        }
        try {
            scenario = ActivityScenario.launch(Intent(app, MainActivity::class.java).setAction("com.worklog.OPEN_DRAFT").putExtra("draftId", id))
            scenario!!.onActivity { assertEquals(id, it.intent.getStringExtra("draftId")) }
            waitFor("Real activity picker callbacks were not registered") { app.services.capturePicker != null }
            pick("CAMERA"); waitFiles(0)
            cancelCamera.set(false)
            pick("CAMERA"); waitFiles(1)
            pick("PHOTO"); waitFiles(2)
            pick("DOCUMENT"); waitFiles(3)
            assertEquals(4, intercepted.get())
            image.delete(); pdf.delete()
            runBlocking {
                val files = r.dao.attachmentList().filter { it.draftId == id }
                assertEquals(2, files.count { it.mime.startsWith("image/") })
                assertEquals(1, files.count { it.mime == "application/pdf" })
                files.forEach { assertNotNull(app.services.attachmentPreview(it, 256)) }
                assertEquals(original.text, r.dao.draft(QUICK_DRAFT)!!.text)
            }
            outputs.forEach { uri -> assertTrue(runCatching { app.contentResolver.openInputStream(uri)?.close() }.isFailure) }
            runBlocking { r.captureDraft(id) }
            waitFor("File-only note was not saved") { runBlocking { r.dao.draft(id)?.closed == true } }
            val files = runBlocking { r.dao.attachmentList().filter { it.id in ownedFileIds } }
            noteId = files.first().noteId
            runBlocking { val note = r.dao.note(noteId!!)!!; assertEquals("", r.dao.revision(note.currentRevisionId)!!.text); assertEquals(3, r.dao.attachmentList().count { it.noteId == noteId }); assertTrue(r.dao.runList().none { it.revisionId == note.currentRevisionId }) }
        } finally {
            instrumentation.removeMonitor(monitor); scenario?.close(); bitmap.recycle(); image.delete(); pdf.delete()
            runBlocking {
                val owned = r.dao.attachmentList().filter { it.draftId == id || it.id in ownedFileIds || it.name == image.name || it.name == pdf.name }
                owned.mapNotNull { it.noteId }.distinct().forEach { r.deleteNote(it) }
                owned.filter { it.noteId == null }.forEach { r.removeAttachment(it.id) }
                noteId?.let { r.deleteNote(it) }
                if (r.dao.draft(id)?.importing == true) r.draftImportState(id, false)
                r.discardDraft(id)
            }
        }
    }
}
