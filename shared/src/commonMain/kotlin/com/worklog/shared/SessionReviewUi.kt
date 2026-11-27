package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable internal fun SessionDetail(session: SessionRow, data: JournalData, close: () -> Unit, save: (Int, String, Long?, Boolean) -> Unit, openNote: (String) -> Unit) {
    val review = data.sessionReviews.latestReview(session.id)
    var summary by rememberSaveable(session.id, review?.sequence) { mutableStateOf(review?.summary.orEmpty()) }
    var trim by rememberSaveable(session.id, review?.sequence) { mutableStateOf(review?.cutoffAt != null) }
    val initialEnd = review?.cutoffAt ?: session.endedAt ?: wallTime()
    var date by rememberSaveable(session.id, review?.sequence) { mutableStateOf(localDate(initialEnd)) }
    var time by rememberSaveable(session.id, review?.sequence) { mutableStateOf(localClockLabel(initialEnd)) }
    var confirm by remember { mutableStateOf<String?>(null) }; var history by rememberSaveable(session.id) { mutableStateOf(false) }
    val parsed = localTimestamp(date, time)
    val cutoff = if (!trim) null else if (date == localDate(initialEnd) && time == localClockLabel(initialEnd) && review?.cutoffAt != null) review.cutoffAt else parsed
    val valid = !trim || cutoff != null && session.endedAt?.let { cutoff in session.startedAt..it } == true
    val excluded = review?.excluded == true
    val recorded = data.intervals.filter { it.sessionId == session.id }
    val endDate = localDate(session.endedAt ?: wallTime())
    DetailWindow("Session detail", close) {
        Text(listOfNotNull(data.projectName(session.projectId), data.workItemName(session.workItemId), data.types.find { it.id == session.workTypeId }?.name).joinToString(" · ").ifBlank { "Unassigned session" }, style = MaterialTheme.typography.titleMedium)
        Text("Started ${localDate(session.startedAt)} · ${localClockLabel(session.startedAt)}", style = MaterialTheme.typography.bodySmall)
        session.endedAt?.let { Text("Stopped ${localDate(it)} · ${localClockLabel(it)}", style = MaterialTheme.typography.bodySmall) }
        Text("Originally recorded: ${elapsedLabel(session.knownActiveMs)}", style = MaterialTheme.typography.bodyMedium)
        val included = sessionTimeInRange(reviewedIntervals(session, recorded, review), localDate(session.startedAt), endDate)
        Text(if (excluded) "Excluded from time totals" else "Included timer time: ${elapsedLabel(included)}", style = MaterialTheme.typography.titleSmall)
        if (session.recoveryRequired) Text("An interruption left uncertain time. Only recorded intervals count; unknown gaps are excluded.", style = MaterialTheme.typography.bodySmall)
        DetailField("Session summary (optional)", summary) { summary = it }
        val notes = data.contexts.filter { it.sessionId == session.id }.mapNotNull { context -> data.notes.find { it.id == context.noteId } }.sortedBy { it.createdAt }
        if (notes.isNotEmpty()) {
            Text("Notes", style = MaterialTheme.typography.titleSmall)
            notes.forEach { note -> NoteCard(note, data) { openNote(note.id) } }
        }
        Row { Text("Correct an earlier end time", Modifier.weight(1f)); Switch(trim, { trim = it }) }
        if (trim) {
            DetailField("End date YYYY-MM-DD", date) { date = it }
            DetailField("End time HH:mm:ss", time) { time = it }
            if (!valid) Text("Choose an unambiguous local time within the original session.", color = MaterialTheme.colorScheme.error)
            if (valid) {
                val preview = SessionReviewRow("preview", session.id, 1, summary, cutoff, excluded, "END_CORRECTION", wallTime())
                Text("After correction: ${elapsedLabel(sessionTimeInRange(reviewedIntervals(session, recorded, preview), localDate(session.startedAt), endDate))}", style = MaterialTheme.typography.bodyMedium)
            }
        }
        Text("Corrections only trim recorded spans. Pauses and unknown gaps stay excluded. For missing time, add a manual entry.", style = MaterialTheme.typography.bodySmall)
        Button(onClick = { save(review?.sequence ?: 0, summary, cutoff, excluded) }, enabled = valid && summary.length <= 4_000) { Text("Save session review") }
        if (!excluded) WorklogActionButton(onClick = { confirm = "exclude" }) { Text("Exclude accidental session", color = MaterialTheme.colorScheme.error) }
        if (excluded || review?.cutoffAt != null) WorklogActionButton(onClick = { confirm = "restore" }) { Text("Restore recorded time") }
        WorklogActionButton(onClick = { history = !history }) { Text("Session review history") }
        if (history) {
            val edits = data.sessionReviews.filter { it.sessionId == session.id }.sortedByDescending { it.sequence }
            if (edits.isEmpty()) Text("No manual changes. Original timer intervals are preserved.", style = MaterialTheme.typography.bodySmall)
            edits.forEach { row -> QuietCard {
                Text("Revision ${row.sequence} · ${sessionReviewReason(row.reason)}", style = MaterialTheme.typography.labelLarge)
                Text("${localDate(row.createdAt)} · ${localClockLabel(row.createdAt)}", style = MaterialTheme.typography.bodySmall)
                row.cutoffAt?.let { Text("End cutoff: ${localDate(it)} · ${localClockLabel(it)}", style = MaterialTheme.typography.bodySmall) }
                if (row.excluded) Text("Excluded from totals", style = MaterialTheme.typography.bodySmall)
                if (row.summary.isNotBlank()) Text(row.summary)
            } }
        }
    }
    confirm?.let { action -> AlertDialog(onDismissRequest = { confirm = null }, title = { Text(if (action == "exclude") "Exclude this timer?" else "Restore recorded time?") }, text = { Text(if (action == "exclude") "This timer will stop contributing to totals. Its measured intervals, notes and review history are kept; you can restore it later." else "Include the original recorded spans again. Paused and unknown time will still be excluded. Your review history is kept.") }, confirmButton = { WorklogActionButton(onClick = { confirm = null; save(review?.sequence ?: 0, summary, if (action == "restore") null else review?.cutoffAt, action == "exclude") }) { Text(if (action == "exclude") "Exclude timer" else "Restore timer") } }, dismissButton = { WorklogActionButton(onClick = { confirm = null }) { Text("Cancel") } }) }
}

