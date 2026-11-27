package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

@Composable internal fun DetailWindow(title: String, dismiss: () -> Unit, scrollState: androidx.compose.foundation.ScrollState? = null, actions: (@Composable () -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = dismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.widthIn(max = 720.dp).fillMaxWidth().fillMaxHeight(.94f).imePadding(), shape = MaterialTheme.shapes.extraLarge) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Text(title, style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                    WorklogIconAction("Close", "Close", onClick = dismiss)
                }
                Column(Modifier.weight(1f).verticalScroll(scrollState ?: rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
                actions?.invoke()
            }
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ActivityDetail(a: ActivityRow, data: JournalData, close: () -> Unit, edit: () -> Unit, duplicate: () -> Unit, meta: ((ActivityMetaRow) -> ActivityMetaRow) -> Unit, original: () -> Unit, attach: () -> Unit, openFile: (AttachmentRow) -> Unit, removeFile: (AttachmentRow) -> Unit, openLink: (String) -> Unit, localFiles: Boolean = false) {
    val d = a.details(); val m = data.meta(a)
    DetailWindow("Activity", close) {
        QuietCard {
        Text(data.title(a), style = MaterialTheme.typography.titleLarge)
        Text("${a.workDate} · work date", style = MaterialTheme.typography.labelLarge)
        Text("Recorded ${localDate(a.createdAt)} at ${localTimeLabel(a.createdAt)}", style = MaterialTheme.typography.bodySmall)
        Text(listOfNotNull(data.projectName(a.projectId), data.type(a)?.name, d.workStatus.takeIf { it != "UNKNOWN" }?.lowercase()).joinToString(" · "), style = MaterialTheme.typography.bodyMedium)
        DetailMetric("Recorded duration", a.durationSeconds?.let { minutesLabel(it) } ?: "Unknown", a.durationSeconds?.let { if (a.durationQualifier == "EXACT") "Explicitly recorded" else "${a.durationQualifier?.lowercase()} duration" })
        d.durationBasis?.let { Text("Time source: $it", style = MaterialTheme.typography.bodySmall) }
        }
        if (a.stale) Text("Original note was revised. This activity is excluded from Insights until reviewed.", color = MaterialTheme.colorScheme.error)
        FlowRow { WorklogIconAction("Edit activity", "Edit", onClick = edit); OutlinedButton(onClick = { meta { it.copy(pinned = !it.pinned) } }) { Text(if (m.pinned) "Unpin" else "Pin") }; WorklogActionButton(onClick = duplicate) { Text("Duplicate") } }
        if (d.tags.isNotEmpty()) Text(d.tags.joinToString("  ") { "#$it" }, style = MaterialTheme.typography.labelLarge)
        listOf("Work performed" to d.workPerformed, "Outputs / deliverables" to d.outputs, "Outcome (${d.outcomeKind.lowercase()})" to d.outcome, "Impact" to d.impact, "Decisions" to d.decisions).forEach { (label, text) -> QuietCard { Text(label, style = MaterialTheme.typography.labelLarge); Text(text.ifBlank { "None detected" }) } }
        if (d.blockers.isBlank()) Text("Blocker · None detected", style = MaterialTheme.typography.bodySmall)
        if (d.nextSteps.isBlank()) Text("Next steps · None detected", style = MaterialTheme.typography.bodySmall)
        if (d.evidence.isBlank()) Text("Evidence · None detected", style = MaterialTheme.typography.bodySmall)
        if (d.blockers.isNotBlank()) QuietCard { Text("Blocker", style = MaterialTheme.typography.labelLarge); Text(d.blockers); WorklogActionButton(onClick = { meta { it.copy(blockerResolved = !it.blockerResolved) } }) { Text(if (m.blockerResolved) "Resolved · reopen" else "Mark resolved") } }
        if (d.nextSteps.isNotBlank()) QuietCard { Text("Next steps", style = MaterialTheme.typography.labelLarge); Text(d.nextSteps); WorklogActionButton(onClick = { meta { it.copy(nextResolved = !it.nextResolved) } }) { Text(if (m.nextResolved) "Done · reopen" else "Mark followed up") } }
        if (d.evidence.isNotBlank()) QuietCard { Text("Evidence", style = MaterialTheme.typography.labelLarge); Text(d.evidence)
            Regex("https?://[^\\s<>]+").findAll(d.evidence).map { it.value }.distinct().forEach { url -> WorklogActionButton(onClick = { openLink(url) }) { Text("Open link") } }
        }
        if (localFiles) { SectionTitle("Local attachments", "Attach file", attach); Text("Local files, up to 50 MB each.", style = MaterialTheme.typography.bodySmall) }
        data.attachments.filter { it.activityId == a.id || it.noteId == data.revision(a)?.noteId }.forEach { file -> Row { WorklogActionButton(onClick = { openFile(file) }, modifier = Modifier.weight(1f)) { Text(file.name) }; WorklogActionButton(onClick = { removeFile(file) }) { Text("Details") } } }
        QuietCard { SectionTitle("Original note", "Revisions", original); Text(data.revision(a)?.text.orEmpty()); Text(if (a.extractionId == null) "Manually organised" else if (data.preferences["autoSaved:" + a.extractionId] == "true") "Automatically organised · original source preserved" else "Local AI suggestion · reviewed by you", style = MaterialTheme.typography.bodySmall) }
        WorklogActionButton(onClick = { meta { it.copy(archived = !it.archived) } }) { Text(if (m.archived) "Restore activity" else "Archive activity") }
    }
}
@Composable internal fun ReflectionEditor(date: String, period: String, existing: ReflectionRow?, close: () -> Unit, save: (ReflectionRow) -> Unit) {
    var accomplishment by rememberSaveable(date, period) { mutableStateOf(existing?.accomplishment.orEmpty()) }; var learned by rememberSaveable(date, period) { mutableStateOf(existing?.learned.orEmpty()) }; var blocker by rememberSaveable(date, period) { mutableStateOf(existing?.blocker.orEmpty()) }; var next by rememberSaveable(date, period) { mutableStateOf(existing?.followUp.orEmpty()) }
    val guardedClose = rememberEditorDismiss(accomplishment != existing?.accomplishment.orEmpty() || learned != existing?.learned.orEmpty() || blocker != existing?.blocker.orEmpty() || next != existing?.followUp.orEmpty(), dismiss = close)
    DetailWindow(if (period == "WEEK") "Weekly review · $date" else "Daily reflection · $date", guardedClose) {
        Text("Your own context, separate from activities and time totals.", style = MaterialTheme.typography.bodySmall)
        DetailField("Main accomplishment", accomplishment) { accomplishment = it }; DetailField("What I learned", learned) { learned = it }; DetailField("Biggest blocker", blocker) { blocker = it }; DetailField("Follow up", next) { next = it }
        Button(onClick = { save(ReflectionRow(date, period, accomplishment, learned, blocker, next, wallTime())) }) { Text("Save reflection") }
    }
}
@Composable internal fun TemplateEditor(row: TemplateRow?, data: JournalData, close: () -> Unit, save: (TemplateRow) -> Unit) {
    var name by rememberSaveable(row?.id) { mutableStateOf(row?.name.orEmpty()) }; var text by rememberSaveable(row?.id) { mutableStateOf(row?.text.orEmpty()) }; var project by rememberSaveable(row?.id) { mutableStateOf(row?.projectId) }; var type by rememberSaveable(row?.id) { mutableStateOf(row?.workTypeId) }
    val guardedClose = rememberEditorDismiss(name != row?.name.orEmpty() || text != row?.text.orEmpty() || project != row?.projectId || type != row?.workTypeId, dismiss = close)
    DetailWindow(if (row == null) "New template" else "Edit template", guardedClose) {
        DetailField("Name", name) { name = it }; OutlinedTextField(text, { text = it }, label = { Text("Note structure") }, minLines = 5, modifier = Modifier.fillMaxWidth())
        ProjectChoice(data.projects, project, { project = it }); WorkTypeChoice(data.types, type, { type = it })
        Button(onClick = { save(TemplateRow(row?.id ?: newId(), name, text, project, type, row?.pinned ?: false)) }, enabled = name.isNotBlank() && text.isNotBlank()) { Text("Save template") }
    }
}
