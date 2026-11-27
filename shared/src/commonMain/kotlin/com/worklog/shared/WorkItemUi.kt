package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable internal fun WorkItemChoice(items: List<WorkItemRow>, selected: String?, project: String?, choose: (String?) -> Unit, all: Boolean = false, create: (() -> Unit)? = null) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        WorklogActionButton(onClick = { expanded = true }, modifier = Modifier.fillMaxWidth()) { Text(items.find { it.id == selected }?.title ?: if (all && selected == "UNASSIGNED") "No work item" else if (all) "All work items" else "Work item", maxLines = 1, overflow = TextOverflow.Ellipsis) }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(if (all) "All work items" else "No work item") }, onClick = { choose(null); expanded = false })
            if (all) DropdownMenuItem(text = { Text("No work item") }, onClick = { choose("UNASSIGNED"); expanded = false })
            items.filter { (all || !it.archived || it.id == selected) && (project == null && all || projectMatches(project ?: "UNASSIGNED", it.projectId)) }.forEach { item ->
                DropdownMenuItem(text = { Text(item.title + if (item.archived) " · archived" else "") }, onClick = { choose(item.id); expanded = false })
            }
            create?.let { DropdownMenuItem(text = { Text("New work item…") }, onClick = { expanded = false; it() }) }
        }
    }
}

@Composable internal fun WorkTimeSummary(t: WorkTimeTotals) {
    if (t.timerMs == 0L && t.manualExactSeconds == 0L && t.estimatedSeconds == 0L) Text("No time entries recorded", style = MaterialTheme.typography.bodySmall)
    if (t.timerMs > 0) Text("Timer-tracked: ${elapsedLabel(t.timerMs)}", style = MaterialTheme.typography.bodyMedium)
    if (t.manualExactSeconds > 0) Text("Manual exact: ${minutesLabel(t.manualExactSeconds)}", style = MaterialTheme.typography.bodyMedium)
    if (t.estimatedSeconds > 0) Text("User-estimated: ${minutesLabel(t.estimatedSeconds)}", style = MaterialTheme.typography.bodyMedium)
}

@Composable internal fun WorkTimeSummary(data: JournalData, from: String, to: String, project: String? = null, workItem: String? = null, workType: String? = null) {
    val running = data.sessions.any { it.state == "ACTIVE" && projectMatches(project, it.projectId) && projectMatches(workItem, it.workItemId) && projectMatches(if (workType == "UNLABELLED") "UNASSIGNED" else workType, it.workTypeId) }
    var clock by remember { mutableLongStateOf(monotonicTime()) }
    LaunchedEffect(running) { if (running) while (true) { clock = monotonicTime(); kotlinx.coroutines.delay(1000) } }
    WorkTimeSummary(data.workTimeTotals(from, to, project, workItem, workType, clock))
}

@Composable internal fun WorkItemBrowser(data: JournalData, initialProject: String?, close: () -> Unit, open: (String) -> Unit, create: (String?) -> Unit) {
    var project by rememberSaveable { mutableStateOf(initialProject) }; var search by rememberSaveable { mutableStateOf("") }; var status by rememberSaveable { mutableStateOf("Open") }
    DetailWindow("Work items", close) {
        Text("Keep notes and time together across days. Projects group work; work types describe its kind.", style = MaterialTheme.typography.bodySmall)
        SectionTitle("Manage work", "New work item", { create(project?.takeUnless { it == "UNASSIGNED" }) })
        ProjectChoice(data.projects, project, { project = it }, true)
        DetailField("Search work items", search) { search = it }
        Choice("Show", status, listOf("Open", "Done", "Archived", "All")) { status = it }
        val items = data.workItems.filter { item -> projectMatches(project, item.projectId) && (search.isBlank() || item.title.contains(search, true) || item.description.contains(search, true)) && when(status) { "Archived" -> item.archived; "Done" -> !item.archived && item.status == "DONE"; "Open" -> !item.archived && item.status != "DONE"; else -> true } }
        if (items.isEmpty()) EmptyMessage("No work items here", "Create a specific piece of work, or keep logging notes without one.")
        if (items.size > 200) Text("Showing the first 200 work items. Search or filter to find other items.", style = MaterialTheme.typography.bodySmall)
        items.take(200).forEach { item -> GlassSurface(onClick = { open(item.id) }, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(item.title, style = MaterialTheme.typography.titleSmall)
            Text(listOfNotNull(data.projectName(item.projectId), workItemStatusLabel(item.status), if (item.archived) "Archived" else null, if (item.pinned) "Pinned" else null).joinToString(" · "), style = MaterialTheme.typography.labelMedium)
            Text("${data.contexts.count { it.workItemId == item.id }} notes", style = MaterialTheme.typography.bodySmall)
            WorkTimeSummary(data, "1970-01-01", today(), workItem = item.id)
        } } }
    }
}

