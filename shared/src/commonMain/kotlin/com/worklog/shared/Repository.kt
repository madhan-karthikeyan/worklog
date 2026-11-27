package com.worklog.shared

import androidx.room.immediateTransaction
import androidx.room.useWriterConnection
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.encodeToString

class Repository(val db: WorklogDatabase, val platform: PlatformServices) {
    val dao = db.dao()
    private val inferenceLock = Mutex()
    private val initializationLock = Mutex()
    private var initialized = false
    internal suspend fun <T> transaction(block: suspend () -> T): T = db.useWriterConnection { it.immediateTransaction { block() } }

    suspend fun initialize() = initializationLock.withLock {
        if (initialized) { transaction { recoverSession() }; return@withLock }
        transaction {
            if (dao.preference("legacyImported") != "true") {
                dao.legacy().forEach { old ->
                    val revision = newId()
                    dao.insertNote(RawNoteRow(old.id, revision, old.createdAt, old.updatedAt))
                    dao.insertRevision(RevisionRow(revision, old.id, 1, old.rawNote, sha256(old.rawNote), old.createdAt))
                    val data = ActivityData(title = old.title.orEmpty(), category = old.category.orEmpty(), workPerformed = old.workCompleted.orEmpty(), outcome = old.outcome.orEmpty(), blockers = old.blockers.orEmpty(), nextSteps = old.nextSteps.orEmpty(), evidence = old.evidence.orEmpty(), dateBasis = "USER_CONFIRMED", durationBasis = old.durationMinutes?.let { "Legacy user duration" })
                    dao.putActivity(ActivityRow(old.id, revision, null, old.projectId, old.workDate, worklogJson.encodeToString(data), old.durationMinutes?.toLong()?.times(60), old.durationMinutes?.let { "EXACT" }, false, old.createdAt, old.updatedAt))
                }
                dao.putPreference(PreferenceRow("legacyImported", "true"))
            }
            if (dao.preference("defaultWorkTypesSeeded") != "true") {
                if (dao.workTypeList().isEmpty()) defaultWorkTypes.forEachIndexed { index, name -> dao.putWorkType(WorkTypeRow(newId(), name, workTypeColors[index % workTypeColors.size], index, false)) }
                dao.putPreference(PreferenceRow("defaultWorkTypesSeeded", "true"))
            }
            if (dao.preference("starterTagsSeeded") != "true") {
                if (dao.tags().isEmpty()) starterTags.forEach { name -> dao.putTag(TagRow(newId(), name)) }
                dao.putPreference(PreferenceRow("starterTagsSeeded", "true"))
            }
            // Add role-relevant defaults to existing installations without replacing user edits.
            if (dao.preference("analystDefaultsSeeded") != "true") {
                val currentTypes = dao.workTypeList()
                defaultWorkTypes.filterNot { name -> currentTypes.any { it.name.equals(name, ignoreCase = true) } }
                    .forEachIndexed { index, name -> dao.putWorkType(WorkTypeRow(newId(), name, workTypeColors[(currentTypes.size + index) % workTypeColors.size], currentTypes.size + index, false)) }
                val currentTags = dao.tags().map { it.name.lowercase() }.toSet()
                starterTags.filterNot { it.lowercase() in currentTags }.forEach { dao.putTag(TagRow(newId(), it)) }
                val currentTemplates = dao.templateList()
                val existingTemplateNames = currentTemplates.map { it.name.trim().lowercase() }.toSet()
                val typesByName = dao.workTypeList().associateBy { it.name }
                starterTemplates.filterNot { it.first.trim().lowercase() in existingTemplateNames }.forEach { (name, body, type) ->
                    dao.putTemplate(TemplateRow(newId(), name, body, null, typesByName[type]?.id, false))
                }
                dao.putPreference(PreferenceRow("analystDefaultsSeeded", "true"))
            }
            if (dao.preference("minimalDefaultsProfile") != "1") migrateMinimalDefaults()
            if (dao.preference("journalUpgrade") != "4") {
                val types = dao.workTypeList()
                dao.activityList().forEach { activity -> dao.putMeta(ActivityMetaRow(activity.id, types.find { it.name == legacyType(activity.details().category) }?.id)) }
                dao.putPreference(PreferenceRow("journalUpgrade", "4"))
            }
            dao.interruptRuns()
            dao.draftList().filter { it.importing }.forEach { dao.putDraft(it.copy(importing = false, importError = "Import was interrupted. Saved files remain; select any missing files again.")) }
            recoverSession()
        }
        initialized = true
    }

