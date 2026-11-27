package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NoteDialog(note: RawNoteRow, revision: RevisionRow, history: List<RevisionRow>, activities: List<ActivityRow>, runs: List<ExtractionRow>, projects: List<ProjectRow>, types: List<WorkTypeRow>, context: NoteContextRow?, onContext: (String?, String?) -> Unit, onDismiss: () -> Unit, onEdit: suspend (String) -> Unit, onDelete: () -> Unit, onProcess: () -> Unit, onReview: (String) -> Unit, onActivity: (String) -> Unit, modelReady: Boolean = true, onSetupModel: () -> Unit = {}, reviewProgress: (String) -> ExtractionReviewProgress? = { null }, extra: @Composable ColumnScope.() -> Unit = {}) {
    var editing by rememberSaveable(note.id) { mutableStateOf(false) }
    var text by rememberSaveable(revision.id) { mutableStateOf(revision.text) }
    var saving by remember { mutableStateOf(false) }; var saveError by remember { mutableStateOf<String?>(null) }
    var delete by remember { mutableStateOf(false) }; var showHistory by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dirty = editing && text != revision.text
    val dismiss = rememberEditorDismiss(dirty, saving, onDismiss)
    val cancelEdit = rememberEditorDismiss(dirty, saving) { text = revision.text; editing = false; saveError = null }
    DetailWindow("Saved note", dismiss) {
        Text("${localDate(note.createdAt)} · ${localTimeLabel(note.createdAt)}", style = MaterialTheme.typography.labelLarge)
        if (editing) {
            OutlinedTextField(text, { text = it }, label = { Text("New revision of original note") }, modifier = Modifier.fillMaxWidth(), minLines = 4)
            Text("Previous wording stays in revision history. Related activities will need another review.", style = MaterialTheme.typography.bodySmall)
            saveError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    if (!saving) {
                        saving = true; saveError = null
                        scope.launch {
                            try { onEdit(text); editing = false }
                            catch (e: CancellationException) { throw e }
                            catch (e: Exception) { saveError = if (e is IllegalArgumentException || e is IllegalStateException) e.message ?: "Could not save this revision. Your edits are still here; try again." else "Could not save this revision. Your edits are still here; try again." }
                            finally { saving = false }
                        }
                    }
                }, enabled = !saving && dirty) { Text(if (saving) "Saving…" else "Save new revision") }
                WorklogActionButton(onClick = cancelEdit, enabled = !saving) { Text("Cancel editing") }
            }
        } else {
            QuietCard {
                SectionTitle("Original note")
                Text(revision.text.ifBlank { "Attachment capture · no text added" }, style = MaterialTheme.typography.bodyLarge)
                WorklogIconAction("Edit original note", "Edit") { editing = true }
            }
            QuietCard {
                Text("Work context", style = MaterialTheme.typography.labelLarge)
                ProjectChoice(projects, context?.projectId, { onContext(it, context?.workTypeId) })
                WorkTypeChoice(types, context?.workTypeId, { onContext(context?.projectId, it) })
                Text("Saved with this note. AI suggestions never replace choices you make here.", style = MaterialTheme.typography.bodySmall)
            }
            val processing = runs.any { it.status in listOf("QUEUED", "RUNNING") }
            extra()
            if (activities.isEmpty() && !processing) TypePill("Unorganised")
            if (!modelReady) OutlinedButton(onClick = onSetupModel) { Text("Set up optional AI") }
            else Button(onClick = onProcess, enabled = !processing && revision.text.isNotBlank()) { Text(if (processing) "Organising in background…" else "Organise with local model") }
            if (revision.text.isBlank()) Text("Add text to use AI. Attachments are not inspected automatically.", style = MaterialTheme.typography.bodySmall)
            runs.take(3).forEach { run ->
                when (run.status) {
                    "FAILED", "INTERRUPTED" -> Text("Could not organise · your note is saved", style = MaterialTheme.typography.labelLarge)
                    "NO_SUGGESTIONS" -> Text("Saved · no reliable suggestions", style = MaterialTheme.typography.labelLarge)
                    "RUNNING", "QUEUED" -> Text("Your note is saved. Keep using the app and review suggestions later.", style = MaterialTheme.typography.bodySmall)
                    "READY", "APPROVED", "REVIEWED" -> {
                        val progress = reviewProgress(run.id)
                        if (progress == null) Text("Suggestion details are unavailable. Your original note remains saved.", style = MaterialTheme.typography.bodySmall)
                        else {
                            Text(reviewProgressText(progress), style = MaterialTheme.typography.labelLarge)
                            if (!progress.current) Text("These suggestions refer to a previous revision. Organise the current note instead.", style = MaterialTheme.typography.bodySmall)
                            else if (progress.remaining > 0) WorklogActionButton(onClick = { onReview(run.id) }) { Text(if (progress.saved + progress.skipped > 0) "Continue review" else "Review suggestions") }
                            else if (run.status != "REVIEWED") WorklogActionButton(onClick = { onReview(run.id) }) { Text("Finish review") }
                            else Text(if (progress.saved == 0) "All suggestions skipped · no activities saved" else "Suggestions reviewed", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    else -> Unit
                }
                if (run.status in listOf("FAILED", "INTERRUPTED")) run.error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            }
            activities.forEach { activity -> WorklogActionButton(onClick = { onActivity(activity.id) }) { Text(activity.details().title.ifBlank { "Saved activity" } + if (activity.stale) " · review required" else "") } }
            WorklogActionButton(onClick = { showHistory = !showHistory }) { Text("Revision history (${history.size})") }
            if (showHistory) history.sortedByDescending { it.sequence }.forEach { QuietCard { Text("Revision ${it.sequence}", style = MaterialTheme.typography.labelLarge); Text(it.text) } }
            WorklogActionButton(onClick = { delete = true }) { Text("Delete note and linked activities", color = MaterialTheme.colorScheme.error) }
        }
    }
    if (delete) AlertDialog(onDismissRequest = { delete = false }, title = { Text("Delete this note?") }, text = { Text("This deletes all its revisions and linked activities from this device. This cannot be undone.") }, confirmButton = { WorklogActionButton(onClick = onDelete) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { delete = false }) { Text("Keep") } })
}
