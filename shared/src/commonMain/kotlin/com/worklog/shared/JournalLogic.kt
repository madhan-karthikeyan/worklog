package com.worklog.shared

import kotlinx.serialization.Serializable

@Serializable data class JournalFilter(
    val search: String = "", val project: String? = null, val workType: String? = null,
    val tag: String = "", val from: String = "", val to: String = "", val pinned: Boolean = false,
    val blockers: Boolean = false, val evidence: Boolean = false, val review: String = "All", val archived: Boolean = false, val followUps: Boolean = false, val capturesOnly: Boolean = false, val workItem: String? = null,
)
data class JournalData(
    val projects: List<ProjectRow> = emptyList(), val notes: List<RawNoteRow> = emptyList(),
    val revisions: List<RevisionRow> = emptyList(), val activities: List<ActivityRow> = emptyList(),
    val contexts: List<NoteContextRow> = emptyList(), val meta: List<ActivityMetaRow> = emptyList(),
    val types: List<WorkTypeRow> = emptyList(), val runs: List<ExtractionRow> = emptyList(),
    val sessions: List<SessionRow> = emptyList(), val intervals: List<SessionIntervalRow> = emptyList(),
    val templates: List<TemplateRow> = emptyList(), val views: List<SavedViewRow> = emptyList(),
    val reflections: List<ReflectionRow> = emptyList(), val attachments: List<AttachmentRow> = emptyList(),
    val sources: List<CaptureSourceRow> = emptyList(),
    val workItems: List<WorkItemRow> = emptyList(), val manualTimes: List<ManualTimeRow> = emptyList(), val timeEdits: List<ManualTimeEditRow> = emptyList(),
    val sessionReviews: List<SessionReviewRow> = emptyList(),
    val reviewDecisions: List<ReviewDecisionRow> = emptyList(),
    val tags: List<TagRow> = emptyList(),
    val preferences: Map<String, String> = emptyMap(),
    val noteTags: List<NoteTagRow> = emptyList(),
) {
    fun revision(a: ActivityRow) = revisions.find { it.id == a.revisionId }
    fun meta(a: ActivityRow) = meta.find { it.activityId == a.id } ?: ActivityMetaRow(a.id)
    fun type(a: ActivityRow) = types.find { it.id == meta(a).workTypeId }
    fun workItemId(a: ActivityRow): String? = contexts.find { it.noteId == revision(a)?.noteId && it.projectId == a.projectId }?.workItemId
    fun workItemName(id: String?) = workItems.find { it.id == id }?.title
    fun projectName(id: String?) = projects.find { it.id == id }?.name
    fun title(a: ActivityRow) = a.details().title.ifBlank { a.details().workPerformed.ifBlank { revision(a)?.text.orEmpty() }.take(100) }.ifBlank { "Work activity" }
    fun run(note: RawNoteRow) = runs.filter { it.revisionId == note.currentRevisionId }.maxByOrNull { it.createdAt }
    fun unorganised() = notes.filter { n -> activities.none { it.revisionId == n.currentRevisionId && !it.stale } || reviewStatus(n) == "Needs review" }
    fun noteFiles(n: RawNoteRow) = attachments.filter { it.noteId == n.id }
    fun noteTagNames(n: RawNoteRow) = noteTags.filter { it.noteId == n.id }.mapNotNull { link -> tags.find { it.id == link.tagId }?.name }.sorted()
    fun noteTitle(n: RawNoteRow) = revisions.find { it.id == n.currentRevisionId }?.text?.takeIf { it.isNotBlank() }?.take(180) ?: sources.find { it.noteId == n.id }?.title ?: noteFiles(n).firstOrNull()?.name ?: sources.find { it.noteId == n.id }?.url ?: "Saved capture"
    fun reviewStatus(n: RawNoteRow): String {
        val latest = run(n)
        val progress = latest?.takeIf { it.status in listOf("READY", "APPROVED", "REVIEWED") }?.let {
            runCatching { extractionReviewProgress(it.id) }.getOrNull()
        }
        if (progress != null && (!progress.current || progress.remaining > 0)) return "Needs review"
        if (latest?.status == "QUEUED") return "Waiting to organise"
        if (latest?.status == "RUNNING") return "Organising"
        if (progress?.complete == true && progress.saved == progress.removedSaved) return "Suggestions reviewed"
        if (activities.any { it.revisionId == n.currentRevisionId && !it.stale }) return "Organised"
        return when (latest?.status) {
            "READY", "STALE", "APPROVED" -> "Needs review"
            "REVIEWED" -> "Suggestions reviewed"
            "FAILED", "INTERRUPTED" -> "Could not organise"
            else -> "Saved"
        }
    }
    fun noteMatchesProject(n: RawNoteRow, project: String?): Boolean {
        val ids = (listOf(contexts.find { it.noteId == n.id }?.projectId) + activities.filter { revision(it)?.noteId == n.id && !it.stale }.map { it.projectId }).filterNotNull()
        return project == null || if (project == "UNASSIGNED") ids.isEmpty() else project in ids
    }
    fun notesInRange(from: String, to: String, project: String? = null) = notes.filter { n -> localDate(n.createdAt) in from..to && noteMatchesProject(n, project) }
}
fun JournalFilter.valid(): Boolean = (from.isBlank() || validDate(from)) && (to.isBlank() || validDate(to)) && (from.isBlank() || to.isBlank() || from <= to)
fun projectMatches(filter: String?, actual: String?) = filter == null || if (filter == "UNASSIGNED") actual == null else filter == actual
fun JournalData.filteredActivities(f: JournalFilter): List<ActivityRow> = if (!f.valid() || f.capturesOnly) emptyList() else activities.filter { a ->
    val d = a.details(); val m = meta(a)
    projectMatches(f.workItem, workItemId(a)) && projectMatches(f.project, a.projectId) && (f.workType == null || if (f.workType == "UNLABELLED") m.workTypeId == null else f.workType == m.workTypeId) &&
    (f.from.isBlank() || a.workDate >= f.from) && (f.to.isBlank() || a.workDate <= f.to) &&
    (!f.followUps || d.blockers.isNotBlank() && !m.blockerResolved || d.nextSteps.isNotBlank() && !m.nextResolved) &&
    (!f.pinned || m.pinned) && (!f.blockers || d.blockers.isNotBlank() && !m.blockerResolved) &&
    (!f.evidence || d.evidence.isNotBlank() || attachments.any { it.activityId == a.id || it.noteId == revision(a)?.noteId } || sources.any { it.noteId == revision(a)?.noteId && it.url != null }) &&
    (f.archived == m.archived) && (f.tag.isBlank() || d.tags.any { it.equals(f.tag, true) }) &&
    (f.review == "All" || if (f.review == "Needs review") a.stale else f.review in listOf("Approved", "Organised") && !a.stale) &&
    (f.search.isBlank() || (listOf(d.title, d.workPerformed, d.outputs, d.outcome, d.impact, d.decisions, d.blockers, d.nextSteps, d.evidence, d.category, d.tags.joinToString(" "), revision(a)?.text.orEmpty(), projectName(a.projectId).orEmpty(), type(a)?.name.orEmpty(), workItemName(workItemId(a)).orEmpty()) + attachments.filter { it.activityId == a.id || it.noteId == revision(a)?.noteId }.flatMap { listOf(it.name, it.caption, it.sourceUrl.orEmpty()) } + sources.filter { it.noteId == revision(a)?.noteId }.flatMap { listOf(it.title.orEmpty(), it.url.orEmpty()) }).any { it.contains(f.search, true) })
}.sortedWith(compareByDescending<ActivityRow> { it.workDate }.thenByDescending { it.createdAt }.thenBy { it.id })
fun JournalData.filteredNotes(f: JournalFilter): List<RawNoteRow> = if (!f.valid() || f.pinned || f.followUps || f.blockers || f.archived || !f.capturesOnly && f.review in listOf("Approved", "Organised")) emptyList() else (if (f.capturesOnly && f.review != "Unorganised") notes else unorganised()).filter { n ->
    val c = contexts.find { it.noteId == n.id }; val date = localDate(n.createdAt)
    projectMatches(f.workItem, c?.workItemId) && (if (f.capturesOnly) noteMatchesProject(n, f.project) else projectMatches(f.project, c?.projectId)) && (f.workType == null || if (f.workType == "UNLABELLED") c?.workTypeId == null else f.workType == c?.workTypeId) &&
    (f.tag.isBlank() || noteTagNames(n).any { it.equals(f.tag, true) }) &&
    (f.from.isBlank() || date >= f.from) && (f.to.isBlank() || date <= f.to) &&
    (!f.evidence || noteFiles(n).isNotEmpty() || sources.any { it.noteId == n.id && it.url != null }) &&
    (f.review == "All" || f.review == "Unorganised" || f.review == "Approved" && reviewStatus(n) == "Organised" || reviewStatus(n) == f.review || mapOf("Saved note" to "Saved", "Retry available" to "Could not organise", "Queued" to "Waiting to organise", "Processing" to "Organising")[f.review] == reviewStatus(n)) &&
    (f.search.isBlank() || (listOf(revisions.find { it.id == n.currentRevisionId }?.text.orEmpty(), projectName(c?.projectId).orEmpty(), types.find { it.id == c?.workTypeId }?.name.orEmpty(), workItemName(c?.workItemId).orEmpty()) + noteTagNames(n) + noteFiles(n).flatMap { listOf(it.name, it.caption, it.sourceUrl.orEmpty()) } + sources.filter { it.noteId == n.id }.flatMap { listOf(it.title.orEmpty(), it.url.orEmpty()) }).any { it.contains(f.search, true) })
}
data class ActivityTotals(val count: Int, val explicitSeconds: Long, val estimatedSeconds: Long, val unknown: Int)
fun activityTotals(rows: List<ActivityRow>) = rows.filter { !it.stale }.let { approved -> ActivityTotals(approved.size,
    approved.filter { it.durationQualifier == "EXACT" }.sumOf { it.durationSeconds ?: 0 },
    approved.filter { it.durationQualifier == "APPROXIMATE" }.sumOf { it.durationSeconds ?: 0 },
    approved.count { it.durationSeconds == null || it.durationQualifier == "UNCERTAIN" }) }
