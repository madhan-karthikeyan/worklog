package com.worklog.app.feature.journal

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worklog.app.domain.model.formatDuration
import com.worklog.app.ui.EmptyState
import com.worklog.app.ui.ErrorState
import com.worklog.app.ui.LoadingState
import com.worklog.app.ui.RecordSection
import com.worklog.app.ui.displayDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EntryDetailScreen(model: EntryDetailViewModel, onBack: () -> Unit, onEdit: (String) -> Unit, onDeleted: () -> Unit) {
    val state by model.entry.collectAsStateWithLifecycle()
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val record = state.value
    LaunchedEffect(model.deleted) { if (model.deleted) onDeleted() }
    Scaffold(topBar = {
        TopAppBar(title = { Text("Work entry") }, navigationIcon = {
            IconButton(onClick = onBack, enabled = !model.deleting) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back") }
        }, actions = {
            if (record != null) {
                IconButton(onClick = { onEdit(record.entry.id) }, enabled = !model.deleting) { Icon(Icons.Default.Edit, "Edit entry") }
                IconButton(onClick = { confirmDelete = true }, enabled = !model.deleting) { Icon(Icons.Default.Delete, "Delete entry") }
            }
        })
    }) { padding ->
        when {
            state.loading -> Column(Modifier.padding(padding)) { LoadingState() }
            state.error != null -> Column(Modifier.padding(padding).padding(24.dp)) { ErrorState(state.error!!, model::retry) }
            record == null -> Column(Modifier.padding(padding).padding(24.dp)) {
                if (!model.deleted) EmptyState("Entry not found", "This entry may have been deleted.", "Go back", onBack)
            }
            else -> {
                val entry = record.entry
                LazyColumn(Modifier.padding(padding), contentPadding = PaddingValues(24.dp)) {
                    item {
                        Text(record.heading, style = MaterialTheme.typography.headlineMedium)
                        model.error?.let { ErrorState(it) }
                        Text(listOfNotNull(displayDate(entry.workDate), record.projectName,
                            entry.durationMinutes?.let { formatDuration(it.toLong()) }, entry.category).joinToString(" · "),
                            modifier = Modifier.padding(vertical = 12.dp), style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary)
                    }
                    item { RecordSection("Original work note", entry.rawNote) }
                    item { RecordSection("Work completed", entry.workCompleted) }
                    item { RecordSection("Outcome", entry.outcome) }
                    item { RecordSection("Blockers", entry.blockers) }
                    item { RecordSection("Next steps", entry.nextSteps) }
                    item { RecordSection("Evidence or reference", entry.evidence) }
                    item {
                        val formatter = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm").withZone(ZoneId.systemDefault())
                        Text("Recorded ${formatter.format(Instant.ofEpochMilli(entry.createdAt))}\nUpdated ${formatter.format(Instant.ofEpochMilli(entry.updatedAt))}",
                            modifier = Modifier.padding(top = 24.dp), style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
    if (confirmDelete) AlertDialog(onDismissRequest = { if (!model.deleting) confirmDelete = false },
        title = { Text("Delete this entry?") }, text = { Text("This permanently removes the entry from this device.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; model.delete() }, enabled = !model.deleting) { Text("Delete") } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }, enabled = !model.deleting) { Text("Cancel") } })
}

