package com.worklog.shared

const val QUICK_DRAFT = "00000000-0000-4000-8000-000000000001"
data class SavedCapture(val note: RawNoteRow, val draft: CaptureDraftRow)

suspend fun Repository.ensureDraft(id: String = QUICK_DRAFT): CaptureDraftRow = transaction {
    dao.draft(id) ?: CaptureDraftRow(id, projectId = if (id == QUICK_DRAFT) dao.preference("captureProject")?.takeIf { dao.project(it)?.status == "ACTIVE" } ?: dao.currentSession()?.projectId else null, workTypeId = if (id == QUICK_DRAFT) dao.preference("captureType")?.takeIf { value -> dao.workTypeList().any { it.id == value && !it.archived } } ?: dao.currentSession()?.workTypeId else null, workItemId = if (id == QUICK_DRAFT) dao.currentSession()?.workItemId else null, updatedAt = wallTime()).also { dao.putDraft(it) }
}
// Timestamp versions reject delayed keystroke writes after capture or a newer draft edit.
suspend fun Repository.saveDraft(row: CaptureDraftRow): CaptureDraftRow = transaction {
    require(row.text.length <= 100_000) { "A draft supports up to 100,000 characters." }
    require(row.sourceTitle.orEmpty().length <= 2_000 && row.sourceUrl.orEmpty().length <= 4_096 && row.sourceApp.orEmpty().length <= 500)
    val old = dao.draft(row.id)
    if (old != null && (old.closed || old.updatedAt > row.updatedAt)) old else row.copy(importing = old?.importing ?: false, importError = old?.importError, closed = false).also { dao.putDraft(it) }
}
suspend fun Repository.draftImportState(id: String, importing: Boolean, error: String? = null) = transaction {
    val draft = requireNotNull(dao.draft(id)); require(!draft.closed)
    dao.putDraft(draft.copy(importing = importing, importError = error))
}
suspend fun Repository.attachDraftFile(draftId: String, file: AttachmentRow) {
    try { transaction {
        require(dao.draft(draftId)?.closed == false) { "This draft was already saved or discarded." }
        dao.putAttachment(file.copy(activityId = null, projectId = null, noteId = null, draftId = draftId))
    } } catch (e: Exception) { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { cleanupAttachments(listOf(file)) }; throw e }
}
suspend fun Repository.attachNoteFile(noteId: String, file: AttachmentRow) {
    try { transaction {
        requireNotNull(dao.note(noteId)) { "This note was removed before import finished." }
        dao.putAttachment(file.copy(activityId = null, projectId = null, draftId = null, noteId = noteId))
    } } catch (e: Exception) { kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { cleanupAttachments(listOf(file)) }; throw e }
}
suspend fun Repository.captureDraft(id: String, sessionId: String? = null): SavedCapture = transaction {
    val draft = requireNotNull(dao.draft(id)); require(!draft.closed) { "This draft was already saved." }
    require(draft.text.length <= 100_000) { "Split this draft into notes of at most 100,000 characters." }
    require(!draft.importing) { "Wait for the selected files to finish importing." }
    val session = sessionId?.let { id ->
        requireNotNull(dao.session(id)) { "This work session is no longer available." }.also {
            require(it.state == "ACTIVE" || it.state == "PAUSED") { "Start a work session before saving a note." }
        }
    }
    val files = dao.attachmentList().filter { it.draftId == id }
    require(draft.text.isNotBlank() || files.isNotEmpty() || !draft.sourceUrl.isNullOrBlank()) { "Write a note or attach a file first." }
    val projectId = if (session != null) session.projectId else draft.projectId
    val workTypeId = if (session != null) session.workTypeId else draft.workTypeId
    // Keep task provenance when a note is captured from a task-linked session.
    // An explicit draft task wins, which supports capture from a task detail screen.
    val workItemId = draft.workItemId ?: session?.workItemId
    projectId?.let { require(dao.project(it)?.let { p -> p.status == "ACTIVE" || session?.projectId == p.id } == true) { "Choose an active project." } }
    workTypeId?.let { require(dao.workTypeList().any { t -> t.id == workTypeId && (!t.archived || session?.workTypeId == t.id) }) { "Choose an active work type." } }
    validateWorkItem(workItemId, projectId)
    val tagIds = draft.tagIds.split(',').filter(String::isNotBlank).distinct().takeLast(1)
    val availableTagIds = dao.tags().map { it.id }.toSet()
    require(tagIds.all { it in availableTagIds }) { "One of the selected tags was removed. Choose the tags again." }
    val now = wallTime(); val note = RawNoteRow(newId(), newId(), now, now)
    dao.insertNote(note); dao.insertRevision(RevisionRow(note.currentRevisionId, note.id, 1, draft.text, sha256(draft.text), now))
    dao.putContext(NoteContextRow(note.id, projectId, workTypeId, workItemId, session?.id))
    tagIds.forEach { dao.putNoteTag(NoteTagRow(note.id, it)) }
    if (listOf(draft.sourceTitle, draft.sourceUrl, draft.sourceApp).any { it != null }) dao.putSource(CaptureSourceRow(note.id, draft.sourceTitle, draft.sourceUrl, draft.sourceApp))
    files.forEach { dao.putAttachment(it.copy(draftId = null, noteId = note.id)) }
    val cleared = CaptureDraftRow(id, updatedAt = maxOf(now, draft.updatedAt + 1), closed = id != QUICK_DRAFT)
    dao.putDraft(cleared); SavedCapture(note, cleared)
}
suspend fun Repository.discardDraft(id: String) {
    val removed = transaction {
        val row = requireNotNull(dao.draft(id)); require(!row.importing) { "Wait for file import to finish." }
        val files = dao.attachmentList().filter { it.draftId == id }; files.forEach { dao.deleteAttachment(it.id) }
        dao.putDraft(CaptureDraftRow(id, updatedAt = maxOf(wallTime(), row.updatedAt + 1), closed = id != QUICK_DRAFT)); files
    }; cleanupAttachments(removed)
}
suspend fun Repository.attachmentCaption(id: String, caption: String) = transaction {
    require(caption.length <= 2_000) { "Keep captions within 2,000 characters." }
    dao.attachmentList().find { it.id == id }?.let { dao.putAttachment(it.copy(caption = caption)) }
}
