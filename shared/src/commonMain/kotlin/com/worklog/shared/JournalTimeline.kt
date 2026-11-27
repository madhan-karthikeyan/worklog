package com.worklog.shared

internal data class JournalSessionGroup(val session: SessionRow, val day: String, val notes: List<RawNoteRow>)
internal data class JournalTimeline(val activities: List<ActivityRow>, val notes: List<RawNoteRow>, val sessions: List<JournalSessionGroup>, val noteCount: Int)

/** Group only visible notes; a session must never hide a matching capture. */
internal fun JournalData.timeline(filter: JournalFilter, now: Long = wallTime()): JournalTimeline {
    val activities = filteredActivities(filter)
    val matchingNotes = filteredNotes(filter)
    val captures = filteredNotes(filter.copy(capturesOnly = true))
    val activityNoteIds = activities.mapNotNull { revision(it)?.noteId }.toSet()
    val qualifyingIds = captures.mapTo(mutableSetOf()) { it.id } + activityNoteIds
    val recordFilter = filter.pinned || filter.blockers || filter.followUps || filter.evidence ||
        filter.archived || filter.review != "All" || filter.tag.isNotBlank()
    val groups = if (filter.capturesOnly || !filter.valid()) emptyList() else sessions.mapNotNull { session ->
        val start = localDate(session.startedAt)
        val end = localDate(session.endedAt ?: now)
        if (!projectMatches(filter.project, session.projectId) || !projectMatches(filter.workItem, session.workItemId) ||
            !(filter.workType == null || if (filter.workType == "UNLABELLED") session.workTypeId == null else filter.workType == session.workTypeId) ||
            filter.from.isNotBlank() && end < filter.from || filter.to.isNotBlank() && start > filter.to) return@mapNotNull null
        val linkedIds = contexts.filter { it.sessionId == session.id }.mapTo(mutableSetOf()) { it.noteId }
        val hasRecord = qualifyingIds.any { it in linkedIds }
        val nameMatches = listOf(projectName(session.projectId).orEmpty(), workItemName(session.workItemId).orEmpty(),
            types.find { it.id == session.workTypeId }?.name.orEmpty()).any { it.contains(filter.search, true) }
        if (recordFilter && !hasRecord || filter.search.isNotBlank() && !hasRecord && !nameMatches) return@mapNotNull null
        // A midnight-crossing session belongs to the selected day's scope; other days' notes stay standalone.
        val day = if (filter.from.isNotBlank() && start < filter.from) filter.from else start
        val rows = notes.filter { it.id in linkedIds && it.id in qualifyingIds && localDate(it.createdAt) == day }.sortedBy { it.createdAt }
        JournalSessionGroup(session, day, rows)
    }.sortedByDescending { it.session.startedAt }
    val groupedNoteIds = groups.flatMap { it.notes }.mapTo(mutableSetOf()) { it.id }
    return JournalTimeline(activities, matchingNotes.filterNot { it.id in groupedNoteIds }, groups, captures.size)
}

internal fun JournalData.projectLastWorkedAt(project: ProjectRow): Long = maxOf(
    contexts.filter { it.projectId == project.id }.mapNotNull { c -> notes.find { it.id == c.noteId }?.updatedAt }.maxOrNull() ?: 0,
    activities.filter { it.projectId == project.id && !it.stale }.maxOfOrNull { it.updatedAt } ?: 0,
    sessions.filter { it.projectId == project.id }.maxOfOrNull { it.endedAt ?: it.startedAt } ?: 0,
    manualTimes.filter { it.projectId == project.id && !it.deleted }.maxOfOrNull { it.updatedAt } ?: 0,
).takeIf { it > 0 } ?: project.updatedAt

internal fun countLabel(count: Int, singular: String, plural: String = singular + "s") = "$count " + if (count == 1) singular else plural
