package com.worklog.app.platform

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.FileProvider
import com.worklog.shared.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableSharedFlow
import java.io.File

class CaptureFiles(private val context: Context, private val repository: () -> Repository) {
    private val store = JournalFileStore(context.filesDir) { openDatabase(context, it) }
    val messages = MutableSharedFlow<String>(extraBufferCapacity = 10)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    fun importSelected(target: String, uris: List<Uri>, cameraTemporary: File? = null) { scope.launch {
        try { importNow(target, uris) } finally { cameraTemporary?.delete() }
    } }
    suspend fun importNow(target: String, uris: List<Uri>) = withContext(Dispatchers.IO) {
        val r = repository(); val note = target.startsWith("note/"); val id = target.substringAfter('/')
        val errors = mutableListOf<String>()
        try {
            require(uris.size <= 10) { "Choose up to 10 files at a time." }
            for (uri in uris.distinct()) {
                var name = "Selected file"
                try {
                    require(uri.scheme == "content") { "Choose a file using the system picker." }
                    name = "Attachment"
                    context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor -> if (cursor.moveToFirst()) name = cursor.getString(0) ?: name }
                    val file = store.importAttachment(requireNotNull(context.contentResolver.openInputStream(uri)), name, context.contentResolver.getType(uri)?.takeUnless { it == "application/octet-stream" } ?: android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase()) ?: "application/octet-stream", null, null)
                    if (note) r.attachNoteFile(id, file) else r.attachDraftFile(id, file)
                } catch (e: CancellationException) { throw e }
                catch (e: Exception) { errors += "$name: ${importFailure(e)}" }
            }
        } catch (e: CancellationException) { errors += "Import interrupted. Saved files remain; choose any missing files again."; throw e }
        catch (e: Exception) { errors += importFailure(e) }
        finally { withContext(NonCancellable) {
            val error = errors.distinct().joinToString("\n").takeIf { it.isNotEmpty() }
            if (!note && r.dao.draft(id)?.closed == false) r.draftImportState(id, false, error)
            if (note) messages.emit(error ?: if (uris.isEmpty()) "File selection cancelled." else "Selected files saved locally.")
        } }
    }
    fun launchPicker(target: String, kind: String, launch: (String, String) -> Unit) { scope.launch {
        try {
            val r = repository(); val id = target.substringAfter('/')
            if (target.startsWith("draft/")) r.draftImportState(id, true)
            else requireNotNull(r.dao.note(id)) { "This note was removed." }
            withContext(Dispatchers.Main) { launch(target, kind) }
        } catch (e: Exception) {
            val id = target.substringAfter('/')
            if (target.startsWith("draft/") && repository().dao.draft(id)?.closed == false) repository().draftImportState(id, false, importFailure(e))
            else messages.emit(importFailure(e))
        }
    } }
    suspend fun preview(file: AttachmentRow, maxSize: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val local = store.resolve(file.storageName)
        if (file.mime == "application/pdf" || file.name.endsWith(".pdf", true)) {
            ParcelFileDescriptor.open(local, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor -> PdfRenderer(descriptor).use { pdf ->
                if (pdf.pageCount == 0) return@withContext null
                pdf.openPage(0).use { page ->
                    val scale = minOf(1.5f, maxSize.coerceIn(128, 1600).toFloat() / maxOf(page.width, page.height).coerceAtLeast(1))
                    val bitmap = Bitmap.createBitmap((page.width * scale).toInt().coerceAtLeast(1), (page.height * scale).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                    bitmap.eraseColor(Color.WHITE); page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY); bitmap.asImageBitmap()
                }
            } }
        } else if (file.mime.startsWith("image/")) {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }; BitmapFactory.decodeFile(local.path, bounds)
            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Image preview is unavailable. Open the original file instead." }
            var sample = 1; while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxSize.coerceIn(128, 2048)) sample *= 2
            val bitmap = BitmapFactory.decodeFile(local.path, BitmapFactory.Options().apply { inSampleSize = sample }) ?: return@withContext null
            val orientation = try { android.media.ExifInterface(local.path).getAttributeInt(android.media.ExifInterface.TAG_ORIENTATION, 1) } catch (_: Exception) { 1 }
            val matrix = android.graphics.Matrix().apply { when (orientation) { 2 -> postScale(-1f, 1f); 3 -> postRotate(180f); 4 -> postScale(1f, -1f); 5 -> { postRotate(90f); postScale(-1f, 1f) }; 6 -> postRotate(90f); 7 -> { postRotate(270f); postScale(-1f, 1f) }; 8 -> postRotate(270f) } }
            if (orientation in 2..8) { val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true); if (rotated !== bitmap) bitmap.recycle(); rotated.asImageBitmap() } else bitmap.asImageBitmap()
        } else null
    }
    fun share(file: AttachmentRow) {
        val uri = FileProvider.getUriForFile(context, context.packageName + ".files", store.resolve(file.storageName), file.name)
        val send = Intent(Intent.ACTION_SEND).setType(file.mime).putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        context.startActivity(Intent.createChooser(send, "Share attachment").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
private fun importFailure(e: Exception): String = when (e) {
    is SecurityException -> "Access to a selected file expired. Choose or share it again."
    is IllegalArgumentException -> e.message ?: "Could not import this file. Choose a supported file up to 50 MB."
    else -> "Could not copy a selected file. Check available storage and choose it again. Files already imported remain saved."
}
