package com.worklog.shared

expect fun newId(): String
expect fun wallTime(): Long
expect fun localDate(epoch: Long): String
expect fun today(): String
expect fun validDate(value: String): Boolean
expect fun shiftDate(value: String, days: Long): String
expect fun sha256(value: String): String
expect fun bootIdentity(): String
expect fun monotonicTime(): Long

data class WorklogProfile(val id: String, val name: String, val icon: String)

interface PlatformServices {
    val platformName: String
    val canClearJournal: Boolean get() = false
    fun profiles(): List<WorklogProfile> = emptyList()
    fun activeProfileId(): String? = null
    suspend fun createProfile(name: String, icon: String): WorklogProfile? = null
    suspend fun updateProfile(profile: WorklogProfile) {}
    suspend fun deleteProfile(id: String) {}
    suspend fun selectProfile(id: String) {}
    fun cancelBackgroundWork() {}
    suspend fun modelAvailable(path: String): Boolean? = null
    val localFilesAvailable: Boolean get() = false
    suspend fun importModel(): String?
    suspend fun export(name: String, content: String, mime: String): String?
    suspend fun infer(model: String, prompt: String, grammar: String): String
    suspend fun importAttachment(activityId: String?, projectId: String?): AttachmentRow? = error("Attachments are unavailable here.")
    fun openAttachment(file: AttachmentRow) { error("Cannot open this attachment.") }
    fun openLink(url: String) { error("Cannot open this link.") }
    suspend fun createBackup(): String? = error("Backup is unavailable here.")
    suspend fun prepareRestore(): BackupSnapshot? = error("Restore is unavailable here.")
    suspend fun discardRestore(snapshot: BackupSnapshot) {}
    suspend fun removeUnusedAttachments(candidates: List<AttachmentRow>, current: List<AttachmentRow>) {}
    suspend fun localStorageUsage(current: List<AttachmentRow>): LocalStorageUsage? = null
    suspend fun cleanStaleImports(current: List<AttachmentRow>): StorageCleanup = error("Storage cleanup is unavailable here.")
    fun chooseCaptureFiles(draftId: String, kind: String) { error("File selection is unavailable here.") }
    fun chooseNoteFiles(noteId: String, kind: String) { error("File selection is unavailable here.") }
    val captureKinds: List<String> get() = if (localFilesAvailable) listOf("DOCUMENT") else emptyList()
    val fileImportMessages: kotlinx.coroutines.flow.Flow<String> get() = kotlinx.coroutines.flow.emptyFlow()
    suspend fun attachmentPreview(file: AttachmentRow, maxSize: Int = 2048): androidx.compose.ui.graphics.ImageBitmap? = null
    fun shareAttachment(file: AttachmentRow) { openAttachment(file) }
    val canShareFiles: Boolean get() = false
    fun setBackHandler(handler: (() -> Boolean)?) {}
    fun processingRequested() {}
    fun sessionChanged()
    fun notificationStatus(): String = "Session controls are available in Worklog."
    fun openNotificationSettings() { requestNotifications() }
    fun openLiveAlertSettings() { openNotificationSettings() }
    fun requestNotifications()
}

expect fun dateWeekday(date: String): Int
expect fun monthDays(date: String): Int
expect fun shiftMonth(date: String, months: Long): String
expect fun localTimeLabel(epoch: Long): String
expect fun dayBounds(date: String): Pair<Long, Long>

expect fun isoDateFromUtc(epoch: Long): String

expect fun localTimestamp(date: String, time: String): Long?

expect fun localClockLabel(epoch: Long): String