    private suspend fun migrateMinimalDefaults() {
        val seededBefore = dao.preference("defaultWorkTypesSeeded") == "true" ||
            dao.preference("analystDefaultsSeeded") == "true" || dao.preference("starterTagsSeeded") == "true"
        val oldTypeNames = mapOf("Meeting / Discussion" to "Meeting", "Data Visualization" to "Visualization")
        oldTypeNames.forEach { (oldName, newName) ->
            val old = dao.workTypeList().firstOrNull { it.name.equals(oldName, true) } ?: return@forEach
            if (dao.workTypeList().none { it.name.equals(newName, true) }) dao.putWorkType(old.copy(name = newName))
            else dao.putWorkType(old.copy(archived = true))
        }
        if (seededBefore) setOf("Maintenance", "Support", "Administration").forEach { oldName ->
            dao.workTypeList().firstOrNull { it.name.equals(oldName, true) && !it.archived }?.let { dao.putWorkType(it.copy(archived = true)) }
        }
        var types = dao.workTypeList()
        defaultWorkTypes.filterNot { name -> types.any { it.name.equals(name, true) } }
            .forEach { name ->
                val position = (types.maxOfOrNull { it.position } ?: -1) + 1
                dao.putWorkType(WorkTypeRow(newId(), name, workTypeColors[position % workTypeColors.size], position, false))
                types = dao.workTypeList()
            }
        val defaults = defaultWorkTypes.mapIndexedNotNull { index, name -> types.firstOrNull { it.name.equals(name, true) }?.let { it.copy(position = index) } }
        defaults.forEach { dao.putWorkType(it) }
        types.filter { it.name !in defaultWorkTypes && !it.archived }.sortedBy { it.position }
            .forEachIndexed { index, row -> dao.putWorkType(row.copy(position = defaultWorkTypes.size + index)) }

        val existingTags = dao.tags()
        starterTags.filterNot { name -> existingTags.any { it.name.equals(name, true) } }
            .forEach { dao.putTag(TagRow(newId(), it)) }
        if (seededBefore) {
            val usedTags = (dao.noteTagList().map { it.tagId } + dao.activityTags().map { it.tagId }).toSet()
            val retiredDefaults = setOf("testing", "data-quality", "dashboard", "visualization")
            dao.tags().filter { it.name.lowercase() in retiredDefaults && it.id !in usedTags }.forEach { tag ->
                dao.deleteTag(tag.id)
                dao.preferenceList().filter { it.key == "tagColor:${tag.id}" }.forEach { dao.deletePreference(it.key) }
            }
        }

        val oldTemplateBodies = mapOf(
            "Research session" to "Investigated: \nFound: \nNext: ",
            "Debugging session" to "Issue: \nTried: \nResult: ",
            "Development update" to "Worked on: \nCompleted: \nNext: ",
            "Code review" to "Reviewed: \nFeedback: \nFollow-up: ",
            "Meeting notes" to "Discussed: \nDecisions: \nNext: ",
            "Learning session" to "Learned: \nPractised: \nNext: ",
            "Daily wrap-up" to "Completed: \nLearned: \nBlocked by: \nTomorrow: ",
            "Data cleaning" to "Dataset: \nQuality issue: \nCleaning steps: \nValidation: ",
            "SQL investigation" to "Question: \nQuery / tables: \nFinding: \nFollow-up: ",
            "Analysis memo" to "Question: \nMethod: \nObserved result: \nLimitations: \nNext: ",
            "Dashboard update" to "Data/source: \nChange: \nValidation: \nOpen issue: ",
        )
        val renamedTemplates = mapOf(
            "Research session" to "Research", "Debugging session" to "Debugging",
            "Development update" to "Development", "Meeting notes" to "Meeting Notes",
            "Learning session" to "Learning", "Daily wrap-up" to "Daily Review",
            "Data cleaning" to "Data Cleaning", "SQL investigation" to "SQL Query",
            "Analysis memo" to "Analysis",
        )
        oldTemplateBodies.forEach { (oldName, oldBody) ->
            val old = dao.templateList().firstOrNull { it.name.equals(oldName, true) } ?: return@forEach
            if (oldName == "Code review" || oldName == "Dashboard update") {
                if (old.text == oldBody && !old.pinned && old.projectId == null) dao.deleteTemplate(old.id)
                return@forEach
            }
            val newName = renamedTemplates.getValue(oldName)
            val same = dao.templateList().firstOrNull { it.name.equals(newName, true) && it.id != old.id }
            if (same != null) {
                if (old.text == oldBody && !old.pinned && old.projectId == null) dao.deleteTemplate(old.id)
                return@forEach
            }
            val desired = starterTemplates.first { it.first == newName }
            dao.putTemplate(old.copy(name = newName, text = if (old.text == oldBody) desired.second else old.text))
        }
        val byType = dao.workTypeList().associateBy { it.name }
        val templates = dao.templateList()
        starterTemplates.forEach { (name, body, type) ->
            val current = templates.firstOrNull { it.name.equals(name, true) }
            if (current == null) dao.putTemplate(TemplateRow(newId(), name, body, null, byType[type]?.id, false))
            else if (current.name != name) dao.putTemplate(current.copy(name = name))
        }
        dao.putPreference(PreferenceRow("minimalDefaultsProfile", "1"))
    }
    suspend fun capture(text: String, projectId: String? = null, workTypeId: String? = null, workItemId: String? = null): RawNoteRow {
        require(text.isNotBlank()) { "Write a work note first." }
        require(text.length <= 100_000) { "Split this note into smaller notes (100,000 characters maximum)." }
        val now = wallTime(); val id = newId(); val revision = newId()
        val row = RawNoteRow(id, revision, now, now)
        transaction {
            projectId?.let { require(dao.project(it)?.status == "ACTIVE") { "Choose an active project." } }
            workTypeId?.let { require(dao.workTypeList().any { t -> t.id == it && !t.archived }) { "Choose an active work type." } }
            dao.insertNote(row); dao.insertRevision(RevisionRow(revision, id, 1, text, sha256(text), now))
            validateWorkItem(workItemId, projectId)
            dao.putContext(NoteContextRow(id, projectId, workTypeId, workItemId))
        }
        return row
    }
    suspend fun revise(noteId: String, text: String) = transaction {
        require((text.isNotBlank() || dao.attachmentList().any { it.noteId == noteId } || dao.sourceList().any { it.noteId == noteId && it.url != null }) && text.length <= 100_000) { "Write a note or keep an attachment (100,000 characters maximum)." }
        val note = requireNotNull(dao.note(noteId)); val old = requireNotNull(dao.revision(note.currentRevisionId))
        if (old.text != text) {
            val now = maxOf(wallTime(), note.updatedAt + 1); val revision = newId()
            dao.insertRevision(RevisionRow(revision, noteId, old.sequence + 1, text, sha256(text), now))
            dao.putNote(note.copy(currentRevisionId = revision, updatedAt = now)); dao.stale(old.id)
        }
    }
    suspend fun deleteNote(id: String) {
        val removed = transaction {
            val revisions = dao.revisionList().filter { it.noteId == id }.map { it.id }.toSet()
            val activities = dao.activityList().filter { it.revisionId in revisions }.map { it.id }.toSet()
            val files = dao.attachmentList().filter { it.activityId in activities || it.noteId == id }
            dao.deleteLegacy(id); dao.deleteNote(id); files
        }
        cleanupAttachments(removed)
    }
    suspend fun project(id: String?, name: String, description: String): ProjectRow {
        require(name.isNotBlank()) { "A project name is required." }
        return transaction {
            val old = id?.let { dao.project(it) }; val now = wallTime()
            ProjectRow(old?.id ?: newId(), name.trim(), description.trim().ifBlank { null }, old?.status ?: "ACTIVE", old?.createdAt ?: now, maxOf(now, (old?.updatedAt ?: 0) + 1)).also { dao.putProject(it) }
        }
    }
    suspend fun saveTag(id: String?, name: String): TagRow = transaction {
        val normalized = name.trim().lowercase()
        require(normalized.length in 1..64) { "Use a tag name with 1 to 64 characters." }
        val tags = dao.tags()
        require(tags.none { it.id != id && it.name.equals(normalized, true) }) { "A tag with this name already exists." }
        val old = id?.let { selected -> tags.find { it.id == selected } ?: error("This tag was removed. Refresh and try again.") }
        val saved = TagRow(old?.id ?: newId(), normalized)
        dao.putTag(saved)
        if (old != null && old.name != normalized) {
            dao.activityList().forEach { activity ->
                val details = activity.details()
                if (details.tags.any { it.equals(old.name, true) }) {
                    dao.putActivity(activity.copy(data = worklogJson.encodeToString(details.copy(
                        tags = details.tags.map { if (it.equals(old.name, true)) normalized else it }.distinct()
                    ))))
                }
            }
        }
        saved
    }
    suspend fun deleteTag(id: String) = transaction {
        val tag = dao.tags().find { it.id == id } ?: return@transaction
        dao.activityList().forEach { activity ->
            val details = activity.details()
            val remaining = details.tags.filterNot { it.equals(tag.name, true) }
            if (remaining.size != details.tags.size) {
                dao.putActivity(activity.copy(data = worklogJson.encodeToString(details.copy(tags = remaining))))
            }
        }
        dao.deleteTag(id)
    }
    suspend fun deleteWorkType(id: String) = transaction {
        val type = dao.workTypeList().find { it.id == id } ?: return@transaction
        require(
            dao.contextList().none { it.workTypeId == id } &&
                dao.metaList().none { it.workTypeId == id } &&
                dao.templateList().none { it.workTypeId == id } &&
                dao.sessionList().none { it.workTypeId == id } &&
                dao.manualTimeList().none { it.workTypeId == id } &&
                dao.draftList().none { it.workTypeId == id }
        ) { "This work type is used by saved notes, activities, timers, time entries, templates or drafts. Archive it to preserve history." }
        dao.deleteWorkType(type.id)
        if (dao.preference("captureType") == id) dao.deletePreference("captureType")
    }
    suspend fun archive(project: ProjectRow) = dao.putProject(project.copy(status = if (project.status == "ACTIVE") "ARCHIVED" else "ACTIVE", updatedAt = maxOf(wallTime(), project.updatedAt + 1)))
    suspend fun preference(key: String, value: String) { dao.putPreference(PreferenceRow(key, value)); if (key.startsWith("notifications") || key == "liveAlerts") platform.sessionChanged() }
    suspend fun enqueueExtraction(revisionId: String, autoSave: Boolean = false): ExtractionRow = transaction {
        val revision = requireNotNull(dao.revision(revisionId))
        require(revision.text.isNotBlank()) { "This capture is saved. Add some text before using AI; attachments are never inspected automatically." }
        require(dao.note(revision.noteId)?.currentRevisionId == revisionId) { "Organise the newest note revision." }
        require(revision.text.length <= 12_000) { "This note is saved as Unorganised but is too long for the current model. Shorten it before retrying." }
        val model = dao.preference("model") ?: error("Choose a local model in Settings. Your note is already saved.")
        val run = dao.runList().firstOrNull { it.revisionId == revisionId && it.status in listOf("QUEUED", "RUNNING") } ?: ExtractionRow(newId(), revisionId, revision.hash, model.substringAfterLast('/'), "QUEUED", null, null, wallTime(), wallTime()).also { dao.putRun(it) }
        if (autoSave || dao.preference("autoSaveOrganisation") == "true") dao.putPreference(PreferenceRow("autoSaveRun:" + run.id, "true"))
        run
    }.also { platform.processingRequested() }

