package com.worklog.app.domain.model

import java.time.LocalDate

enum class ProjectStatus { ACTIVE, ARCHIVED }

data class Project(
    val id: String,
    val name: String,
    val description: String?,
    val status: ProjectStatus,
    val createdAt: Long,
    val updatedAt: Long,
)

data class WorkEntry(
    val id: String,
    val projectId: String?,
    val workDate: String,
    val createdAt: Long,
    val updatedAt: Long,
    val rawNote: String,
    val title: String? = null,
    val category: String? = null,
    val durationMinutes: Int? = null,
    val workCompleted: String? = null,
    val outcome: String? = null,
    val blockers: String? = null,
    val nextSteps: String? = null,
    val evidence: String? = null,
)

data class JournalEntry(val entry: WorkEntry, val projectName: String?) {
    val heading: String get() = entry.title ?: entry.rawNote.lineSequence()
        .firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(100)
}

data class EntryFilter(
    val keyword: String = "",
    val projectId: String? = null,
    val unassignedOnly: Boolean = false,
    val fromDate: String? = null,
    val toDate: String? = null,
)

data class EntryDraft(
    val rawNote: String = "",
    val projectId: String? = null,
    val workDate: String = LocalDate.now().toString(),
    val title: String = "",
    val category: String = "",
    val duration: String = "",
    val workCompleted: String = "",
    val outcome: String = "",
    val blockers: String = "",
    val nextSteps: String = "",
    val evidence: String = "",
) {
    companion object {
        fun from(entry: WorkEntry) = EntryDraft(
            rawNote = entry.rawNote, projectId = entry.projectId, workDate = entry.workDate,
            title = entry.title.orEmpty(), category = entry.category.orEmpty(),
            duration = entry.durationMinutes?.toString().orEmpty(),
            workCompleted = entry.workCompleted.orEmpty(), outcome = entry.outcome.orEmpty(),
            blockers = entry.blockers.orEmpty(), nextSteps = entry.nextSteps.orEmpty(),
            evidence = entry.evidence.orEmpty(),
        )
    }
}

data class DaySummary(val entryCount: Int, val durationMinutes: Long)

fun summarizeDay(entries: List<JournalEntry>, date: LocalDate): DaySummary {
    val today = entries.filter { it.entry.workDate == date.toString() }
    return DaySummary(today.size, today.sumOf { it.entry.durationMinutes?.toLong() ?: 0L })
}

fun formatDuration(minutes: Long): String = when {
    minutes < 60 -> "$minutes min"
    minutes % 60 == 0L -> "${minutes / 60}h"
    else -> "${minutes / 60}h ${minutes % 60}m"
}

