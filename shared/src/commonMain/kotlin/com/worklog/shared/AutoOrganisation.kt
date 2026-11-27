package com.worklog.shared

data class OrganisationBatch(val queued: Int, val alreadyOrganised: Int, val skipped: Int)

/** Queue current raw notes once; preserve existing manual/organised records and review decisions. */
suspend fun Repository.organiseAllNotes(retryOnly: Boolean = false): OrganisationBatch {
    val batch = transaction {
        val model = requireNotNull(dao.preference("model")) { "Choose a local model first. Notes remain saved." }
        var queued = 0; var organised = 0; var skipped = 0
        val runs = dao.runList()
        val activities = dao.activityList()
        for (note in dao.noteList()) {
            val revision = dao.revision(note.currentRevisionId) ?: continue
            val latest = runs.filter { it.revisionId == revision.id }.maxByOrNull { it.createdAt }
            if (retryOnly && latest?.status !in listOf("FAILED", "INTERRUPTED", "CANCELLED", "NO_SUGGESTIONS")) { skipped++; continue }
            if (revision.text.isBlank() || revision.text.length > 12_000) { skipped++; continue }
            val run = runs.filter { it.revisionId == revision.id && it.status in listOf("QUEUED", "RUNNING", "READY", "REVIEWED", "APPROVED") }.maxByOrNull { it.createdAt }
            val saved = activities.filter { it.revisionId == revision.id && !it.stale }
            // Resume a partial proposal without repeating its already-saved candidates.
            // Independent manual records are never replaced or duplicated by a batch.
            if (saved.isNotEmpty() && !(run?.status == "READY" && saved.all { it.extractionId == run.id })) { organised++; continue }
            if (run?.status in listOf("REVIEWED", "APPROVED")) { organised++; continue }
            val target = run ?: ExtractionRow(newId(), revision.id, revision.hash, model.substringAfterLast('/'), "QUEUED", null, null, wallTime(), wallTime()).also { dao.putRun(it) }
            dao.putPreference(PreferenceRow("autoSaveRun:" + target.id, "true"))
            queued++
        }
        OrganisationBatch(queued, organised, skipped)
    }
    if (batch.queued > 0) platform.processingRequested()
    return batch
}

/** All validation and decisions commit together; placeholders are presentation, never stored facts. */
internal suspend fun Repository.autoSaveExtraction(runId: String) = transaction {
    val run = dao.run(runId) ?: return@transaction
    if (run.status != "READY" || dao.preference("autoSaveRun:" + runId) != "true") return@transaction
    val progress = reviewProgressInside(runId)
    require(progress.current) { "The note changed before automatic organisation finished." }
    val revision = requireNotNull(dao.revision(run.revisionId))
    val context = dao.context(revision.noteId)
    val manualTags = dao.noteTagList().filter { it.noteId == revision.noteId }.mapNotNull { link -> dao.tags().find { it.id == link.tagId }?.name }
    for (candidate in reviewCandidates(run)) {
        if (progress.candidates.first { it.candidateIndex == candidate.candidateIndex }.decision != null) continue
        val project = context?.projectId ?: candidate.projectCandidateIds.singleOrNull()?.takeIf { dao.project(it)?.status == "ACTIVE" }
        val minutes = durationMinutes(candidate.durationMention.takeIf { candidate.workStatus != "PLANNED" })
        val sourceDate = mentionedDate(candidate.dateMention, localDate(revision.createdAt))
        val date = sourceDate ?: localDate(revision.createdAt)
        val details = candidate.toData().copy(
            tags = (manualTags.ifEmpty { candidate.tags }).take(1),
            dateBasis = if (sourceDate == null) "CAPTURE_DATE" else "SOURCE_MENTION",
        )
        saveActivity(null, revision.id, run.id, project ?: "", date, details,
            minutes?.toString().orEmpty(), candidate.durationMention?.qualifier ?: "EXACT", context?.workTypeId)
    }
    finishExtractionReview(runId)
    dao.putPreference(PreferenceRow("autoSaved:" + runId, "true"))
    dao.deletePreference("autoSaveRun:" + runId)
}

internal suspend fun Repository.tryAutoSaveExtraction(runId: String) {
    try { autoSaveExtraction(runId) }
    catch (cancelled: kotlinx.coroutines.CancellationException) { throw cancelled }
    catch (_: Exception) {
        transaction {
            dao.run(runId)?.takeIf { it.status == "READY" }?.let {
                dao.putRun(it.copy(error = "Could not save organisation automatically. Your note is safe; open its suggestions to retry.", updatedAt = wallTime()))
            }
            dao.deletePreference("autoSaveRun:" + runId)
        }
    }
}

suspend fun Repository.cancelAllOrganisation() = transaction {
    dao.runList().filter { it.status in listOf("QUEUED", "RUNNING") }.forEach {
        dao.putRun(it.copy(status = "CANCELLED", error = "Processing stopped. Your original note is saved.", updatedAt = wallTime()))
        dao.deletePreference("autoSaveRun:" + it.id)
    }
}

suspend fun Repository.saveAllOrganisationSuggestions(): Int {
    var saved = 0
    val ready = dao.runList().filter { it.status == "READY" }
    for (run in ready) {
        val current = runCatching { extractionReviewProgress(run.id).current }.getOrDefault(false)
        if (!current) continue
        transaction { dao.putPreference(PreferenceRow("autoSaveRun:" + run.id, "true")) }
        tryAutoSaveExtraction(run.id)
        if (dao.run(run.id)?.status == "REVIEWED") saved++
    }
    return saved
}
