package com.worklog.shared

import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable data class ReportActivity(val id: String, val revisionId: String, val project: String?, val date: String, val data: ActivityData, val durationSeconds: Long?, val durationQualifier: String?)
@Serializable data class WorkReport(val formatVersion: Int = 1, val start: String, val end: String, val exactSeconds: Long, val approximateSeconds: Long, val unknownDurationCount: Int, val activities: List<ReportActivity>)
fun buildReport(start: String, end: String, activities: List<ActivityRow>, projects: List<ProjectRow>): WorkReport {
    require(validDate(start) && validDate(end) && start <= end) { "Choose a valid date range." }
    val rows = activities.filter { !it.stale && it.workDate >= start && it.workDate <= end }
    return WorkReport(start = start, end = end,
        exactSeconds = rows.filter { it.durationQualifier == "EXACT" }.sumOf { it.durationSeconds ?: 0 },
        approximateSeconds = rows.filter { it.durationQualifier == "APPROXIMATE" }.sumOf { it.durationSeconds ?: 0 },
        unknownDurationCount = rows.count { it.durationSeconds == null || it.durationQualifier == "UNCERTAIN" },
        activities = rows.map { r -> ReportActivity(r.id, r.revisionId, projects.find { it.id == r.projectId }?.name, r.workDate, r.details(), r.durationSeconds, r.durationQualifier) })
}
fun WorkReport.markdown(): String = buildString {
    appendLine("# Worklog · $start to $end\n")
    appendLine("${activities.size} approved activities. Exact recorded time: ${exactSeconds / 60} minutes. Approximate recorded time: ${approximateSeconds / 60} minutes. Unknown/uncertain duration: $unknownDurationCount activities.")
    appendLine("\nSession elapsed time is separate and is not included in activity totals.\n")
    if (activities.isEmpty()) appendLine("No approved activities in this period.")
    activities.forEach { r ->
        val d = r.data
        appendLine("## ${d.title.ifBlank { "Work activity" }}\n")
        appendLine("${r.date} · ${r.project ?: "Unassigned"} · ${d.workStatus.lowercase()}")
        r.durationSeconds?.let { appendLine("Recorded duration: ${it / 60} minutes (${r.durationQualifier?.lowercase()}).") }
        listOf("Activity" to d.workPerformed, "Output" to d.outputs, "Outcome (${d.outcomeKind.lowercase()})" to d.outcome, "Impact" to d.impact, "Evidence" to d.evidence, "Decisions" to d.decisions, "Blockers" to d.blockers, "Next steps" to d.nextSteps).filter { it.second.isNotBlank() }.forEach { (name, value) -> appendLine("\n**$name:** $value") }
        appendLine("\nSource: activity `${r.id}`, raw revision `${r.revisionId}`.\n")
    }
}
fun WorkReport.json(): String = worklogJson.encodeToString(this)
fun elapsedLabel(ms: Long): String { val s = ms / 1000; return "${s / 3600}:${(s / 60 % 60).toString().padStart(2, '0')}:${(s % 60).toString().padStart(2, '0')}" }

@Serializable data class JournalExport(val formatVersion: Int, val exportedAt: Long, val projects: List<ProjectRow>, val notes: List<RawNoteRow>, val revisions: List<RevisionRow>, val activities: List<ActivityRow>, val extractionRuns: List<ExtractionRow>, val tags: List<TagRow>, val activityTags: List<ActivityTagRow>, val sessions: List<SessionRow>, val intervals: List<SessionIntervalRow>, val sessionActivities: List<SessionActivityRow>, val contexts: List<NoteContextRow> = emptyList(), val noteTags: List<NoteTagRow> = emptyList())
