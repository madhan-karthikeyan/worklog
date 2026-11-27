package com.worklog.shared

/** Clears recorded work while preserving the user's labels, work types, templates and preferences. */
suspend fun Repository.clearRecordedData(): String? {
    platform.cancelBackgroundWork()
    val removedFiles = transaction {
        val attachments = dao.attachmentList()
        val preferences = dao.preferenceList().map { it.key }

        dao.detachTemplateProjects()
        dao.clearReviewDecisions()
        dao.clearSessionReviews()
        dao.clearTimeEdits()
        dao.clearManualTimes()
        dao.clearAttachments()
        dao.clearSources()
        dao.clearDrafts()
        dao.clearNoteTags()
        dao.clearActivityTags()
        dao.clearSessionLinks()
        dao.clearIntervals()
        dao.clearSessions()
        dao.clearMeta()
        dao.clearActivities()
        dao.clearRuns()
        dao.clearContexts()
        dao.clearRevisions()
        dao.clearNotes()
        dao.clearLegacy()
        dao.clearWorkItems()
        dao.clearProjects()
        dao.clearViews()
        dao.clearReflections()

        preferences.filter {
            it.startsWith("projectColor:") || it.startsWith("projectIcon:") ||
                it.startsWith("pinProject:") || it.startsWith("autoSaveRun:") ||
                it.startsWith("autoSaved:") || it in setOf(
                    "captureProject", "captureWorkItem", "captureTask",
                    "dismissedSession", "notificationError",
                )
        }.forEach { dao.deletePreference(it) }
        attachments
    }

    var warning: String? = null
    try {
        platform.removeUnusedAttachments(removedFiles, dao.attachmentList())
    } catch (_: Exception) {
        warning = "Recorded work was cleared, but some imported attachment files could not be removed."
    } finally {
        platform.sessionChanged()
    }
    return warning
}
