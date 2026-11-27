package com.worklog.app.feature.journal

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.ProjectStatus
import com.worklog.app.ui.ChoiceMenu
import com.worklog.app.ui.EmptyState
import com.worklog.app.ui.EntryRow
import com.worklog.app.ui.ErrorState
import com.worklog.app.ui.LoadingState
import com.worklog.app.ui.ScreenHeading
import com.worklog.app.ui.displayDate

@Composable
fun JournalScreen(model: JournalViewModel, projects: List<Project>, onEntry: (String) -> Unit, onCapture: () -> Unit) {
    val filters by model.filters.collectAsStateWithLifecycle()
    val entries by model.entries.collectAsStateWithLifecycle()
    var datesExpanded by rememberSaveable { mutableStateOf(false) }
    val filtered = filters.search.isNotBlank() || filters.project != ALL_PROJECTS || filters.from.isNotBlank() || filters.to.isNotBlank()
    val projectOptions = listOf(ALL_PROJECTS to "All projects", UNASSIGNED_PROJECT to "Unassigned") + projects.map {
        it.id to (it.name + if (it.status == ProjectStatus.ARCHIVED) " (archived)" else "")
    }

    LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 100.dp)) {
        item { ScreenHeading("Journal", "A history you can return to.") }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = filters.search, onValueChange = model::search, label = { Text("Search work entries") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                ChoiceMenu("Project", filters.project, projectOptions, model::project)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    TextButton(onClick = { datesExpanded = !datesExpanded }) {
                        Text(if (datesExpanded) "Hide date filters" else if (filters.from.isNotBlank() || filters.to.isNotBlank()) "Edit date range" else "Filter by date")
                    }
                    if (filtered) TextButton(onClick = model::clear) { Text("Clear filters") }
                }
                if (datesExpanded) {
                    OutlinedTextField(value = filters.from, onValueChange = model::from, label = { Text("From · YYYY-MM-DD") },
                        singleLine = true, isError = filters.dateError != null, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = filters.to, onValueChange = model::to, label = { Text("Through · YYYY-MM-DD") },
                        singleLine = true, isError = filters.dateError != null, modifier = Modifier.fillMaxWidth())
                }
                filters.dateError?.let { ErrorState(it) }
            }
        }
        when {
            filters.dateError != null -> Unit
            entries.loading -> item { LoadingState() }
            entries.error != null -> item { ErrorState(entries.error!!, model::retry) }
            entries.value.isNullOrEmpty() -> item {
                if (filtered) EmptyState("No matching entries", "Try another keyword, project or date range.", "Clear filters", model::clear)
                else EmptyState("Your journal is ready", "Capture a short work note to start your history.", "Quick capture", onCapture)
            }
            else -> entries.value.orEmpty().groupBy { it.entry.workDate }.forEach { (date, records) ->
                item(key = "date-$date") {
                    Text(displayDate(date), modifier = Modifier.padding(top = 24.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                }
                items(records, key = { it.entry.id }) { record -> EntryRow(record, { onEntry(record.entry.id) }, showDate = false) }
            }
        }
    }
}