internal fun sessionReviewReason(reason: String) = when (reason) { "END_CORRECTION" -> "Earlier end time"; "EXCLUDE" -> "Excluded timer"; "RESTORE" -> "Restored timing"; else -> "Summary updated" }

@Composable internal fun SessionRecovery(session: SessionRow, data: JournalData, close: () -> Unit, resume: () -> Unit, finish: (Long?, Boolean) -> Unit) {
    val checkpoint = data.intervals.filter { it.sessionId == session.id }.maxOfOrNull { it.startedWall + ((it.endedMono ?: it.checkpointMono) - it.startedMono).coerceAtLeast(0) } ?: session.startedAt
    var date by rememberSaveable(session.id) { mutableStateOf(localDate(checkpoint)) }; var time by rememberSaveable(session.id) { mutableStateOf(localClockLabel(checkpoint)) }
    var earlier by rememberSaveable(session.id) { mutableStateOf(false) }; var discard by remember { mutableStateOf(false) }
    val cutoff = localTimestamp(date, time)
    DetailWindow("Review interrupted session", close) {
        Text(data.workItemName(session.workItemId) ?: data.projectName(session.projectId) ?: "Work session", style = MaterialTheme.typography.titleMedium)
        Text("Recorded active time: ${elapsedLabel(session.knownActiveMs)}")
        Text("Worklog cannot verify the gap after the last checkpoint. Resuming starts a new measured interval now; stopping does not add the gap.")
        Button(onClick = resume) { Text("Resume from now") }
        OutlinedButton(onClick = { finish(null, false) }) { Text("Stop with recorded time") }
        WorklogActionButton(onClick = { earlier = !earlier }) { Text("Choose an earlier end") }
        if (earlier) {
            DetailField("End date YYYY-MM-DD", date) { date = it }; DetailField("End time HH:mm:ss", time) { time = it }
            if (cutoff == null || cutoff !in session.startedAt..wallTime()) Text("Choose an unambiguous local time within this session.", color = MaterialTheme.colorScheme.error)
            Button(onClick = { finish(cutoff, false) }, enabled = cutoff != null && cutoff in session.startedAt..wallTime()) { Text("Stop at this time") }
        }
        WorklogActionButton(onClick = { discard = true }) { Text("Exclude accidental session", color = MaterialTheme.colorScheme.error) }
    }
    if (discard) AlertDialog(onDismissRequest = { discard = false }, title = { Text("Stop and exclude this timer?") }, text = { Text("Recorded intervals and related notes stay in history. This timer will be excluded from totals and can be restored later.") }, confirmButton = { WorklogActionButton(onClick = { discard = false; finish(null, true) }) { Text("Stop & exclude") } }, dismissButton = { WorklogActionButton(onClick = { discard = false }) { Text("Cancel") } })
}
