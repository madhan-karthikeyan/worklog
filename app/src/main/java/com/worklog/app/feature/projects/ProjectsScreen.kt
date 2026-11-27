package com.worklog.app.feature.projects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.ProjectStatus
import com.worklog.app.ui.EmptyState
import com.worklog.app.ui.ErrorState
import com.worklog.app.ui.LoadState
import com.worklog.app.ui.LoadingState
import com.worklog.app.ui.ScreenHeading

@Composable
fun ProjectsScreen(model: ProjectsViewModel, projects: LoadState<List<Project>>, onRetry: () -> Unit, onProject: (String) -> Unit) {
    LazyColumn(contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
        item {
            ScreenHeading("Projects", "Give related work a place to belong.")
            Button(onClick = { model.open() }) { Text("New project") }
        }
        when {
            projects.loading -> item { LoadingState() }
            projects.error != null -> item { ErrorState(projects.error, onRetry) }
            projects.value.isNullOrEmpty() -> item { EmptyState("No projects yet", "Create a project for a job, responsibility, research topic or anything you work on regularly.") }
            else -> listOf(ProjectStatus.ACTIVE, ProjectStatus.ARCHIVED).forEach { status ->
                val group = projects.value.orEmpty().filter { it.status == status }
                if (group.isNotEmpty()) {
                    item { Text(if (status == ProjectStatus.ACTIVE) "Active" else "Archived",
                        modifier = Modifier.padding(top = 28.dp, bottom = 12.dp), style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary) }
                    items(group, key = { it.id }) { project ->
                        ProjectRow(project, model.busyId != null, onProject, { model.open(project) }, { model.toggleArchive(project) })
                    }
                }
            }
        }
    }
    model.editor?.let { editor -> ProjectEditorDialog(editor, model::update, model::close, model::save) }
}

@Composable
private fun ProjectRow(project: Project, busy: Boolean, onOpen: (String) -> Unit, onEdit: () -> Unit, onArchive: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(project.name, style = MaterialTheme.typography.titleLarge)
        project.description?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            TextButton(onClick = { onOpen(project.id) }) { Text("View entries") }
            TextButton(onClick = onEdit, enabled = !busy) { Text("Edit") }
            TextButton(onClick = onArchive, enabled = !busy) { Text(if (project.status == ProjectStatus.ACTIVE) "Archive" else "Reactivate") }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
}

@Composable
private fun ProjectEditorDialog(editor: ProjectEditor, update: (String, String) -> Unit, onClose: () -> Unit, onSave: () -> Unit) {
    AlertDialog(onDismissRequest = onClose,
        title = { Text(if (editor.id == null) "New project" else "Edit project") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(editor.name, { update(it, editor.description) }, label = { Text("Project name") },
                    enabled = !editor.saving, isError = editor.nameError != null, singleLine = true,
                    supportingText = editor.nameError?.let { error -> { Text(error) } })
                OutlinedTextField(editor.description, { update(editor.name, it) }, label = { Text("Description (optional)") },
                    enabled = !editor.saving, minLines = 3)
                editor.error?.let { ErrorState(it) }
            }
        },
        confirmButton = { TextButton(onClick = onSave, enabled = !editor.saving) { Text(if (editor.saving) "Saving…" else "Save project") } },
        dismissButton = { TextButton(onClick = onClose, enabled = !editor.saving) { Text("Cancel") } })
}