    suspend fun cancelExtraction(id: String) = transaction {
        dao.run(id)?.takeIf { it.status in listOf("QUEUED", "RUNNING") }?.let { dao.putRun(it.copy(status = "CANCELLED", error = "Cancelled. Your original note is saved.", updatedAt = wallTime())) }
    }
    suspend fun processPending() = inferenceLock.withLock {
        dao.runList().filter { it.status == "READY" && dao.preference("autoSaveRun:" + it.id) == "true" }.forEach { tryAutoSaveExtraction(it.id) }
        while (true) {
            val run = dao.runList().filter { it.status == "QUEUED" }.minByOrNull { it.createdAt } ?: break
            executeExtraction(run)
        }
    }
    // Kept for explicit inference integration tests; production capture uses the durable queue.
    suspend fun extract(revisionId: String): ExtractionRow = inferenceLock.withLock {
        val revision = requireNotNull(dao.revision(revisionId)); val model = dao.preference("model") ?: error("Import a local model first. Your note is already saved.")
        val queued = ExtractionRow(newId(), revision.id, revision.hash, model.substringAfterLast('/'), "QUEUED", null, null, wallTime(), wallTime())
        dao.putRun(queued); executeExtraction(queued)
    }
    private suspend fun executeExtraction(queued: ExtractionRow): ExtractionRow {
        val revision = dao.revision(queued.revisionId) ?: return queued.copy(status = "CANCELLED")
        var run = transaction {
            val current = dao.run(queued.id) ?: return@transaction null
            if (current.status != "QUEUED") return@transaction null
            current.copy(status = "RUNNING", updatedAt = wallTime()).also { dao.putRun(it) }
        } ?: return dao.run(queued.id) ?: queued.copy(status = "CANCELLED")
        try {
            val model = dao.preference("model") ?: error("Model disabled")
            val context = dao.context(revision.noteId)
            // A manual project is authoritative. The model only organises the work itself.
            val projects = if (context?.projectId != null || context?.workItemId != null) emptyList() else dao.projectList().filter { it.status == "ACTIVE" }
            val types = dao.workTypeList().filter { !it.archived }.take(64).map { it.name }
            val prompt = (if (context?.projectId != null || context?.workItemId != null) "The user has already selected a project or work item. Use project: null.\n" else "") + organisationPrompt(revision, projects, types)
            val json = kotlinx.coroutines.coroutineScope {
                try {
                    // Cancellation of this scope also interrupts the native inference binding.
                    val task = async { platform.infer(model, prompt, organisationGrammar(projects, types)) }
                    while (!task.isCompleted) {
                        kotlinx.coroutines.delay(100)
                        if (dao.run(run.id)?.status.let { it == null || it == "CANCELLED" }) { task.cancel(); throw CancellationException("Cancelled by user") }
                    }
                    task.await()
                } finally { /* Native cancellation is handled by the platform inference binding. */ }
            }
            val validated = validateOrganisation(json, revision, projects.map { it.id }.toSet(), types)
            val current = dao.note(revision.noteId)
            run = run.copy(status = if (current?.currentRevisionId != revision.id) "STALE" else if (validated.activities.isEmpty()) "NO_SUGGESTIONS" else "READY", json = worklogJson.encodeToString(validated), error = if (validated.activities.isEmpty()) "The model found no source-supported work details to suggest. Your note is saved and searchable. You can organise it manually." else null, updatedAt = wallTime())
        } catch (e: Exception) {
            run = run.copy(status = if (e is CancellationException && e !is TimeoutCancellationException) "CANCELLED" else "FAILED", error = organisationFailure(e), updatedAt = wallTime())
            kotlinx.coroutines.withContext(kotlinx.coroutines.NonCancellable) { if (dao.revision(run.revisionId) != null) dao.putRun(run) }
            if (e is CancellationException && !currentCoroutineContext().isActive) throw e
            return run
        }
        val completed = transaction {
            val current = dao.run(run.id)
            if (current == null || current.status == "CANCELLED") current ?: run.copy(status = "CANCELLED")
            else {
                val source = dao.revision(run.revisionId)
                val currentNote = source?.let { dao.note(it.noteId) }
                run.copy(status = if (currentNote?.currentRevisionId == run.revisionId) run.status else "STALE").also { dao.putRun(it) }
            }
        }
        if (completed.status == "READY") tryAutoSaveExtraction(completed.id)
        return dao.run(completed.id) ?: completed
    }

