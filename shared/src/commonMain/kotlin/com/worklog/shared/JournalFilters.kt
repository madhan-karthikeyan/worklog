package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.serialization.encodeToString

internal val journalDatePresets = listOf("All dates", "Today", "Yesterday", "This week", "This month", "Custom range")
internal fun defaultJournalFilter() = JournalFilter(from = today(), to = today())

internal fun JournalFilter.withDatePreset(preset: String, reference: String = today()): JournalFilter = when (preset) {
    "All dates" -> copy(from = "", to = "")
    "Today" -> copy(from = reference, to = reference)
    "Yesterday" -> shiftDate(reference, -1).let { copy(from = it, to = it) }
    "This week" -> copy(from = weekStart(reference), to = reference)
    "This month" -> copy(from = reference.take(7) + "-01", to = reference)
    else -> this
}

internal fun JournalFilter.datePreset(reference: String = today()): String = journalDatePresets
    .dropLast(1).firstOrNull { withDatePreset(it, reference).let { preset -> from == preset.from && to == preset.to } } ?: "Custom range"

internal fun JournalFilter.scopeDescription(data: JournalData): String = buildList {
    add(if (from.isBlank() && to.isBlank()) "All dates" else if (from == to) from else "${from.ifBlank { "Any date" }} – ${to.ifBlank { "Any date" }}")
    if (project != null) add("Project: ${if (project == "UNASSIGNED") "No project" else data.projectName(project) ?: "Unavailable project"}")
    if (workItem != null) add("Work item: ${if (workItem == "UNASSIGNED") "No work item" else data.workItemName(workItem) ?: "Unavailable work item"}")
    if (workType != null) add("Type: ${if (workType == "UNLABELLED") "Unlabelled" else data.types.find { it.id == workType }?.name ?: "Unavailable type"}")
    if (tag.isNotBlank()) add("#$tag")
    if (review != "All") add(review)
    if (capturesOnly) add("Saved captures")
    if (pinned) add("Pinned activities")
    if (blockers) add("Open blockers")
    if (followUps) add("Follow-ups")
    if (evidence) add("Evidence")
    if (archived) add("Archived activities")
}.joinToString(" · ")

internal fun JournalFilter.detailFilterCount() = listOf(project != null, workItem != null, workType != null,
    tag.isNotBlank(), review != "All", capturesOnly, pinned, blockers, followUps, evidence, archived).count { it }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable internal fun JournalFilterSheet(data: JournalData, initial: JournalFilter, dismiss: () -> Unit, apply: (JournalFilter) -> Unit) {
    var draftJson by rememberSaveable { mutableStateOf(worklogJson.encodeToString(initial)) }
    val draft = worklogJson.decodeFromString<JournalFilter>(draftJson)
    fun update(next: JournalFilter) { draftJson = worklogJson.encodeToString(next) }
    var chooseDates by remember { mutableStateOf(false) }
    ModalBottomSheet(onDismissRequest = dismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.fillMaxWidth().fillMaxHeight(.92f).imePadding().padding(horizontal = 20.dp).testTag("journal-filter-sheet"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Journal filters", style = MaterialTheme.typography.titleLarge)
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).testTag("journal-filter-fields"), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Changes apply when you choose Apply filters.", style = MaterialTheme.typography.bodySmall)
                Choice("Dates", draft.datePreset(), journalDatePresets) { if (it == "Custom range") chooseDates = true else update(draft.withDatePreset(it)) }
                OutlinedButton(onClick = { chooseDates = true }) { Text("Choose date range") }
                DetailField("From YYYY-MM-DD (optional)", draft.from) { update(draft.copy(from = it)) }
                DetailField("To YYYY-MM-DD (optional)", draft.to) { update(draft.copy(to = it)) }
                ProjectChoice(data.projects, draft.project, { update(draft.copy(project = it, workItem = null)) }, all = true)
                WorkItemChoice(data.workItems, draft.workItem, draft.project, { update(draft.copy(workItem = it)) }, all = true)
                WorkTypeChoice(data.types, draft.workType, { update(draft.copy(workType = it)) }, all = true)
                DetailField("Tag", draft.tag) { update(draft.copy(tag = it)) }
                Choice("Review", draft.review, listOf("All", "Unorganised", "Organised", "Needs review", "Waiting to organise", "Organising", "Could not organise", "Saved")) { update(draft.copy(review = it)) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    WorklogFilterChip(draft.capturesOnly, { update(draft.copy(capturesOnly = !draft.capturesOnly)) }, label = { Text("Saved captures only") })
                    WorklogFilterChip(draft.pinned, { update(draft.copy(pinned = !draft.pinned)) }, label = { Text("Pinned activities") })
                    WorklogFilterChip(draft.blockers, { update(draft.copy(blockers = !draft.blockers)) }, label = { Text("Open blockers") })
                    WorklogFilterChip(draft.followUps, { update(draft.copy(followUps = !draft.followUps)) }, label = { Text("Follow-ups") })
                    WorklogFilterChip(draft.evidence, { update(draft.copy(evidence = !draft.evidence)) }, label = { Text("Evidence") })
                    WorklogFilterChip(draft.archived, { update(draft.copy(archived = !draft.archived)) }, label = { Text("Archived activities") })
                }
                Text("Pins, tags, blockers and follow-ups currently filter organised activities. Saved captures remain available without organisation.", style = MaterialTheme.typography.bodySmall)
                if (draft.valid()) Text("${data.filteredNotes(draft).size} notes · ${data.filteredActivities(draft).size} activities match", style = MaterialTheme.typography.bodySmall)
                else Text("Use valid dates in YYYY-MM-DD format, with From no later than To.", color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(8.dp))
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Button(onClick = { apply(draft) }, enabled = draft.valid()) { Text("Apply filters") }
                WorklogActionButton(onClick = dismiss) { Text("Cancel") }
                WorklogActionButton(onClick = { update(defaultJournalFilter().copy(search = draft.search)) }) { Text("Clear filters") }
            }
            Spacer(Modifier.height(8.dp))
        }
    }
    if (chooseDates) {
        val state = rememberDateRangePickerState()
        DatePickerDialog(onDismissRequest = { chooseDates = false }, confirmButton = {
            WorklogActionButton(onClick = {
                val from = state.selectedStartDateMillis; val to = state.selectedEndDateMillis
                if (from != null && to != null) { update(draft.copy(from = isoDateFromUtc(from), to = isoDateFromUtc(to))); chooseDates = false }
            }, enabled = state.selectedStartDateMillis != null && state.selectedEndDateMillis != null) { Text("Choose dates") }
        }, dismissButton = { WorklogActionButton(onClick = { chooseDates = false }, modifier = Modifier.testTag("cancel-journal-date-range")) { Text("Cancel") } }) {
            DateRangePicker(state, modifier = Modifier.heightIn(max = 560.dp), title = { Text("Choose journal dates", Modifier.padding(16.dp)) }, headline = null)
        }
    }
}