fun timeSummary(t: ActivityTotals): String = buildList {
    if (t.explicitSeconds > 0) add("${minutesLabel(t.explicitSeconds)} explicit")
    if (t.estimatedSeconds > 0) add("${minutesLabel(t.estimatedSeconds)} estimated")
    if (t.unknown > 0) add("${t.unknown} with unknown time")
}.joinToString(" · ").ifBlank { "No duration recorded" }
fun minutesLabel(seconds: Long): String { val m = seconds / 60; return if (m < 60) "$m min" else "${m / 60}h ${m % 60}m" }
fun weekStart(date: String) = shiftDate(date, -(dateWeekday(date) - 1).toLong())
fun daysInRange(start: String, end: String, limit: Int = 3660): List<String> {
    require(validDate(start) && validDate(end) && start <= end)
    val result = mutableListOf<String>(); var day = start
    while (day <= end && result.size < limit) { result.add(day); day = shiftDate(day, 1) }; return result
}
// Use monotonic interval lengths, then allocate elapsed milliseconds against local midnight boundaries.
// Reboot gaps are excluded; a paused interval never grows. This is separate from activity duration.
fun sessionTimeInRange(intervals: List<SessionIntervalRow>, start: String, end: String, currentBoot: String = bootIdentity(), nowMono: Long = monotonicTime()): Long {
    val lower = dayBounds(start).first; val upper = dayBounds(end).second
    return intervals.sumOf { i ->
        val stop = i.endedMono ?: if (!i.interrupted && i.bootId == currentBoot) nowMono else i.checkpointMono
        val duration = (stop - i.startedMono).coerceAtLeast(0)
        (minOf(i.startedWall + duration, upper) - maxOf(i.startedWall, lower)).coerceAtLeast(0)
    }
}

