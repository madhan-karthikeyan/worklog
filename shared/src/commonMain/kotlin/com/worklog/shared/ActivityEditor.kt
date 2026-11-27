package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ActivityEditor(existing: ActivityRow?, candidate: Candidate?, projects: List<ProjectRow>, types: List<WorkTypeRow>, initialType: String?, defaultProject: String?, sessions: List<SessionRow>, onLinkSession: (String) -> Unit, revision: RevisionRow?, candidateIndex: Int, candidateCount: Int?, onSkip: suspend () -> Unit, onDismiss: () -> Unit, onSave: suspend (String?, String, ActivityData, String, String, String?) -> Unit, onDelete: (() -> Unit)?, reviewProgressLabel: String? = null) {
    val key = "${existing?.id}-${revision?.id}-$candidateIndex"
    val initial = existing?.details() ?: candidate?.toData() ?: ActivityData()
    val initialProject = if (existing != null) existing.projectId else defaultProject
    val initialDate = existing?.workDate ?: mentionedDate(candidate?.dateMention, revision?.createdAt?.let { localDate(it) } ?: today()) ?: revision?.createdAt?.let { localDate(it) } ?: today()
    val initialMinutes = existing?.durationSeconds?.div(60)?.toString() ?: durationMinutes(candidate?.durationMention?.takeIf { candidate.workStatus != "PLANNED" })?.toString().orEmpty()
    val initialQualifier = existing?.durationQualifier ?: candidate?.durationMention?.qualifier ?: "EXACT"
    val initialWorkType = if (existing != null) initialType else initialType ?: (types.find { it.name == initial.category } ?: types.find { it.name == legacyType(initial.category) })?.id
    var title by rememberSaveable(key) { mutableStateOf(initial.title) }; var status by rememberSaveable(key) { mutableStateOf(initial.workStatus) }
    var work by rememberSaveable(key) { mutableStateOf(initial.workPerformed) }; var outputs by rememberSaveable(key) { mutableStateOf(initial.outputs) }
    var outcome by rememberSaveable(key) { mutableStateOf(initial.outcome) }; var kind by rememberSaveable(key) { mutableStateOf(initial.outcomeKind) }
    var impact by rememberSaveable(key) { mutableStateOf(initial.impact) }; var evidence by rememberSaveable(key) { mutableStateOf(initial.evidence) }
    var decisions by rememberSaveable(key) { mutableStateOf(initial.decisions) }; var blockers by rememberSaveable(key) { mutableStateOf(initial.blockers) }
    var next by rememberSaveable(key) { mutableStateOf(initial.nextSteps) }; var tags by rememberSaveable(key) { mutableStateOf(initial.tags.joinToString(", ")) }
    var project by rememberSaveable(key) { mutableStateOf(initialProject) }; var date by rememberSaveable(key) { mutableStateOf(initialDate) }
    var duration by rememberSaveable(key) { mutableStateOf(initialMinutes) }; var qualifier by rememberSaveable(key) { mutableStateOf(initialQualifier) }
    var workType by rememberSaveable(key) { mutableStateOf(initialWorkType) }
    var details by rememberSaveable(key) { mutableStateOf(false) }; var timing by rememberSaveable(key) { mutableStateOf(false) }
    var source by rememberSaveable(key) { mutableStateOf(false) }; var deleting by remember { mutableStateOf(false) }
    var saving by remember(key) { mutableStateOf(false) }; var formError by rememberSaveable(key) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope(); val scroll = rememberScrollState()
    val current = initial.copy(title = title, workStatus = status, workPerformed = work, outputs = outputs, outcome = outcome,
        outcomeKind = kind, impact = impact, evidence = evidence, decisions = decisions, blockers = blockers, nextSteps = next,
        tags = tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.distinct())
    val emptyHint = if (candidate == null) null else "None detected"
    val dirty = current != initial || project != initialProject || date != initialDate || duration != initialMinutes || qualifier != initialQualifier || workType != initialWorkType
    val dismiss = rememberEditorDismiss(dirty, saving, onDismiss)
    LaunchedEffect(formError) { if (formError != null) scroll.animateScrollTo(0) }
    fun perform(action: suspend () -> Unit) {
        if (saving) return
        saving = true; formError = null
        scope.launch {
            try { action() }
            catch (e: CancellationException) { throw e }
            catch (e: Exception) { formError = if (e is IllegalArgumentException || e is IllegalStateException) e.message ?: "Could not save this entry. Your edits are still here; try again." else "Could not save this entry. Your edits are still here; try again." }
            finally { saving = false }
        }
    }
    fun save() {
        formError = when {
            !validDate(date) -> "Use a valid date: YYYY-MM-DD."
            duration.isNotBlank() && (duration.toLongOrNull()?.let { it > 0 && it <= Int.MAX_VALUE.toLong() } != true) -> "Duration must be positive whole minutes."
            status == "PLANNED" && duration.isNotBlank() -> "Recorded time is for work already performed. Leave planned time empty."
            title.length > 120 -> "Keep the title under 121 characters."
            current.tags.size > 12 || current.tags.any { it.length > 64 } -> "Use up to 12 tags, with at most 64 characters each."
            else -> null
        }
        if (formError != null) { timing = true; return }
        perform { onSave(project ?: "", date, current.copy(dateBasis = "USER_CONFIRMED", durationBasis = if (duration.isNotBlank()) initial.durationBasis ?: "User-entered duration" else null), duration, qualifier, workType ?: "") }
    }
    DetailWindow(if (candidate != null) "Review suggestion ${candidateIndex + 1}/${candidateCount ?: 1}" else if (existing != null) "Edit approved activity" else "Organise saved note", dismiss, scrollState = scroll, actions = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Button(onClick = ::save, enabled = !saving) { Text(if (saving) "Saving…" else if (candidate != null) "Save suggestion" else if (existing == null) "Approve & save" else "Save changes") }
            if (candidate != null) WorklogActionButton(onClick = { perform(onSkip) }, enabled = !saving) { Text("Skip suggestion") }
            WorklogActionButton(onClick = dismiss, enabled = !saving) { Text(if (candidate != null) "Later" else "Cancel") }
        }
    }) {
        formError?.let { Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }) }
        reviewProgressLabel?.let { Text(it, style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("review-progress")) }
        if (candidate != null) {
            Text("Review the proposed details before saving. Your original note stays unchanged.", style = MaterialTheme.typography.bodySmall)
            candidate.uncertainties.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
        }
        if (existing?.stale == true) Text("This activity refers to an older note revision. Create an entry from the current note to include it in reports.", color = MaterialTheme.colorScheme.error)
        DetailField("Title (optional)", title, emptyHint) { title = it }
        DetailField("Work performed", work, emptyHint) { work = it }
        candidate?.grounding?.filter { it.field == "workPerformed" }?.distinctBy { it.quote }?.take(2)?.forEach { Text("Source: “${it.quote}”", style = MaterialTheme.typography.bodySmall) }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            ProjectChoice(projects, project, { project = it ?: "" })
            WorkTypeChoice(types, workType, { workType = it ?: "" })
        }
        if (defaultProject != null && existing == null) Text("Uses your capture project.", style = MaterialTheme.typography.bodySmall)
        if (candidate != null && defaultProject == null && candidate.projectCandidateIds.isNotEmpty()) Text("Suggested projects: " + candidate.projectCandidateIds.mapNotNull { id -> projects.find { it.id == id }?.name }.joinToString() + ". Choose one explicitly.", style = MaterialTheme.typography.bodySmall)
        Text("$date · ${duration.takeIf { it.isNotBlank() }?.let { "$it min · ${activityLabel(qualifier)}" } ?: "No recorded duration"}", style = MaterialTheme.typography.labelLarge)
        if (status != "UNKNOWN") TypePill(activityLabel(status))
        candidate?.dateMention?.let { Text("Date source: “${it.quote}”", style = MaterialTheme.typography.bodySmall) }
        candidate?.durationMention?.let { Text("Time source: “${it.quote}”", style = MaterialTheme.typography.bodySmall) }
        WorklogActionButton(onClick = { timing = !timing }) { Text(if (timing) "Hide date and time" else "Date and time") }
        if (timing) {
            DetailField("Date · YYYY-MM-DD", date) { date = it }
            DetailField("Recorded minutes (optional)", duration) { duration = it }
            Choice("Time accuracy", qualifier, listOf("EXACT", "APPROXIMATE", "UNCERTAIN")) { qualifier = it }
        }
        WorklogActionButton(onClick = { details = !details }) { Text(if (details) "Hide details" else "Optional details") }
        if (details) {
            Choice("Work status", status, listOf("UNKNOWN", "COMPLETED", "ONGOING", "PLANNED")) { status = it }
            DetailField("Outputs / deliverables", outputs, emptyHint) { outputs = it }; DetailField("Outcome", outcome, emptyHint) { outcome = it }
            Choice("Outcome basis", kind, listOf("UNKNOWN", "OBSERVED", "REPORTED", "HYPOTHESIS")) { kind = it }
            DetailField("Impact (only with support)", impact, emptyHint) { impact = it }; DetailField("Evidence / reference", evidence, emptyHint) { evidence = it }
            DetailField("Decisions", decisions, emptyHint) { decisions = it }; DetailField("Blockers", blockers, emptyHint) { blockers = it }
            DetailField("Next steps", next, emptyHint) { next = it }; DetailField("Tags (comma separated)", tags, emptyHint) { tags = it }
        } else listOf("outputs" to ("Outputs" to outputs), "outcome" to ("Outcome" to outcome), "impact" to ("Impact" to impact),
            "evidence" to ("Evidence" to evidence), "decisions" to ("Decisions" to decisions), "blockers" to ("Blocker" to blockers), "nextSteps" to ("Next steps" to next))
            .filter { it.second.second.isNotBlank() }.forEach { (field, item) -> QuietCard {
                Text(item.first, style = MaterialTheme.typography.labelLarge); Text(item.second)
                candidate?.grounding?.filter { it.field == field }?.distinctBy { it.quote }?.take(2)?.forEach { Text("Source: “${it.quote}”", style = MaterialTheme.typography.bodySmall) }
            } }
        if (!details && tags.isNotBlank()) Text(current.tags.joinToString(" ") { "#$it" }, style = MaterialTheme.typography.bodySmall)
        WorklogActionButton(onClick = { source = !source }) { Text(if (source) "Hide original note" else "Original note and sources") }
        if (source) QuietCard {
            Text("Original note", style = MaterialTheme.typography.labelLarge); Text(revision?.text ?: "Original revision unavailable")
            candidate?.grounding?.groupBy { it.quote }?.forEach { (quote, fields) -> Text(fields.map { extractionFieldLabel(it.field) }.distinct().joinToString() + ": “$quote”", style = MaterialTheme.typography.bodySmall) }
        }
        if (existing != null && sessions.isNotEmpty()) {
            var linkMenu by remember { mutableStateOf(false) }
            Box { WorklogActionButton(onClick = { linkMenu = true }) { Text("Link this activity to a session") }; DropdownMenu(linkMenu, { linkMenu = false }) { sessions.take(20).forEach { session -> DropdownMenuItem(text = { Text("${localDate(session.startedAt)} · ${session.state.lowercase()} · ${elapsedLabel(session.knownActiveMs)}") }, onClick = { onLinkSession(session.id); linkMenu = false }) } } }
            Text("Links preserve context without allocating the session's time again.", style = MaterialTheme.typography.bodySmall)
        }
        if (onDelete != null) WorklogActionButton(onClick = { deleting = true }) { Text("Delete activity", color = MaterialTheme.colorScheme.error) }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Delete activity?") }, text = { Text("Its original note remains saved.") }, confirmButton = { WorklogActionButton(onClick = { onDelete?.invoke() }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { deleting = false }) { Text("Keep") } })
}

private fun activityLabel(value: String) = when (value) { "EXACT" -> "Exact"; "APPROXIMATE" -> "Estimated"; "UNCERTAIN" -> "Uncertain"; else -> value.lowercase().replaceFirstChar { it.uppercase() } }
