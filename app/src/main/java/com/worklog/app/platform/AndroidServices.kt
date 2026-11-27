package com.worklog.app.platform

import android.content.Context
import android.net.Uri
import com.worklog.shared.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.security.MessageDigest
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume

class AndroidServices(val context: Context) : PlatformServices {
    val captureFiles by lazy { CaptureFiles(context) { repository } }
    var capturePicker: ((String, String) -> Unit)? = null
    override val captureKinds = listOf("PHOTO", "DOCUMENT", "CAMERA")
    override val fileImportMessages get() = captureFiles.messages
    override fun chooseCaptureFiles(draftId: String, kind: String) { captureFiles.launchPicker("draft/$draftId", kind, capturePicker ?: error("Open Worklog to select a file.")) }
    override fun chooseNoteFiles(noteId: String, kind: String) { captureFiles.launchPicker("note/$noteId", kind, capturePicker ?: error("Open Worklog to select a file.")) }
    override suspend fun attachmentPreview(file: AttachmentRow, maxSize: Int) = captureFiles.preview(file, maxSize)
    override fun shareAttachment(file: AttachmentRow) { captureFiles.share(file) }
    override val canShareFiles = true
    override val platformName = "Android"
    override val canClearJournal = true
    override fun cancelBackgroundWork() { context.stopService(android.content.Intent(context, OrganisationService::class.java)) }
    override suspend fun modelAvailable(path: String): Boolean = checkLocalModelFile(path)
    override val localFilesAvailable = true
    private val store by lazy { JournalFileStore(context.filesDir) { path -> openDatabase(context, path) } }
    var documentPicker: ((Array<String>) -> Unit)? = null
    var pendingDocument: Continuation<Uri?>? = null
    private suspend fun pickDocument(): Uri? = suspendCancellableCoroutine { c -> pendingDocument = c; c.invokeOnCancellation { pendingDocument = null }; (documentPicker ?: error("Open Worklog to choose a file."))(arrayOf("*/*")) }
    override suspend fun importAttachment(activityId: String?, projectId: String?): AttachmentRow? {
        val uri = pickDocument() ?: return null
        return withContext(Dispatchers.IO) {
            var name = "Attachment"
            context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor -> if (cursor.moveToFirst()) name = cursor.getString(0) ?: name }
            store.importAttachment(requireNotNull(context.contentResolver.openInputStream(uri)), name, context.contentResolver.getType(uri) ?: "application/octet-stream", activityId, projectId)
        }
    }
    override fun openAttachment(file: AttachmentRow) {
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".files", store.resolve(file.storageName), file.name)
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW).setDataAndType(uri, file.mime).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK or android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    override fun openLink(url: String) {
        val uri = Uri.parse(url); require(uri.scheme in listOf("https", "http"))
        context.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, uri).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    override suspend fun createBackup(): String? {
        repository.checkpointSession()
        val file = store.createBackup(context.getDatabasePath("worklog.db"))
        try {
            val uri = suspendCancellableCoroutine<Uri?> { c -> pendingExport = c; c.invokeOnCancellation { pendingExport = null }; (exportPicker ?: error("Open Worklog to save a backup."))("Worklog-${today()}.worklog") } ?: return null
            withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt").use { output -> requireNotNull(output); file.inputStream().use { it.copyTo(output) } } }
            return uri.toString()
        } finally { file.delete() }
    }
    override suspend fun prepareRestore(): BackupSnapshot? {
        val uri = pickDocument() ?: return null
        return store.prepareRestore(requireNotNull(context.contentResolver.openInputStream(uri)))
    }
    override suspend fun discardRestore(snapshot: BackupSnapshot) { store.discardUnusedRestore(snapshot, repository.dao.attachmentList()) }
    override suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) { store.removeUnusedAttachments(candidates, current) }
    override suspend fun localStorageUsage(current: List<AttachmentRow>) = store.localStorageUsage(current)
    override suspend fun cleanStaleImports(current: List<AttachmentRow>) = store.cleanStaleImports(current)
    var backAction: (() -> Boolean)? = null
    override fun setBackHandler(handler: (() -> Boolean)?) { backAction = handler }
    var modelPicker: (() -> Unit)? = null
    var exportPicker: ((String) -> Unit)? = null
    var permissionRequest: (() -> Unit)? = null
    var pendingModel: Continuation<Uri?>? = null
    var pendingExport: Continuation<Uri?>? = null
    lateinit var repository: Repository
    override suspend fun importModel(): String? {
        val uri = suspendCancellableCoroutine<Uri?> { c -> pendingModel = c; c.invokeOnCancellation { pendingModel = null }; (modelPicker ?: error("Open Worklog to import a model."))() } ?: return null
        return withContext(Dispatchers.IO) {
            val directory = File(context.filesDir, "models").apply { mkdirs() }
            val temporary = File.createTempFile("import-", ".part", directory)
            try {
                val hash = MessageDigest.getInstance("SHA-256"); var size = 0L
                context.contentResolver.openInputStream(uri).use { input ->
                    requireNotNull(input) { "Cannot read this model file." }
                    temporary.outputStream().use { output ->
                        val buffer = ByteArray(1024 * 1024)
                        while (true) { val count = input.read(buffer); if (count < 0) break; size += count; require(size <= 4L * 1024 * 1024 * 1024) { "Model exceeds the 4 GB import limit." }; hash.update(buffer, 0, count); output.write(buffer, 0, count) }
                    }
                }
                require(temporary.inputStream().use { ByteArray(4).also { header -> it.read(header) }.toString(Charsets.US_ASCII) } == "GGUF") { "Choose a valid GGUF model." }
                val digest = hash.digest().joinToString("") { "%02x".format(it) }; val target = File(directory, "$digest.gguf")
                if (!target.exists()) check(temporary.renameTo(target)) { "Could not finish importing the model." }
                target.absolutePath
            } finally { temporary.delete() }
        }
    }
    override suspend fun export(name: String, content: String, mime: String): String? {
        val uri = suspendCancellableCoroutine<Uri?> { c -> pendingExport = c; c.invokeOnCancellation { pendingExport = null }; (exportPicker ?: error("Open Worklog to export a report."))(name) } ?: return null
        withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri, "wt").use { output -> requireNotNull(output) { "Could not write the chosen document." }; output.write(content.toByteArray(Charsets.UTF_8)) } }
        return uri.toString()
    }
    override suspend fun infer(model: String, prompt: String, grammar: String): String = localInference(model, prompt, grammar)
    override fun processingRequested() {
        androidx.core.content.ContextCompat.startForegroundService(context, android.content.Intent(context, OrganisationService::class.java))
    }
    override fun sessionChanged() { SessionNotifications.refresh(context, repository) }
    override fun notificationStatus(): String {
        val manager = context.getSystemService(android.app.NotificationManager::class.java)
        val enabled = manager.areNotificationsEnabled()
        val promotion = if (android.os.Build.VERSION.SDK_INT >= 36) manager.canPostPromotedNotifications().toString() else "unsupported"
        val channel = manager.getNotificationChannel("work_sessions")
        val channelStatus = when (channel?.importance) {
            android.app.NotificationManager.IMPORTANCE_NONE -> "blocked"
            android.app.NotificationManager.IMPORTANCE_MIN -> "minimised; enable a higher importance for Live Alerts"
            android.app.NotificationManager.IMPORTANCE_LOW -> "silent; look in the silent notification section"
            null -> "created when a session starts"
            else -> "enabled"
        }
        return "Notifications: ${if (enabled) "allowed" else "blocked"}. Session channel: $channelStatus. Live Alert permission: $promotion."
    }
    override fun openNotificationSettings() {
        val fallback = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        context.startActivity(fallback.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
    }
    override fun openLiveAlertSettings() {
        if (android.os.Build.VERSION.SDK_INT < 36) { openNotificationSettings(); return }
        val promotion = android.content.Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_PROMOTION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE, context.packageName)
        try { context.startActivity(promotion.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: android.content.ActivityNotFoundException) { openNotificationSettings() }
    }
    override fun requestNotifications() { permissionRequest?.invoke() }
}