data class WorkTimeTotals(val timerMs: Long, val manualExactSeconds: Long, val estimatedSeconds: Long)
fun JournalData.workTimeTotals(from: String, to: String, project: String? = null, workItem: String? = null, workType: String? = null, nowMono: Long = monotonicTime()): WorkTimeTotals {
    require(validDate(from) && validDate(to) && from <= to)
    val matched = sessions.filter { projectMatches(project, it.projectId) && projectMatches(workItem, it.workItemId) && projectMatches(if (workType == "UNLABELLED") "UNASSIGNED" else workType, it.workTypeId) }.associateBy { it.id }
    val manual = manualTimes.filter { !it.deleted && it.workDate in from..to && projectMatches(project, it.projectId) && projectMatches(workItem, it.workItemId) && projectMatches(if (workType == "UNLABELLED") "UNASSIGNED" else workType, it.workTypeId) }
    val grouped = intervals.groupBy { it.sessionId }; val reviews = sessionReviews.groupBy { it.sessionId }.mapValues { it.value.maxBy { r -> r.sequence } }
    val timedIntervals = matched.values.flatMap { s -> reviewedIntervals(s, grouped[s.id].orEmpty(), reviews[s.id]) }
    return WorkTimeTotals(sessionTimeInRange(timedIntervals, from, to, nowMono = nowMono), manual.filter { it.source == "MANUAL_EXACT" }.sumOf { it.durationSeconds }, manual.filter { it.source == "USER_ESTIMATE" }.sumOf { it.durationSeconds })
}
