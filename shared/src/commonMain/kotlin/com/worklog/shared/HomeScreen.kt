package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun HomeScreen(repository: Repository, data: JournalData, raw: String, write: (String) -> Unit, busy: Boolean, loading: Boolean, save: () -> Unit, focus: FocusRequester, note: (String) -> Unit, activity: (String) -> Unit, journal: (JournalFilter) -> Unit, template: (TemplateRow) -> Unit, manageTemplates: () -> Unit, draft: CaptureDraftRow?, draftFiles: List<AttachmentRow>, attach: (String) -> Unit, file: (String) -> Unit, remove: (String) -> Unit, selectedTagIds: Set<String>, toggleTag: (String) -> Unit, captureSession: SessionRow?, openItem: (String) -> Unit, addTime: () -> Unit, timeHistory: () -> Unit, savedMessage: String?, openSaved: () -> Unit, dismissSaved: () -> Unit, processingCount: Int, readyCount: Int, failedCount: Int, openProcessing: () -> Unit, sessionContent: @Composable () -> Unit) {
    var details by rememberSaveable(draft?.id) { mutableStateOf(false) }
    var overview by rememberSaveable { mutableStateOf(false) }
    var addLink by remember { mutableStateOf(false) }; var link by rememberSaveable { mutableStateOf("") }
    val count = data.notes.count { localDate(it.createdAt) == today() }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(top = 8.dp, bottom = LocalDockClearance.current + 16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        if (captureSession == null) sessionContent()
        QuietCard {
                SectionTitle("Quick capture")
                TextField(raw, write, shape = MaterialTheme.shapes.large, label = { Text("Note") }, enabled = !loading, modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag("capture-note"), minLines = 3, maxLines = 8)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    AttachmentPicker(repository.platform, enabled = !loading && draft?.importing != true, pick = attach)
                    WorklogActionButton(onClick = { details = !details }) { Text(if (details) "Fewer options" else "More options") }
                    Button(onClick = save, enabled = (raw.isNotBlank() || draftFiles.isNotEmpty() || draft?.sourceUrl != null) && !busy && !loading && draft?.importing != true) { Text(if (loading) "Opening…" else if (busy) "Saving…" else "Save note") }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val projectId = captureSession?.projectId ?: draft?.projectId
                    val workTypeId = captureSession?.workTypeId ?: draft?.workTypeId
                    data.projectName(projectId)?.let { TypePill(it, accentCode(data.projects.find { p -> p.id == projectId }?.accent(data.preferences) ?: stableAccent(it))) }
                    data.types.find { it.id == workTypeId }?.let { TypePill(it.name, it.color) }
                    (captureSession?.workItemId ?: draft?.workItemId)?.let { id -> data.workItems.find { it.id == id }?.let { TypePill(it.title, accentCode(stableAccent(it.title))) } }
                    if (captureSession == null && draft?.projectId == null && draft?.workTypeId == null) Text("Optional details can be added later.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                selectedTagIds.singleOrNull()?.let { id -> data.tags.find { it.id == id }?.let { TypePill("#${it.name}", accentCode(data.tagAccent(it.name))) } }
                if (details) {
                    if (data.tags.isNotEmpty()) {
                        Text("Tag · choose one", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        CaptureTagChoices(data.tags, selectedTagIds, toggleTag, data.preferences)
                    }
                    Row { WorklogActionButton(onClick = { addLink = true }) { Text("Add link") }; WorklogActionButton(onClick = manageTemplates) { Text("Templates") } }
                }
                if (draft?.sourceTitle != null || draft?.sourceUrl != null) Text(listOfNotNull(draft.sourceTitle, draft.sourceUrl).joinToString("\n"), style = MaterialTheme.typography.bodySmall, maxLines = 3)
                if (draft?.importing == true) { LinearProgressIndicator(Modifier.fillMaxWidth()); Text("Importing selected files…", style = MaterialTheme.typography.bodySmall) }
                draft?.importError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
                draftFiles.forEach { f -> AttachmentTile(f, repository.platform, { file(f.id) }, { remove(f.id) }) }
                if (savedMessage != null) Surface(color = MaterialTheme.colorScheme.secondaryContainer, shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth().testTag("capture-confirmation")) {
                    Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(savedMessage, style = MaterialTheme.typography.bodyMedium)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            WorklogActionButton(onClick = openSaved) { Text("Open note") }
                            WorklogActionButton(onClick = dismissSaved) { Text("Dismiss") }
                        }
                    }
                }
        }
        if (captureSession != null) sessionContent()
        if (processingCount + readyCount + failedCount > 0) QuietCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.tertiaryContainer) {
                    Icon(remember { navIcon("Insights") }, null, Modifier.padding(8.dp).size(18.dp), tint = MaterialTheme.colorScheme.tertiary)
                }
                Text("Work queue", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f).testTag("processing-queue-status"))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (processingCount > 0) QueueStatus("$processingCount in progress", MaterialTheme.colorScheme.primary)
                if (readyCount > 0) QueueStatus("$readyCount ready to organise", MaterialTheme.colorScheme.tertiary)
                if (failedCount > 0) QueueStatus("$failedCount ${if (failedCount == 1) "item" else "items"} need retry", MaterialTheme.colorScheme.error)
            }
            Button(onClick = openProcessing, modifier = Modifier.fillMaxWidth()) {
                Icon(remember { navIcon("Journal") }, null, Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Open work queue")
            }
        }
        QuietCard(glass = true) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("Today", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant); Text(countLabel(count, "note"), style = MaterialTheme.typography.headlineSmall) }
                HomeBrowseButton(if (overview) "Hide time" else "View time") { overview = !overview }
            }
            if (overview) WorkTimeSummary(data, today(), today())
        }
        val recentItems = data.workItems.filter { !it.archived && it.status != "DONE" }.sortedByDescending { item -> data.contexts.filter { it.workItemId == item.id }.mapNotNull { c -> data.notes.find { it.id == c.noteId }?.createdAt }.maxOrNull() ?: 0 }.take(3)
        if (recentItems.isNotEmpty()) {
            SectionTitle("Work items")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) { recentItems.forEach { item -> AssistChip(onClick = { openItem(item.id) }, label = { Text(item.title, maxLines = 1) }) } }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Recent entries", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            HomeBrowseButton("View journal") { journal(defaultJournalFilter()) }
        }
        val recent = data.notes.sortedByDescending { it.createdAt }.take(5)
        recent.groupBy { localDate(it.createdAt) }.forEach { (day, entries) ->
            Text(if (day == today()) "Today's timeline" else day, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            entries.forEach { n -> NoteCard(n, data) { note(n.id) } }
        }
        QuietCard {
            SectionTitle("Work tools")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeToolButton("Time entries", "Timer", timeHistory, Modifier.weight(1f))
                HomeToolButton("Add time", "Add", addTime, Modifier.weight(1f))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HomeToolButton("Follow-ups", "Journal", { journal(JournalFilter(followUps = true)) }, Modifier.weight(1f))
                Spacer(Modifier.weight(1f))
            }
            val pinnedItems = data.workItems.filter { it.pinned && !it.archived && it.status != "DONE" }.take(3)
            if (pinnedItems.isNotEmpty()) {
                SectionTitle("Pinned work items")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { pinnedItems.forEach { item -> AssistChip(onClick = { openItem(item.id) }, label = { Text(item.title, maxLines = 1) }) } }
            }
            val pinned = data.activities.filter { !it.stale && data.meta(it).pinned && !data.meta(it).archived }.take(2)
            if (pinned.isNotEmpty()) {
                SectionTitle("Pinned work", "View all", { journal(JournalFilter(pinned = true)) })
                pinned.forEach { a -> WorklogActionButton(onClick = { activity(a.id) }) { Text(data.title(a)) } }
            }
            val templates = data.templates.filter { it.pinned }.take(3)
            if (templates.isNotEmpty()) {
                SectionTitle("Pinned templates")
                templates.forEach { item -> WorklogActionButton(onClick = { template(item) }) { Text(item.name) } }
            }
        }
        Spacer(Modifier.height(12.dp))
    }
    if (addLink) AlertDialog(onDismissRequest = { addLink = false }, title = { Text("Add a link") }, text = { OutlinedTextField(link, { link = it }, label = { Text("https://…") }, singleLine = true) }, confirmButton = { WorklogActionButton(onClick = { write(if (raw.isBlank()) link.trim() else raw + "\n" + link.trim()); link = ""; addLink = false }, enabled = link.trim().startsWith("https://") || link.trim().startsWith("http://")) { Text("Add") } }, dismissButton = { WorklogActionButton(onClick = { addLink = false }) { Text("Cancel") } })
}
@Composable private fun QueueStatus(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = .14f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = .72f)),
    ) {
        Row(Modifier.padding(horizontal = 10.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = CircleShape, color = color, modifier = Modifier.size(7.dp)) {}
            Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}
@Composable private fun HomeToolButton(label: String, icon: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)) {
        Icon(remember(icon) { navIcon(icon) }, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text(label, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
    }
}
@Composable internal fun CompactSession(repository: Repository, data: JournalData, project: String?, prefs: Map<String, String>, perform: (String?, suspend () -> Unit) -> Unit, workTypeId: String? = null, startSession: (String?, String?) -> Unit, switchSession: () -> Unit = {}, reviewSession: (String) -> Unit = {}, stopSession: (SessionRow) -> Unit = {}) {
    var timerProject by rememberSaveable(project, workTypeId) { mutableStateOf(project) }
    var timerWorkType by rememberSaveable { mutableStateOf<String?>(null) }
    val session = data.sessions.firstOrNull { it.state != "ENDED" }
    LaunchedEffect(session?.id) { if (session == null) timerWorkType = null }
    QuietCard {
        if (session == null) {
            Column(Modifier.fillMaxWidth().testTag("timer-work-context"), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Work session", style = MaterialTheme.typography.titleSmall)
                ProjectChoice(
                    data.projects, timerProject,
                    { value -> timerProject = value; perform(null) { repository.preference("captureProject", value.orEmpty()) } },
                    modifier = Modifier.fillMaxWidth(),
                    prefs = data.preferences,
                )
                WorkTypeChoice(
                    data.types, timerWorkType,
                    { value -> timerWorkType = value },
                    label = "Working on",
                    modifier = Modifier.fillMaxWidth(),
                )
                Button(
                    onClick = { startSession(timerProject, timerWorkType) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp).testTag("start-session"),
                ) {
                    Icon(remember { navIcon("Timer") }, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Start session")
                }
            }
        } else {
            Text("Work session", style = MaterialTheme.typography.titleSmall)
            val sessionAccent = data.projects.find { it.id == session.projectId }?.accent(data.preferences)
                ?: data.types.find { it.id == session.workTypeId }?.let { Color(it.color.toInt()) }
                ?: MaterialTheme.colorScheme.primary
            Surface(shape = RoundedCornerShape(20.dp), color = accentSurface(sessionAccent), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.fillMaxWidth().padding(vertical = 12.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SessionElapsed(repository, session)
                    TypePill(session.state.lowercase(), accentCode(sessionAccent))
                }
            }
            if (session.recoveryRequired) Text("Restart interrupted the session. Unknown time is excluded.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { perform(null) { repository.changeSession(session.id, if (session.state == "ACTIVE") "pause" else "resume", session.revision) } }) { Text(if (session.state == "ACTIVE") "Pause" else "Resume") }
                Button(onClick = { stopSession(session) }) { Text("Stop") }
            }
            if (session.recoveryRequired) WorklogActionButton(onClick = { reviewSession(session.id) }) { Text("Review interrupted session") }
            WorklogActionButton(onClick = switchSession) { Text("Change project or work type") }
            if (repository.platform.platformName == "Android") {
                val enabled = prefs["notifications"] == "true"
                val hidden = prefs["dismissedSession"] == session.id
                WorklogActionButton(onClick = {
                    repository.platform.requestNotifications()
                    perform(null) { repository.showSessionNotification() }
                }) { Text(if (enabled && !hidden) "Refresh session alert" else if (hidden) "Show session alert" else "Enable session alerts") }
            }
        }
    }
}

@Composable internal fun SessionElapsed(repository: Repository, session: SessionRow, modifier: Modifier = Modifier) {
    // Observe a local clock: Room emits on mutations, not as monotonic time passes.
    var elapsed by remember(repository, session) { mutableLongStateOf(repository.elapsed(session)) }
    LaunchedEffect(repository, session) {
        if (session.state == "ACTIVE") while (isActive) {
            elapsed = repository.elapsed(session)
            delay(1000)
        }
    }
    Text(elapsedLabel(elapsed), style = MaterialTheme.typography.headlineSmall, modifier = modifier.testTag("session-elapsed"))
}


@Composable private fun HomeBrowseButton(label: String, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer)) { Text(label) }
}