@Composable internal fun WorkItemEditor(item: WorkItemRow?, projects: List<ProjectRow>, initialProject: String?, close: () -> Unit, save: (String?, String, String, String, String?, String) -> Unit) {
    var project by rememberSaveable { mutableStateOf(item?.projectId ?: initialProject) }; var title by rememberSaveable { mutableStateOf(item?.title.orEmpty()) }; var description by rememberSaveable { mutableStateOf(item?.description.orEmpty()) }
    var status by rememberSaveable { mutableStateOf(item?.status ?: "NOT_STARTED") }; var due by rememberSaveable { mutableStateOf(item?.dueDate.orEmpty()) }; var next by rememberSaveable { mutableStateOf(item?.nextStep.orEmpty()) }
    val guardedClose = rememberEditorDismiss(project != (item?.projectId ?: initialProject) || title != item?.title.orEmpty() || description != item?.description.orEmpty() || status != (item?.status ?: "NOT_STARTED") || due != item?.dueDate.orEmpty() || next != item?.nextStep.orEmpty(), dismiss = close)
    DetailWindow(if (item == null) "New work item" else "Edit work item", guardedClose) {
        DetailField("Work item title", title) { title = it }
        ProjectChoice(projects, project, { project = it })
        DetailField("Description (optional)", description) { description = it }
        Choice("Status", workItemStatusLabel(status), workItemStatuses.map(::workItemStatusLabel)) { label -> status = workItemStatuses.first { workItemStatusLabel(it) == label } }
        DetailField("Due date YYYY-MM-DD (optional)", due) { due = it }
        DetailField("Next step (optional)", next) { next = it }
        if (due.isNotBlank() && !validDate(due)) Text("Use a valid date: YYYY-MM-DD.", color = MaterialTheme.colorScheme.error)
        if (title.length > 160) Text("Keep the title within 160 characters.", color = MaterialTheme.colorScheme.error)
        Button(onClick = { save(project, title, description, status, due.takeIf { it.isNotBlank() }, next) }, enabled = title.isNotBlank() && title.length <= 160 && (due.isBlank() || validDate(due))) { Text("Save work item") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun WorkItemDetail(item: WorkItemRow, data: JournalData, close: () -> Unit, edit: () -> Unit, pin: () -> Unit, archive: () -> Unit, delete: () -> Unit, capture: () -> Unit, start: () -> Unit, addTime: () -> Unit, openNote: (String) -> Unit, openTime: (String) -> Unit, openFile: (String) -> Unit, journal: () -> Unit, openSession: (String) -> Unit = {}, scrollState: androidx.compose.foundation.ScrollState? = null) {
    var confirm by remember { mutableStateOf<String?>(null) }
    val notes = data.notes.filter { n -> data.contexts.any { it.noteId == n.id && it.workItemId == item.id } }
    val sessions = data.sessions.filter { it.workItemId == item.id }; val manual = data.manualTimes.filter { it.workItemId == item.id && !it.deleted }
    val activities = data.activities.filter { data.workItemId(it) == item.id && !it.stale }
    DetailWindow(item.title, close, scrollState) {
        QuietCard {
            TypePill(workItemStatusLabel(item.status))
            data.projectName(item.projectId)?.let { Text(it, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            if (item.description.isNotBlank()) Text(item.description)
            item.dueDate?.let { Text("Due $it", style = MaterialTheme.typography.bodySmall) }
            if (item.nextStep.isNotBlank()) { HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant); Text("Next step", style = MaterialTheme.typography.labelMedium); Text(item.nextStep) }
            if (item.archived) TypePill("Archived")
        }
        FlowRow { WorklogIconAction("Edit work item", "Edit", onClick = edit); WorklogActionButton(onClick = pin) { Text(if (item.pinned) "Unpin" else "Pin") }; WorklogActionButton(onClick = { confirm = "archive" }) { Text(if (item.archived) "Restore" else "Archive") } }
        QuietCard { SectionTitle("Time history"); WorkTimeSummary(data, "1970-01-01", today(), workItem = item.id); Text("All time · paused gaps excluded. Note durations are kept separately and are not added here.", style = MaterialTheme.typography.bodySmall) }
        if (!item.archived) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = capture) { Text("Add note") }; OutlinedButton(onClick = addTime) { Text("Add time") } }
            val current = data.sessions.firstOrNull { it.state != "ENDED" }
            Button(onClick = start, enabled = item.status != "DONE" && current?.workItemId != item.id) { Text(if (current == null) "Start timer" else "Switch timer here") }
            if (item.status == "DONE") Text("Reopen the work item to start another timer. Its history is preserved.", style = MaterialTheme.typography.bodySmall)
        }
        SectionTitle("Notes & evidence", "View journal", journal)
        if (notes.isEmpty()) Text("No notes yet. A work item can accumulate notes and time across days.", style = MaterialTheme.typography.bodySmall)
        notes.take(50).forEach { n -> NoteCard(n, data) { openNote(n.id) } }
        val files = data.attachments.filter { f -> f.noteId in notes.map { it.id } || f.activityId in activities.map { it.id } }
        files.forEach { f -> WorklogActionButton(onClick = { openFile(f.id) }) { Text(f.name) } }
        activities.filter { it.details().outputs.isNotBlank() || it.details().outcome.isNotBlank() || it.details().blockers.isNotBlank() }.take(12).forEach { a -> QuietCard {
            val d = a.details(); if (d.outputs.isNotBlank()) Text("Output: ${d.outputs}"); if (d.outcome.isNotBlank()) Text("Outcome: ${d.outcome}"); if (d.blockers.isNotBlank() && !data.meta(a).blockerResolved) Text("Blocker: ${d.blockers}"); if (d.nextSteps.isNotBlank() && !data.meta(a).nextResolved) Text("Next: ${d.nextSteps}")
        } }
        SectionTitle("Sessions")
        if (sessions.isEmpty()) Text("No timer sessions yet.", style = MaterialTheme.typography.bodySmall)
        sessions.take(50).forEach { s -> WorklogActionButton(onClick = { openSession(s.id) }) {
            val review = data.sessionReviews.latestReview(s.id)
            Text("${localDate(s.startedAt)} · ${localTimeLabel(s.startedAt)} · ${s.state.lowercase()} · ${if (review?.excluded == true) "excluded" else if (s.state == "ACTIVE") "timer running" else elapsedLabel(sessionTimeInRange(reviewedIntervals(s, data.intervals, review), localDate(s.startedAt), localDate(s.endedAt ?: wallTime())))}", style = MaterialTheme.typography.bodySmall)
        } }
        SectionTitle("Manual time")
        manual.take(50).forEach { t -> WorklogActionButton(onClick = { openTime(t.id) }) { Text("${t.workDate} · ${minutesLabel(t.durationSeconds)} · ${if (t.source == "USER_ESTIMATE") "estimated" else "manual exact"}") } }
        WorklogIconAction("Delete empty work item", "Delete", destructive = true) { confirm = "delete" }
    }
    confirm?.let { action -> AlertDialog(onDismissRequest = { confirm = null }, title = { Text(if (action == "delete") "Delete this work item?" else if (item.archived) "Restore this work item?" else "Archive this work item?") }, text = { Text(if (action == "delete") "Only work items without notes, drafts, sessions or time history can be deleted. Archive other items to preserve history." else "All notes, time entries and evidence are preserved.") }, confirmButton = { WorklogActionButton(onClick = { confirm = null; if (action == "delete") delete() else archive() }) { Text(if (action == "delete") "Delete" else if (item.archived) "Restore" else "Archive", color = if (action == "delete") MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) } }, dismissButton = { WorklogActionButton(onClick = { confirm = null }) { Text("Cancel") } }) }
}