    suspend fun saveActivity(id: String?, revisionId: String, runId: String?, projectId: String?, date: String, data: ActivityData, minutes: String, qualifier: String, workTypeId: String? = null): ActivityRow = transaction {
        val revision = requireNotNull(dao.revision(revisionId)); val note = requireNotNull(dao.note(revision.noteId))
        require(note.currentRevisionId == revision.id) { "The original note changed. Review its newest revision first." }
        require(validDate(date)) { "Use a valid date: YYYY-MM-DD." }
        val seconds = if (minutes.isBlank()) null else {
            val value = minutes.toLongOrNull(); require(value != null && value > 0 && value <= Int.MAX_VALUE.toLong()) { "Duration must be a positive whole number of minutes." }; value * 60
        }
        require(data.workStatus != "PLANNED" || seconds == null) { "Planned work cannot have recorded time. Record time already spent as ongoing or completed work." }
        require(qualifier in listOf("EXACT", "APPROXIMATE", "UNCERTAIN"))
        require(data.category.length <= 64) { "Choose a supported category." }
        require(data.workStatus in listOf("UNKNOWN", "COMPLETED", "PLANNED", "ONGOING"))
        require(data.outcomeKind in listOf("UNKNOWN", "OBSERVED", "REPORTED", "HYPOTHESIS"))
        require(data.tags.size <= 12 && data.tags.all { it.isNotBlank() && it.length <= 64 })
        val old = id?.let { requireNotNull(dao.activity(it)) { "This activity was removed. Close this editor and return to the journal." } }
        old?.let { require(it.revisionId == revisionId && it.extractionId == runId && (runId == null || it.details().sourceCandidateIndex == data.sourceCandidateIndex)) { "Keep this activity linked to its original note and suggestion." } }
        val context = dao.context(revision.noteId)
        val chosenProject = if (projectId == "") null else projectId ?: context?.projectId
        chosenProject?.let { require(dao.project(it)?.let { p -> p.status == "ACTIVE" || old?.projectId == p.id || context?.projectId == p.id } == true) { "Choose an active project." } }
        runId?.let { require(dao.run(it)?.let { r -> r.revisionId == revision.id && r.sourceHash == revision.hash && r.status in listOf("READY", "APPROVED", "REVIEWED") } == true) { "This suggestion no longer matches the note." } }
        if (runId != null) {
            require(old == null || old.extractionId == runId && old.revisionId == revisionId && old.details().sourceCandidateIndex == data.sourceCandidateIndex) { "Keep this activity linked to its original suggestion." }
            if (old == null) {
                val progress = reviewProgressInside(runId)
                require(progress.current) { "This suggestion no longer matches the note." }
                val candidate = requireNotNull(progress.candidates.find { it.candidateIndex == data.sourceCandidateIndex }) { "Choose a suggestion from the saved proposal." }
                require(candidate.decision == null) { "This suggestion was already saved or skipped. Open a saved activity to edit it." }
            }
        }
        val now = wallTime()
        val row = ActivityRow(old?.id ?: newId(), revisionId, runId, chosenProject, date, worklogJson.encodeToString(data), seconds, seconds?.let { qualifier }, false, old?.createdAt ?: now, maxOf(now, (old?.updatedAt ?: 0) + 1))
        val oldMeta = dao.meta(row.id)
        val chosenType = if (workTypeId == "") null else workTypeId ?: oldMeta?.workTypeId ?: context?.workTypeId ?: dao.workTypeList().find { it.name == legacyType(data.category) }?.id
        require(chosenType == null || dao.workTypeList().any { it.id == chosenType && (!it.archived || oldMeta?.workTypeId == chosenType || context?.workTypeId == chosenType) }) { "Choose an active work type." }
        dao.putActivity(row); dao.putMeta((oldMeta ?: ActivityMetaRow(row.id)).copy(workTypeId = chosenType, blockerResolved = if (old?.details()?.blockers != data.blockers) false else oldMeta?.blockerResolved ?: false, nextResolved = if (old?.details()?.nextSteps != data.nextSteps) false else oldMeta?.nextResolved ?: false)); dao.clearTags(row.id)
        data.tags.map { it.trim().lowercase() }.distinct().forEach { name -> val tag = dao.tags().firstOrNull { it.name == name } ?: TagRow(newId(), name).also { dao.putTag(it) }; dao.putActivityTag(ActivityTagRow(row.id, tag.id)) }
        if (runId != null && old == null) dao.putReviewDecision(ReviewDecisionRow(runId, requireNotNull(data.sourceCandidateIndex), revision.id, revision.hash, "SAVED", row.id, now))
        row
    }
    suspend fun exportJournal(): String = transaction {
        worklogJson.encodeToString(JournalExport(2, wallTime(), dao.projectList(), dao.noteList(), dao.revisionList(), dao.activityList(), dao.runList(), dao.tags(), dao.activityTags(), dao.sessionList(), dao.intervals(), dao.sessionLinks(), dao.contextList(), dao.noteTagList()))
    }
    suspend fun removeModel() { dao.deletePreference("model") }
    suspend fun deleteActivity(id: String) {
        val removed = transaction { val files = dao.attachmentList().filter { it.activityId == id }; preserveLegacyReviewDecision(dao.activity(id)); dao.deleteActivity(id); files }
        cleanupAttachments(removed)
    }
    suspend fun startSession(projectId: String?, workItemId: String? = null, workTypeId: String? = null): SessionRow = transaction {
        startSessionInside(projectId, workItemId, workTypeId)
    }.also { platform.sessionChanged() }
    private suspend fun validateSessionContext(projectId: String?, workItemId: String?, workTypeId: String?) {
        projectId?.let { require(dao.project(it)?.status == "ACTIVE") { "Choose an active project." } }
        validateWorkItem(workItemId, projectId)
        workItemId?.let { require(dao.workItem(it)?.status != "DONE") { "Reopen this work item before starting a new session." } }
        workTypeId?.let { require(dao.workTypeList().any { t -> t.id == it && !t.archived }) { "Choose an active work type." } }
    }
    private suspend fun startSessionInside(projectId: String?, workItemId: String?, workTypeId: String?): SessionRow {
        require(dao.currentSession() == null) { "End the current session first." }
        validateSessionContext(projectId, workItemId, workTypeId)
        val row = SessionRow(newId(), projectId, "ACTIVE", wallTime(), null, 0, bootIdentity(), monotonicTime(), 1, false, workItemId, workTypeId)
        dao.putSession(row)
        dao.putInterval(SessionIntervalRow(newId(), row.id, row.bootId, row.startedAt, row.anchorMs!!, null, null, row.anchorMs, false))
        return row
    }
    suspend fun switchSession(id: String, expectedRevision: Long, projectId: String?, workItemId: String?, workTypeId: String?): SessionRow = transaction {
        val old = requireNotNull(dao.currentSession()) { "The current session ended. Start a new session instead." }
        require(old.id == id && old.revision == expectedRevision) { "This session changed. Refresh before switching." }
        require(old.projectId != projectId || old.workItemId != workItemId || old.workTypeId != workTypeId) { "Choose another project, work item or work type." }
        validateSessionContext(projectId, workItemId, workTypeId)
        changeSessionInside(id, "end", expectedRevision)
        startSessionInside(projectId, workItemId, workTypeId)
    }.also { platform.sessionChanged() }
    suspend fun showSessionNotification() {
        transaction { dao.putPreference(PreferenceRow("notifications", "true")); dao.deletePreference("dismissedSession"); dao.deletePreference("notificationError") }
        platform.sessionChanged()
    }
    suspend fun changeSession(id: String, action: String, expectedRevision: Long? = null) = transaction {
        changeSessionInside(id, action, expectedRevision)
    }.also { platform.sessionChanged() }
    internal suspend fun changeSessionInside(id: String, action: String, expectedRevision: Long? = null) {
        val original = requireNotNull(dao.session(id)); if (expectedRevision != null && original.revision != expectedRevision) return
        if (original.state == "ENDED") return
        val row = recovered(original)
        val elapsed = elapsed(row)
        val next = when (action) {
            "pause" -> row.copy(state = "PAUSED", knownActiveMs = elapsed, anchorMs = null)
            "resume" -> { require(row.state != "ACTIVE"); row.copy(state = "ACTIVE", bootId = bootIdentity(), anchorMs = monotonicTime(), recoveryRequired = false) }
            "end" -> row.copy(state = "ENDED", endedAt = wallTime(), knownActiveMs = elapsed, anchorMs = null)
            else -> error("Unknown session action")
        }
        closeSessionInterval(row)
        if (action == "resume") dao.putInterval(SessionIntervalRow(newId(), row.id, next.bootId, wallTime(), next.anchorMs!!, null, null, next.anchorMs, false))
        dao.putSession(next.copy(revision = row.revision + 1))
        // Resuming is an explicit request to make this ongoing session visible again.
        if (action == "resume" && dao.preference("dismissedSession") == row.id) dao.deletePreference("dismissedSession")
    }
    private suspend fun closeSessionInterval(row: SessionRow) {
        dao.openIntervals(row.id).forEach { interval ->
            val measured = row.state == "ACTIVE" && !row.recoveryRequired && !interval.interrupted && interval.bootId == bootIdentity()
            val end = if (measured) monotonicTime() else interval.checkpointMono
            // A monotonic value from another boot cannot locate an end in the current boot.
            // Close at the last known checkpoint, preserving the unknown gap for review.
            dao.putInterval(interval.copy(endedMono = end, endedWall = if (measured) wallTime() else interval.startedWall + (end - interval.startedMono).coerceAtLeast(0), checkpointMono = end, interrupted = interval.interrupted || row.recoveryRequired || !measured))
        }
    }
    private suspend fun recoverSession() { dao.currentSession()?.let { val row = recovered(it); if (row != it) { closeSessionInterval(row); dao.putSession(row) } } }
    suspend fun checkpointSession() = transaction {
        val row = dao.currentSession() ?: return@transaction
        if (row.state == "ACTIVE" && row.bootId == bootIdentity()) {
            val now = monotonicTime()
            dao.putSession(row.copy(knownActiveMs = elapsed(row), anchorMs = now))
            dao.openIntervals(row.id).filter { it.bootId == row.bootId && !it.interrupted }.maxByOrNull { it.startedMono }?.let { dao.putInterval(it.copy(checkpointMono = now)) }
        } else recoverSession()
    }
    suspend fun linkSession(sessionId: String, activityId: String) = transaction {
        requireNotNull(dao.session(sessionId)); requireNotNull(dao.activity(activityId))
        dao.linkSession(SessionActivityRow(sessionId, activityId, null))
    }
    private fun recovered(row: SessionRow): SessionRow = if (row.state == "ACTIVE" && (row.bootId != bootIdentity() || row.anchorMs == null || monotonicTime() < row.anchorMs)) row.copy(state = "INTERRUPTED", anchorMs = null, recoveryRequired = true, revision = row.revision + 1) else row
    fun elapsed(row: SessionRow): Long = row.knownActiveMs + if (row.state == "ACTIVE" && row.bootId == bootIdentity() && row.anchorMs != null) (monotonicTime() - row.anchorMs).coerceAtLeast(0) else 0
}
