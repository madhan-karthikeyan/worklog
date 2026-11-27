package com.worklog.app.feature.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worklog.app.domain.model.ProjectStatus
import com.worklog.app.domain.model.formatDuration
import com.worklog.app.domain.model.summarizeDay
import com.worklog.app.ui.EmptyState
import com.worklog.app.ui.EntryRow
import com.worklog.app.ui.ErrorState
import com.worklog.app.ui.LoadingState
import com.worklog.app.ui.ScreenHeading
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(model: HomeViewModel, onCapture: () -> Unit, onEntry: (String) -> Unit,
    onJournal: () -> Unit, onProjects: () -> Unit, onProject: (String) -> Unit) {
    val entries by model.entries.collectAsStateWithLifecycle()
    val projects by model.projects.collectAsStateWithLifecycle()
    val today by model.today.collectAsStateWithLifecycle()
    val allEntries = entries.value.orEmpty()
    val active = projects.value.orEmpty().filter { it.status == ProjectStatus.ACTIVE }
    val summary = summarizeDay(allEntries, today)

    LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 100.dp)) {
        item { ScreenHeading("Worklog", today.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))) }
        item {
            if (!entries.loading && entries.error == null) Surface(
                color = MaterialTheme.colorScheme.primaryContainer, shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            ) {
                Row(Modifier.padding(20.dp), horizontalArrangement = Arrangement.spacedBy(36.dp)) {
                    SummaryValue(summary.entryCount.toString(), "Entries today")
                    SummaryValue(formatDuration(summary.durationMinutes), "Time recorded today")
                }
            }
        }
        item { SectionHeader("Recent work", "View journal", onJournal) }
        when {
            entries.loading -> item { LoadingState() }
            entries.error != null -> item { ErrorState(entries.error!!, model::retry) }
            allEntries.isEmpty() -> item {
                EmptyState("A clear record starts here", "Write a short note about what you worked on. Add details whenever you need them.",
                    "Capture your first entry", onCapture)
            }
            else -> items(allEntries.take(5), key = { it.entry.id }) { item -> EntryRow(item, { onEntry(item.entry.id) }) }
        }
        item { Spacer(Modifier.height(24.dp)); SectionHeader("Active projects", "Manage", onProjects) }
        when {
            projects.loading -> item { LoadingState() }
            projects.error != null -> item { ErrorState(projects.error!!, model::retry) }
            active.isEmpty() -> item { EmptyState("Organise when you're ready", "Projects are optional. Your unassigned entries are always kept in the journal.", "Create a project", onProjects) }
            else -> items(active.take(5), key = { "project-${it.id}" }) { project ->
                TextButton(onClick = { onProject(project.id) }, contentPadding = PaddingValues(vertical = 12.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text(project.name, style = MaterialTheme.typography.titleMedium)
                        project.description?.let { Text(it, maxLines = 2, style = MaterialTheme.typography.bodyMedium) }
                    }
                    Text("Open", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun SummaryValue(value: String, label: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.SemiBold)
        Text(label, style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun SectionHeader(title: String, action: String, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.titleLarge)
        TextButton(onClick = onClick) { Text(action) }
    }
}

