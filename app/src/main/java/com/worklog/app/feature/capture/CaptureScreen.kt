package com.worklog.app.feature.capture

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.worklog.app.domain.model.EntryDraft
import com.worklog.app.domain.model.Project
import com.worklog.app.domain.model.ProjectStatus
import com.worklog.app.ui.ChoiceMenu
import com.worklog.app.ui.EmptyState
import com.worklog.app.ui.ErrorState
import com.worklog.app.ui.LoadingState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CaptureScreen(model: CaptureViewModel, onBack: () -> Unit, onSaved: () -> Unit) {
    val state = model.state
    val projects by model.projects.collectAsStateWithLifecycle()
    var expanded by rememberSaveable { mutableStateOf(model.entryId != null) }
    var discard by rememberSaveable { mutableStateOf(false) }
    val requestBack: () -> Unit = {
        if (!state.saving) { if (model.dirty) discard = true else onBack() }
    }
    BackHandler(onBack = requestBack)
    LaunchedEffect(state.savedId) { if (state.savedId != null) onSaved() }
    LaunchedEffect(state.errors) {
        if (state.errors.date != null || state.errors.duration != null) expanded = true
    }

    Scaffold(topBar = {
        TopAppBar(title = { Text(if (model.entryId == null) "Quick capture" else "Edit entry") },
            navigationIcon = { IconButton(onClick = requestBack, enabled = !state.saving) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            } })
    }) { padding ->
        when {
            state.loading -> Column(Modifier.padding(padding)) { LoadingState() }
            state.missing -> Column(Modifier.padding(padding).padding(24.dp)) {
                if (state.error != null) ErrorState(state.error) { model.loadEntry() }
                else EmptyState("Entry not found", "This entry may have been deleted.", "Go back", onBack)
            }
            else -> LazyColumn(modifier = Modifier.fillMaxSize().padding(padding).imePadding(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)) {
                item {
                    Text(if (model.entryId == null) "What did you work on?" else "Your original note",
                        style = MaterialTheme.typography.headlineSmall)
                    Text(if (model.entryId == null) "A short note is enough. Details can come later."
                        else "Original wording is preserved. You can update the details below.",
                        modifier = Modifier.padding(top = 8.dp), style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                item {
                    OutlinedTextField(value = state.draft.rawNote,
                        onValueChange = { model.update(state.draft.copy(rawNote = it)) },
                        label = { Text("Work note") }, minLines = 5, maxLines = 12,
                        readOnly = model.entryId != null, enabled = !state.saving,
                        isError = state.errors.note != null,
                        supportingText = state.errors.note?.let { error -> { Text(error) } },
                        modifier = Modifier.fillMaxWidth().testTag("work-note"))
                }
                item {
                    TextButton(onClick = { expanded = !expanded }, enabled = !state.saving) {
                        Text(if (expanded) "Hide optional details" else "Add optional details")
                    }
                }
                if (expanded) item {
                    OptionalDetails(state, projects.value.orEmpty(), model::update)
                    if (projects.loading) Text("Loading projects…", style = MaterialTheme.typography.bodySmall)
                    projects.error?.let { ErrorState(it, model::retryProjects) }
                }
                item {
                    state.error?.let { ErrorState(it) }
                    Button(onClick = model::save, enabled = !state.saving, modifier = Modifier.fillMaxWidth()) {
                        Text(if (state.saving) "Saving…" else if (model.entryId == null) "Save entry" else "Save changes")
                    }
                }
            }
        }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Discard changes?") },
        text = { Text("Your unsaved changes will be lost.") },
        confirmButton = { TextButton(onClick = { discard = false; onBack() }) { Text("Discard") } },
        dismissButton = { TextButton(onClick = { discard = false }) { Text("Keep editing") } })
}

@Composable
private fun OptionalDetails(state: CaptureState, projects: List<Project>, update: (EntryDraft) -> Unit) {
    val draft = state.draft
    val available = projects.filter { it.status == ProjectStatus.ACTIVE || it.id == draft.projectId }
    val choices = listOf("" to "Unassigned") + available.map {
        it.id to (it.name + if (it.status == ProjectStatus.ARCHIVED) " (archived)" else "")
    }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ChoiceMenu("Project", draft.projectId.orEmpty(), choices,
            { update(draft.copy(projectId = it.ifBlank { null })) }, enabled = !state.saving)
        DetailField("Title", draft.title, { update(draft.copy(title = it)) }, !state.saving, singleLine = true)
        ChoiceMenu("Category", draft.category,
            listOf("" to "None") + listOf("Development", "Research", "Analysis", "Meeting", "Documentation", "Learning", "Administration").map { it to it },
            { update(draft.copy(category = it)) }, enabled = !state.saving)
        DetailField("Work date · YYYY-MM-DD", draft.workDate, { update(draft.copy(workDate = it)) }, !state.saving,
            singleLine = true, error = state.errors.date)
        DetailField("Duration in minutes", draft.duration, { update(draft.copy(duration = it)) }, !state.saving,
            singleLine = true, error = state.errors.duration, number = true)
        DetailField("Work completed", draft.workCompleted, { update(draft.copy(workCompleted = it)) }, !state.saving)
        DetailField("Outcome", draft.outcome, { update(draft.copy(outcome = it)) }, !state.saving,
            hint = "What changed? Leave blank if unknown.")
        DetailField("Blockers", draft.blockers, { update(draft.copy(blockers = it)) }, !state.saving)
        DetailField("Next steps", draft.nextSteps, { update(draft.copy(nextSteps = it)) }, !state.saving)
        DetailField("Evidence or reference", draft.evidence, { update(draft.copy(evidence = it)) }, !state.saving,
            hint = "URL, commit, PR, document path or another reference")
    }
}

@Composable
private fun DetailField(label: String, value: String, onValueChange: (String) -> Unit, enabled: Boolean,
    singleLine: Boolean = false, error: String? = null, hint: String? = null, number: Boolean = false) {
    OutlinedTextField(value = value, onValueChange = onValueChange, label = { Text(label) },
        modifier = Modifier.fillMaxWidth(), enabled = enabled, singleLine = singleLine,
        minLines = if (singleLine) 1 else 2, isError = error != null,
        keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text),
        supportingText = (error ?: hint)?.let { text -> { Text(text) } })
}

