package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ManualTimeEditor(old: ManualTimeRow?, data: JournalData, initialProject: String?, initialItem: String?, close: () -> Unit, save: (String?, String?, String?, String, String, String, String) -> Unit, remove: (() -> Unit)?) {
    var project by rememberSaveable { mutableStateOf(old?.projectId ?: initialProject) }; var item by rememberSaveable { mutableStateOf(old?.workItemId ?: initialItem) }; var type by rememberSaveable { mutableStateOf(old?.workTypeId) }
    var date by rememberSaveable { mutableStateOf(old?.workDate ?: today()) }; var minutes by rememberSaveable { mutableStateOf(old?.durationSeconds?.div(60)?.toString().orEmpty()) }
    var estimated by rememberSaveable { mutableStateOf(old?.source == "USER_ESTIMATE") }; var note by rememberSaveable { mutableStateOf(old?.note.orEmpty()) }; var deleting by remember { mutableStateOf(false) }; var history by remember { mutableStateOf(false) }
    val initialDate = rememberSaveable { old?.workDate ?: today() }
    val guardedClose = rememberEditorDismiss(project != (old?.projectId ?: initialProject) || item != (old?.workItemId ?: initialItem) || type != old?.workTypeId || date != initialDate || minutes != old?.durationSeconds?.div(60)?.toString().orEmpty() || estimated != (old?.source == "USER_ESTIMATE") || note != old?.note.orEmpty(), dismiss = close)
    DetailWindow(if (old == null) "Add time" else "Edit time entry", guardedClose) {
        Text("Forgot the timer? Record time you actually spent. Estimates stay separate from exact and timer-tracked time.", style = MaterialTheme.typography.bodySmall)
        ProjectChoice(data.projects, project, { project = it; item = null })
        WorkItemChoice(data.workItems, item, project, { item = it })
        WorkTypeChoice(data.types, type, { type = it })
        DetailField("Work date YYYY-MM-DD", date) { date = it }
        DetailField("Duration in minutes", minutes) { minutes = it }
        if (minutes.isNotBlank() && (minutes.toLongOrNull() ?: 0) <= 0) Text("Use positive whole minutes.", color = MaterialTheme.colorScheme.error)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { WorklogFilterChip(!estimated, { estimated = false }, label = { Text("Exact duration") }); WorklogFilterChip(estimated, { estimated = true }, label = { Text("User estimate") }) }
        DetailField("Time note (optional)", note) { note = it }
        Button(onClick = { save(project, item, type, date, minutes, if (estimated) "USER_ESTIMATE" else "MANUAL_EXACT", note) }, enabled = validDate(date) && date <= today() && (minutes.toLongOrNull() ?: 0) > 0) { Text("Save time") }
        if (old != null) {
            WorklogActionButton(onClick = { history = !history }) { Text("Time edit history") }
            if (history) data.timeEdits.filter { it.timeId == old.id }.forEach { e ->
                val row = worklogJson.decodeFromString<ManualTimeRow>(e.afterJson)
                Text("${localDate(e.createdAt)} · ${localTimeLabel(e.createdAt)} · ${if (row.deleted) "Removed" else if (e.beforeJson == null) "Created" else "Edited"}: ${row.workDate}, ${minutesLabel(row.durationSeconds)}, ${if (row.source == "USER_ESTIMATE") "estimated" else "manual exact"}", style = MaterialTheme.typography.bodySmall)
            }
            if (remove != null) WorklogActionButton(onClick = { deleting = true }) { Text("Remove time entry", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Remove this time entry?") }, text = { Text("It will stop contributing to totals. Its edit history is retained; notes and timer sessions are unchanged.") }, confirmButton = { WorklogActionButton(onClick = { remove?.invoke() }) { Text("Remove", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { deleting = false }) { Text("Cancel") } })
}

@Composable internal fun TimeHistory(data: JournalData, close: () -> Unit, edit: (String) -> Unit, add: () -> Unit, openSession: (String) -> Unit, scope: TimeBrowseScope, changeScope: (TimeBrowseScope) -> Unit, scrollState: androidx.compose.foundation.ScrollState) {
    val project = scope.project; val item = scope.item; val start = scope.start(); val end = scope.end(); val valid = scope.valid()
    DetailWindow("Time entries", close, scrollState) {
        Button(onClick = add) { Text("Add time") }
        ProjectChoice(data.projects, project, { changeScope(scope.copy(project = it, item = null)) }, true)
        WorkItemChoice(data.workItems, item, project, { changeScope(scope.copy(item = it)) }, true)
        Choice("Range", scope.range, listOf("Today", "This week", "This month", "All time", "Custom")) { changeScope(scope.copy(range = it)) }
        if (scope.range == "Custom") { DetailField("From YYYY-MM-DD", scope.from) { changeScope(scope.copy(from = it)) }; DetailField("To YYYY-MM-DD", scope.to) { changeScope(scope.copy(to = it)) } }
        if (valid) WorkTimeSummary(data, start, end, project, item) else Text("Enter a valid date range.", color = MaterialTheme.colorScheme.error)
        Text("$start — $end · timer, manual exact and estimates are separate. Durations in activity descriptions are not added here.", style = MaterialTheme.typography.bodySmall)
        val manual = data.manualTimes.filter { !it.deleted && valid && it.workDate in start..end && projectMatches(project, it.projectId) && projectMatches(item, it.workItemId) }
        val sessions = data.sessions.filter { s -> valid && projectMatches(project, s.projectId) && projectMatches(item, s.workItemId) && (localDate(s.startedAt) in start..end || sessionTimeInRange(data.intervals.filter { it.sessionId == s.id }, start, end) > 0) }
        if (manual.isEmpty() && sessions.isEmpty()) EmptyMessage("No time entries here", "Start a session or add time you forgot to record. Notes can have unknown time.")
        SectionTitle("Manual & estimated")
        if (manual.size > 100) Text("Showing the latest 100 manual entries. Narrow the date range for older work.", style = MaterialTheme.typography.bodySmall)
        manual.take(100).forEach { t -> GlassSurface(onClick = { edit(t.id) }, modifier = Modifier.fillMaxWidth().testTag("manual-time-${t.id}")) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("${t.workDate} · ${minutesLabel(t.durationSeconds)} · ${if (t.source == "USER_ESTIMATE") "estimated" else "manual exact"}")
            Text(listOfNotNull(data.projectName(t.projectId), data.workItemName(t.workItemId)).joinToString(" · "), style = MaterialTheme.typography.labelMedium)
            if (t.note.isNotBlank()) Text(t.note, style = MaterialTheme.typography.bodySmall)
        } } }
        SectionTitle("Timer sessions")
        if (sessions.size > 100) Text("Showing the latest 100 sessions. Narrow the date range for older work.", style = MaterialTheme.typography.bodySmall)
        sessions.take(100).forEach { s -> GlassSurface(onClick = { openSession(s.id) }, modifier = Modifier.fillMaxWidth().testTag("time-session-${s.id}")) { Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val review = data.sessionReviews.latestReview(s.id)
            Text("${localDate(s.startedAt)} · ${localTimeLabel(s.startedAt)} · ${s.state.lowercase()}", style = MaterialTheme.typography.labelLarge)
            Text(listOfNotNull(data.projectName(s.projectId), data.workItemName(s.workItemId)).joinToString(" · "))
            if (review?.excluded == true) Text("Excluded from totals", style = MaterialTheme.typography.bodySmall)
            else Text("${elapsedLabel(sessionTimeInRange(reviewedIntervals(s, data.intervals, review), start, end))} in this range · timer-tracked${if (review?.cutoffAt != null) " · corrected" else ""}", style = MaterialTheme.typography.bodySmall)
            if (review?.summary?.isNotBlank() == true) Text(review.summary, style = MaterialTheme.typography.bodySmall)
            if (s.recoveryRequired) Text("Interrupted · unknown time excluded", style = MaterialTheme.typography.bodySmall)
        } } }
    }
}

@Composable internal fun SwitchSessionDialog(session: SessionRow, data: JournalData, initialProject: String?, initialWorkItem: String? = null, close: () -> Unit, switch: (String?, String?, String?) -> Unit) {
    var project by rememberSaveable(session.id, initialProject) { mutableStateOf(initialProject) }; var item by rememberSaveable(session.id, initialWorkItem) { mutableStateOf(initialWorkItem) }; var type by rememberSaveable(session.id) { mutableStateOf(session.workTypeId) }
    AlertDialog(onDismissRequest = close, title = { Text("Switch work session") }, text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ProjectChoice(data.projects, project, { project = it; item = null }); WorkItemChoice(data.workItems, item, project, { item = it }); WorkTypeChoice(data.types, type, { type = it }, label = "Working on")
    } }, confirmButton = { WorklogActionButton(onClick = { switch(project, item, type) }, enabled = project != session.projectId || item != session.workItemId || type != session.workTypeId) { Text("Stop & switch") } }, dismissButton = { WorklogActionButton(onClick = close) { Text("Keep current") } })
}
