package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ProjectsScreen(data: JournalData, prefs: Map<String, String>, selected: String?, select: (String?) -> Unit, edit: (ProjectRow?) -> Unit, archive: (ProjectRow) -> Unit, pin: (String, Boolean) -> Unit, delete: (ProjectRow) -> Unit, journal: (JournalFilter) -> Unit, activity: (String) -> Unit, start: (String) -> Unit, attach: (String) -> Unit, openAttachment: (AttachmentRow) -> Unit, localFiles: Boolean = false, workItems: (String?) -> Unit, timeHistory: (String?) -> Unit, note: (String) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }; var status by rememberSaveable { mutableStateOf("Active") }; var sort by rememberSaveable { mutableStateOf("Recent") }; var confirmDelete by remember { mutableStateOf(false) }
    val project = data.projects.find { it.id == selected }
    if (project == null) LazyColumn(modifier = Modifier.testTag("projects-scroll"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(top = 8.dp, bottom = LocalDockClearance.current + 24.dp)) {
        item { SectionTitle("Your workstreams", "New project", { edit(null) }) }
        item { FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { WorklogActionButton(onClick = { workItems(null) }) { Text("Work items") }; WorklogActionButton(onClick = { timeHistory(null) }) { Text("Time entries") } } }
        item { TextField(search, { search = it }, shape = MaterialTheme.shapes.extraLarge, label = { Text("Search projects") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Active", "Archived", "All").forEach { value -> WorklogFilterChip(status == value, { status = value }, label = { Text(value) }) }; Choice("Sort", sort, listOf("Recent", "Name", "Activities")) { sort = it } } }
        val rows = data.projects.filter { (status == "All" || it.status == if (status == "Active") "ACTIVE" else "ARCHIVED") && (search.isBlank() || it.name.contains(search, true) || it.description?.contains(search, true) == true) }
            .sortedWith(compareByDescending<ProjectRow> { prefs["pinProject:${it.id}"] == "true" }.thenBy { if (sort == "Name") it.name.lowercase() else "" }.thenByDescending { p -> if (sort == "Activities") data.activities.count { it.projectId == p.id }.toLong() else data.projectLastWorkedAt(p) })
        if (rows.isEmpty()) item { EmptyMessage("No projects here", "Create a project for a continuing area of work. Notes can stay unassigned too.") }
        items(rows, key = { it.id }) { p ->
            val activities = data.activities.filter { it.projectId == p.id && !data.meta(it).archived }; val pinned = prefs["pinProject:${p.id}"] == "true"
            val accent = p.accent(prefs)
            GlassSurface(onClick = { select(p.id) }, accent = accent, modifier = Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(modifier = Modifier.testTag("project-icon-" + p.id), shape = MaterialTheme.shapes.medium, color = accent.copy(alpha = .17f)) {
                        Icon(remember(p.id, p.icon(prefs)) { navIcon(p.icon(prefs)) }, null, Modifier.padding(9.dp).size(20.dp), tint = accent)
                    }
                    Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f), maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    WorklogIconAction(if (pinned) "Unpin ${p.name}" else "Pin ${p.name}", "Star", selected = pinned) { pin(p.id, !pinned) }
                }
                p.description?.takeIf { it.isNotBlank() }?.let { Text(it, style = MaterialTheme.typography.bodyMedium, maxLines = 2) }
                Text(if (p.status == "ACTIVE") "Active project" else "Archived project", style = MaterialTheme.typography.labelMedium, color = accent)
                val totals = data.workTimeTotals("1970-01-01", today(), project = p.id)
                val recorded = listOfNotNull(
                    totals.timerMs.takeIf { it > 0 }?.let { minutesLabel(it / 1000) + " tracked" },
                    totals.manualExactSeconds.takeIf { it > 0 }?.let { minutesLabel(it) + " manual" },
                    totals.estimatedSeconds.takeIf { it > 0 }?.let { minutesLabel(it) + " estimated" })
                val noteCount = data.contexts.count { it.projectId == p.id }
                Text(countLabel(noteCount, "note") + " · " + countLabel(data.workItems.count { it.projectId == p.id && !it.archived }, "work item"), style = MaterialTheme.typography.bodySmall)
                Text(recorded.joinToString(" · ").ifBlank { "No recorded time" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val latest = data.contexts.filter { it.projectId == p.id }.mapNotNull { c -> data.notes.find { it.id == c.noteId }?.createdAt }.maxOrNull()
                latest?.let { Text("Latest entry · " + localDate(it), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                val pending = data.contexts.count { it.projectId == p.id && data.unorganised().any { n -> n.id == it.noteId } }
                if (pending > 0) Text("$pending notes to organise", style = MaterialTheme.typography.bodySmall)
            } }
        }
    } else {
        var within by rememberSaveable(project.id) { mutableStateOf("") }
        val filter = JournalFilter(search = within, project = project.id); val rows = data.filteredActivities(filter).filter { !it.stale }
        LazyColumn(modifier = Modifier.testTag("projects-scroll"), verticalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(bottom = LocalDockClearance.current + 24.dp)) {
            item { Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Text(project.name, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                WorklogIconAction("All projects", "Projects") { select(null) }
            } }
            item { QuietCard {
                val accent = project.accent(prefs)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(shape = MaterialTheme.shapes.medium, color = accent.copy(alpha = .17f)) {
                        Icon(remember(project.id, project.icon(prefs)) { navIcon(project.icon(prefs)) }, null, Modifier.padding(9.dp).size(20.dp), tint = accent)
                    }
                    Column {
                        Text(project.description?.takeIf { it.isNotBlank() } ?: "Project overview", style = MaterialTheme.typography.bodyMedium)
                        Text("${project.status.lowercase()} · ${rows.size} activities", style = MaterialTheme.typography.labelLarge, color = accent)
                    }
                }
                Text(timeSummary(activityTotals(rows)))
                if (rows.isNotEmpty()) Text("${rows.minOf { it.workDate }} — ${rows.maxOf { it.workDate }}", style = MaterialTheme.typography.bodySmall)
                FlowRow { WorklogIconAction("Edit project", "Edit") { edit(project) }; WorklogIconAction(if (project.status == "ACTIVE") "Archive project" else "Restore project", "Archive") { archive(project) }; if (project.status == "ACTIVE") WorklogIconAction("Continue project work", "Timer") { start(project.id) } }
                WorklogIconAction("Delete empty project", "Delete", destructive = true) { confirmDelete = true }
            } }
            item { QuietCard { SectionTitle("Work items & time", "Open work items", { workItems(project.id) }); WorkTimeSummary(data, "1970-01-01", today(), project = project.id); WorklogActionButton(onClick = { timeHistory(project.id) }) { Text("Time entries") } } }
            item { TextField(within, { within = it }, shape = MaterialTheme.shapes.extraLarge, label = { Text("Search within project") }, modifier = Modifier.fillMaxWidth(), singleLine = true) }
            item { QuietCard { SectionTitle("Work types"); rows.groupBy { data.meta(it).workTypeId }.entries.sortedByDescending { it.value.size }.forEach { (id, entries) -> BreakdownRow(data.types.find { it.id == id }?.name ?: "Unlabelled", entries.size, rows.size) { journal(filter.copy(workType = id ?: "UNLABELLED")) } }; if (rows.isEmpty()) Text("No approved activities yet.") } }
            val highlights = rows.filter { it.details().outputs.isNotBlank() || it.details().outcome.isNotBlank() }
            if (highlights.isNotEmpty()) item { QuietCard { SectionTitle("Outputs & outcomes"); highlights.take(8).forEach { a -> WorklogActionButton(onClick = { activity(a.id) }) { Text(listOf(a.details().outputs, a.details().outcome).filter { it.isNotBlank() }.joinToString("\n")) } } } }
            val followUps = rows.filter { it.details().blockers.isNotBlank() && !data.meta(it).blockerResolved || it.details().nextSteps.isNotBlank() && !data.meta(it).nextResolved }
            if (followUps.isNotEmpty()) item { QuietCard { SectionTitle("Open follow-ups"); followUps.take(10).forEach { a -> WorklogActionButton(onClick = { activity(a.id) }) { Text(listOf(a.details().blockers.takeIf { !data.meta(a).blockerResolved }, a.details().nextSteps.takeIf { !data.meta(a).nextResolved }).filterNotNull().filter { it.isNotBlank() }.joinToString("\n")) } } } }
            item { QuietCard { SectionTitle("Evidence", if (localFiles) "Attach file" else null, { attach(project.id) }); data.attachments.filter { it.projectId == project.id }.forEach { file -> WorklogActionButton(onClick = { openAttachment(file) }) { Text(file.name) } }; rows.filter { it.details().evidence.isNotBlank() }.take(8).forEach { a -> WorklogActionButton(onClick = { activity(a.id) }) { Text(a.details().evidence) } } } }
            item { SectionTitle("Activity history", "View journal", { journal(filter) }) }
            val notes = data.filteredNotes(filter)
            val historyDates = (notes.map { localDate(it.createdAt) } + rows.map { it.workDate }).distinct().sortedDescending()
            if (historyDates.isEmpty()) item { EmptyMessage("No work recorded yet", "Add a note or start a session for this project.") }
            historyDates.forEach { day ->
                item(key = "date-$day") { Text(if (day == today()) "Today" else day, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                items(notes.filter { localDate(it.createdAt) == day }, key = { "raw-${it.id}" }) { n -> NoteCard(n, data) { note(n.id) } }
                items(rows.filter { it.workDate == day }, key = { it.id }) { a -> ActivityCard(a, data) { activity(a.id) } }
            }
        }
        if (confirmDelete) AlertDialog(onDismissRequest = { confirmDelete = false }, title = { Text("Delete this project?") }, text = { Text("Only empty projects can be deleted. Projects with work, notes or sessions must be archived to preserve their history.") }, confirmButton = { WorklogActionButton(onClick = { delete(project); confirmDelete = false }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { confirmDelete = false }) { Text("Cancel") } })
    }
}
