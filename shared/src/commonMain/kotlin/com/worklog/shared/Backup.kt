package com.worklog.shared

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable data class BackupSnapshot(
    val journal: JournalExport, val legacy: List<LegacyEntryRow>, val types: List<WorkTypeRow>,
    val contexts: List<NoteContextRow>, val meta: List<ActivityMetaRow>, val templates: List<TemplateRow>,
    val views: List<SavedViewRow>, val reflections: List<ReflectionRow>, val attachments: List<AttachmentRow>,
    val preferences: List<PreferenceRow>,
    val drafts: List<CaptureDraftRow> = emptyList(), val sources: List<CaptureSourceRow> = emptyList(),
    val workItems: List<WorkItemRow> = emptyList(), val manualTimes: List<ManualTimeRow> = emptyList(), val timeEdits: List<ManualTimeEditRow> = emptyList(),
    val sessionReviews: List<SessionReviewRow> = emptyList(),
    val reviewDecisions: List<ReviewDecisionRow> = emptyList(),
)
suspend fun snapshotDatabase(db: WorklogDatabase): BackupSnapshot {
    val d = db.dao()
    return BackupSnapshot(JournalExport(2, wallTime(), d.projectList(), d.noteList(), d.revisionList(), d.activityList(), d.runList(), d.tags(), d.activityTags(), d.sessionList(), d.intervals(), d.sessionLinks(), d.contextList(), d.noteTagList()), d.legacy(), d.workTypeList(), d.contextList(), d.metaList(), d.templateList(), d.viewList(), d.reflectionList(), d.attachmentList(), d.preferenceList(), d.draftList(), d.sourceList(), d.workItemList(), d.manualTimeList(), d.timeEditList(), d.sessionReviewList(), d.reviewDecisionList())
}
fun validateSnapshot(s: BackupSnapshot) {
    val j = s.journal
    fun ids(values: List<String>): Set<String> { require(values.all { it.isNotBlank() } && values.distinct().size == values.size) { "Backup contains invalid or duplicate IDs." }; return values.toSet() }
    val projects = ids(j.projects.map { it.id }); val notes = ids(j.notes.map { it.id }); val revisions = ids(j.revisions.map { it.id }); val activities = ids(j.activities.map { it.id }); val runs = ids(j.extractionRuns.map { it.id }); val types = ids(s.types.map { it.id }); val sessions = ids(j.sessions.map { it.id })
    require(j.revisions.all { it.noteId in notes && sha256(it.text) == it.hash && it.sequence > 0 }) { "Backup note integrity check failed." }
    require(j.notes.all { n -> j.revisions.any { it.id == n.currentRevisionId && it.noteId == n.id } }) { "Backup has a missing original note revision." }
    require(j.activities.all { it.revisionId in revisions && (it.projectId == null || it.projectId in projects) && (it.extractionId == null || it.extractionId in runs) && validDate(it.workDate) && (it.durationSeconds == null || it.durationSeconds > 0) }) { "Backup activity relationships are invalid." }
    j.activities.forEach { it.details() }
    require(j.extractionRuns.all { it.revisionId in revisions })
    require(s.contexts.all { it.noteId in notes && (it.projectId == null || it.projectId in projects) && (it.workTypeId == null || it.workTypeId in types) && (it.sessionId == null || j.sessions.any { session -> session.id == it.sessionId }) })
    require(s.meta.all { it.activityId in activities && (it.workTypeId == null || it.workTypeId in types) })
    require(j.sessions.all { (it.projectId == null || it.projectId in projects) && it.knownActiveMs >= 0 })
    require(j.sessions.count { it.state != "ENDED" } <= 1) { "Backup contains overlapping active sessions." }
    require(j.intervals.all { it.sessionId in sessions && it.checkpointMono >= it.startedMono && (it.endedMono == null || it.endedMono >= it.startedMono) })
    require(j.sessionActivities.all { it.sessionId in sessions && it.activityId in activities })
    require(j.noteTags.all { it.noteId in notes && j.tags.any { tag -> tag.id == it.tagId } })
    ids(s.workItems.map { it.id }); val manualTimes = ids(s.manualTimes.map { it.id }); ids(s.timeEdits.map { it.id })
    fun itemMatches(id: String?, project: String?) = id == null || s.workItems.any { it.id == id && it.projectId == project }
    require(s.workItems.all { (it.projectId == null || it.projectId in projects) && it.title.isNotBlank() && it.title.length <= 160 && it.status in workItemStatuses && (it.dueDate == null || validDate(it.dueDate)) }) { "Backup work items are invalid." }
    require(s.contexts.all { itemMatches(it.workItemId, it.projectId) }) { "Backup note/work-item relationships are invalid." }
    require(s.drafts.all { itemMatches(it.workItemId, it.projectId) }) { "Backup draft/work-item relationships are invalid." }
    require(j.sessions.all { itemMatches(it.workItemId, it.projectId) && (it.workTypeId == null || it.workTypeId in types) }) { "Backup session context is invalid." }
    require(s.manualTimes.all { (it.projectId == null || it.projectId in projects) && itemMatches(it.workItemId, it.projectId) && (it.workTypeId == null || it.workTypeId in types) && validDate(it.workDate) && it.durationSeconds in 1..172_800 && it.source in listOf("MANUAL_EXACT", "USER_ESTIMATE") }) { "Backup manual time is invalid." }
    s.timeEdits.forEach { edit ->
        require(edit.timeId in manualTimes)
        require(worklogJson.decodeFromString<ManualTimeRow>(edit.afterJson).id == edit.timeId)
        edit.beforeJson?.let { require(worklogJson.decodeFromString<ManualTimeRow>(it).id == edit.timeId) }
    }
    ids(s.sessionReviews.map { it.id })
    require(s.sessionReviews.map { it.sessionId to it.sequence }.distinct().size == s.sessionReviews.size) { "Backup contains duplicate session review versions." }
    s.sessionReviews.forEach { review -> validateSessionReview(review, requireNotNull(j.sessions.find { it.id == review.sessionId }) { "Backup review has no session." }) }
    require(s.reviewDecisions.map { it.runId to it.candidateIndex }.distinct().size == s.reviewDecisions.size) { "Backup contains duplicate extraction review decisions." }
    s.reviewDecisions.forEach { decision -> validateReviewDecision(decision,
        requireNotNull(j.extractionRuns.find { it.id == decision.runId }) { "Backup review has no run." },
        requireNotNull(j.revisions.find { it.id == decision.revisionId }) { "Backup review has no note revision." }, j.activities) }
    val drafts = ids(s.drafts.map { it.id })
    require(s.sources.all { it.noteId in notes })
    require(s.attachments.all { a -> listOf(a.activityId, a.projectId, a.noteId, a.draftId).count { it != null } == 1 && (a.activityId == null || a.activityId in activities) && (a.projectId == null || a.projectId in projects) && (a.noteId == null || a.noteId in notes) && (a.draftId == null || a.draftId in drafts) && a.size in 0..50L*1024*1024 }) { "Backup attachments must have exactly one existing owner (activity, project, note or draft)." }
    s.views.forEach { worklogJson.decodeFromString<JournalFilter>(it.filter) }
}
suspend fun Repository.restoreBackup(s: BackupSnapshot) {
    val removed = transaction {
    validateSnapshot(s)
    require(dao.currentSession() == null) { "Stop the current work session before restoring a backup." }
    require(dao.runList().none { it.status in listOf("QUEUED", "RUNNING") }) { "Cancel or finish queued AI processing before restoring." }
    require(dao.draftList().none { it.importing }) { "Wait for file imports to finish before restoring a backup." }
    val preserved = dao.preferenceList().filter { it.key in devicePreferenceKeys }
    val oldAttachments = dao.attachmentList()
    dao.clearReviewDecisions(); dao.clearSessionReviews(); dao.clearTimeEdits(); dao.clearManualTimes(); dao.clearAttachments(); dao.clearSources(); dao.clearDrafts(); dao.clearNoteTags(); dao.clearActivityTags(); dao.clearSessionLinks(); dao.clearIntervals(); dao.clearSessions(); dao.clearMeta(); dao.clearActivities(); dao.clearRuns(); dao.clearContexts(); dao.clearRevisions(); dao.clearNotes(); dao.clearTemplates(); dao.clearLegacy(); dao.clearWorkItems(); dao.clearProjects(); dao.clearTypes(); dao.clearTagsTable(); dao.clearViews(); dao.clearReflections(); dao.clearPreferences()
    val j = s.journal
    j.projects.forEach { dao.putProject(it) }; s.types.forEach { dao.putWorkType(it) }; s.workItems.forEach { dao.putWorkItem(it) }; s.manualTimes.forEach { dao.putManualTime(it) }; s.timeEdits.forEach { dao.putTimeEdit(it) }; j.notes.forEach { dao.insertNote(it) }; j.revisions.forEach { dao.insertRevision(it) }
    j.extractionRuns.forEach { dao.putRun(if (it.status in listOf("RUNNING", "QUEUED")) it.copy(status = "INTERRUPTED", error = "Restored note. Retry organisation when ready.") else it) }
    j.activities.forEach { dao.putActivity(it) }; j.tags.forEach { dao.putTag(it) }; j.activityTags.forEach { dao.putActivityTag(it) }; j.noteTags.forEach { dao.putNoteTag(it) }
    j.sessions.forEach { dao.putSession(if (it.state != "ENDED") it.copy(state = "INTERRUPTED", anchorMs = null, recoveryRequired = true, revision = it.revision + 1) else it) }
    j.intervals.forEach { dao.putInterval(if (it.endedMono == null) it.copy(interrupted = true) else it) }; j.sessionActivities.forEach { dao.linkSession(it) }
    s.sessionReviews.forEach { dao.putSessionReview(it) }
    s.reviewDecisions.forEach { dao.putReviewDecision(it) }
    s.contexts.forEach { dao.putContext(it) }; s.meta.forEach { dao.putMeta(it) }; s.templates.forEach { dao.putTemplate(it) }; s.views.forEach { dao.putView(it) }; s.reflections.forEach { dao.putReflection(it) }; s.drafts.forEach { dao.putDraft(it.copy(importing = false, importError = if (it.importing) "Import interrupted before backup. Select missing files again." else it.importError)) }; s.sources.forEach { dao.putSource(it) }; s.attachments.forEach { dao.putAttachment(it) }; s.legacy.forEach { dao.putLegacy(it) }
    s.preferences.filter { it.key !in devicePreferenceKeys }.forEach { dao.putPreference(it) }; preserved.forEach { dao.putPreference(it) }
    dao.putPreference(PreferenceRow("legacyImported", "true")); dao.putPreference(PreferenceRow("journalUpgrade", "3"))
    oldAttachments
    }
    platform.sessionChanged()
    cleanupAttachments(removed)
}
val devicePreferenceKeys = setOf("model", "notificationError", "dismissedSession", "notifications", "liveAlerts", "notificationsProjectNames")
suspend fun Repository.addAttachment(activityId: String?, projectId: String?) {
    require((activityId != null) xor (projectId != null))
    activityId?.let { requireNotNull(dao.activity(it)) }; projectId?.let { requireNotNull(dao.project(it)) }
    val file = platform.importAttachment(activityId, projectId) ?: return
    try {
        // The parent may have been removed while the system file picker was open.
        transaction {
            activityId?.let { requireNotNull(dao.activity(it)) { "This activity was removed. The file was not attached." } }
            projectId?.let { requireNotNull(dao.project(it)) { "This project was removed. The file was not attached." } }
            dao.putAttachment(file)
        }
    } catch (e: Exception) {
        kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { cleanupAttachments(listOf(file)) }
        throw e
    }
}
suspend fun Repository.removeAttachment(id: String) {
    val removed = transaction { dao.attachmentList().filter { it.id == id }.also { dao.deleteAttachment(id) } }
    cleanupAttachments(removed)
}
internal suspend fun Repository.cleanupAttachments(candidates: List<AttachmentRow>) {
    if (candidates.isEmpty()) return
    try { platform.removeUnusedAttachments(candidates, dao.attachmentList()) }
    catch (e: kotlinx.coroutines.CancellationException) { throw e }
    catch (e: Exception) { throw IllegalStateException("Records were updated, but local attachment cleanup could not finish. ${e.message.orEmpty()}", e) }
}
