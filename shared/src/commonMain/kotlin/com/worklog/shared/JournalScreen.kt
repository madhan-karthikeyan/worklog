package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun JournalScreen(data: JournalData, filter: JournalFilter, change: (JournalFilter) -> Unit, jump: Int, openNote: (String) -> Unit, openActivity: (String) -> Unit, saveView: (String) -> Unit, deleteView: (String) -> Unit, reflect: (String, String) -> Unit) {
    var view by rememberSaveable { mutableStateOf("Day") }
    var month by rememberSaveable { mutableStateOf(today().take(7) + "-01") }
    var filters by rememberSaveable { mutableStateOf(false) }; var more by remember { mutableStateOf(false) }
    var viewName by rememberSaveable { mutableStateOf("") }; var savingView by remember { mutableStateOf(false) }
    var manageViews by remember { mutableStateOf(false) }; var deletingView by remember { mutableStateOf<SavedViewRow?>(null) }
    LaunchedEffect(view) { if (view !in listOf("Day", "Week", "Calendar")) view = "Day" }
    LaunchedEffect(jump) { if (jump > 0) view = "Day" }
    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val timeline = data.timeline(filter)
    val activities = timeline.activities; val notes = timeline.notes; val sessions = timeline.sessions
    val hasFilters = filter.copy(search = "") != defaultJournalFilter()
    Column(Modifier.fillMaxSize().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TextField(filter.search, { change(filter.copy(search = it)) }, label = { Text("Search notes and activities") }, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.fillMaxWidth(), singleLine = true, keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus(); keyboard?.hide() }))
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Choice("Dates", filter.datePreset(), journalDatePresets) {
                if (it == "Custom range") filters = true else {
                    val next = filter.withDatePreset(it)
                    change(next)
                    view = when (it) { "This week" -> "Week"; "This month" -> "Calendar"; else -> "Day" }
                    if (it == "This month") month = next.from.take(7) + "-01"
                }
            }
            OutlinedButton(onClick = { filters = true }, modifier = Modifier.testTag("journal-filters")) { Text("Filters" + filter.detailFilterCount().takeIf { it > 0 }?.let { " ($it)" }.orEmpty()) }
            if (filter.search.isNotBlank()) WorklogActionButton(onClick = { change(filter.copy(search = "")) }) { Text("Clear search") }
            Box {
                WorklogActionButton(onClick = { more = true }, modifier = Modifier.testTag("journal-options")) { Text("More") }
                DropdownMenu(more, { more = false }) {
                    DropdownMenuItem(text = { Text("Save view") }, enabled = filter != defaultJournalFilter(), onClick = { more = false; savingView = true })
                    DropdownMenuItem(text = { Text("Manage saved views") }, enabled = data.views.isNotEmpty(), onClick = { more = false; manageViews = true })
                    DropdownMenuItem(text = { Text("Clear filters") }, enabled = hasFilters, onClick = { change(defaultJournalFilter().copy(search = filter.search)); view = "Day"; more = false })
                    val reference = filter.to.takeIf(::validDate) ?: filter.from.takeIf(::validDate) ?: today()
                    DropdownMenuItem(text = { Text("Daily reflection") }, onClick = { more = false; reflect(reference, "DAY") })
                    DropdownMenuItem(text = { Text("Weekly review") }, onClick = { more = false; reflect(weekStart(reference), "WEEK") })
                }
            }
        }
        Text(filter.scopeDescription(data), style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.testTag("journal-scope"))
        if (data.views.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            data.views.forEach { saved -> AssistChip(onClick = { change(worklogJson.decodeFromString(saved.filter)); view = "Day" }, label = { Text(saved.name) }, modifier = Modifier.testTag("saved-view-${saved.id}")) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                WorklogFilterChip(view == "Day", {
                    val date = filter.from.takeIf(::validDate) ?: today()
                    change(filter.copy(from = date, to = date)); view = "Day"
                }, label = { Text("Day") })
                WorklogFilterChip(view == "Week", {
                    val anchor = filter.to.takeIf(::validDate) ?: today()
                    val start = weekStart(anchor)
                    change(filter.copy(from = start, to = shiftDate(start, 6))); view = "Week"
                }, label = { Text("Week") })
                WorklogFilterChip(view == "Calendar", {
                    month = (filter.to.takeIf(::validDate) ?: today()).take(7) + "-01"; view = "Calendar"
                }, label = { Text("Calendar") })
            }
            if (view in listOf("Day", "Week", "Calendar")) {
                IconButton(onClick = {
                    when (view) {
                        "Day" -> { val date = shiftDate(filter.from.takeIf(::validDate) ?: today(), -1); change(filter.copy(from = date, to = date)) }
                        "Week" -> { val start = shiftDate(weekStart(filter.from.takeIf(::validDate) ?: today()), -7); change(filter.copy(from = start, to = shiftDate(start, 6))) }
                        else -> month = shiftMonth(month, -1)
                    }
                }, modifier = Modifier.semantics { contentDescription = "Previous period" }) {
                    Text("‹", style = MaterialTheme.typography.titleLarge)
                }
                IconButton(onClick = {
                    when (view) {
                        "Day" -> { val date = shiftDate(filter.from.takeIf(::validDate) ?: today(), 1); change(filter.copy(from = date, to = date)) }
                        "Week" -> { val start = shiftDate(weekStart(filter.from.takeIf(::validDate) ?: today()), 7); change(filter.copy(from = start, to = shiftDate(start, 6))) }
                        else -> month = shiftMonth(month, 1)
                    }
                }, modifier = Modifier.semantics { contentDescription = "Next period" }) {
                    Text("›", style = MaterialTheme.typography.titleLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("journal-work-types"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            WorklogFilterChip(filter.workType == null, { change(filter.copy(workType = null)) }, label = { Text("All work types") })
            data.types.filter { !it.archived || it.id == filter.workType }.forEach { type ->
                WorklogFilterChip(filter.workType == type.id, { change(filter.copy(workType = type.id)) }, label = { Text(type.name) })
            }
        }
        if (!filter.valid()) Text("Enter a valid date range in Filters.", color = MaterialTheme.colorScheme.error)
        else if (view == "Calendar") LazyColumn(Modifier.weight(1f).testTag("journal-calendar"), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = LocalDockClearance.current + 24.dp)) {
            item { Text(month.take(7), style = MaterialTheme.typography.titleMedium) }
            val counts = (activities.map { it.workDate } + notes.map { localDate(it.createdAt) } + sessions.map { it.day }).groupingBy { it }.eachCount()
            item { Text("${counts.filterKeys { it.startsWith(month.take(7)) }.values.sum()} records", style = MaterialTheme.typography.bodySmall) }
            item { CalendarGrid(month, counts) { date -> change(filter.copy(from = date, to = date)); view = "Day" } }
        } else LazyColumn(Modifier.weight(1f).testTag("journal-entries"), verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(bottom = LocalDockClearance.current + 24.dp)) {
            item { Text(listOf(countLabel(sessions.size, "session"), countLabel(timeline.noteCount, "note"), countLabel(activities.size, "activity", "activities")).joinToString(" · "), style = MaterialTheme.typography.labelMedium) }
            if (activities.isEmpty() && notes.isEmpty() && sessions.isEmpty()) item { EmptyMessage("No records here", "Try another date or clear filters.") }
            val dates = (activities.map { it.workDate } + notes.map { localDate(it.createdAt) } + sessions.map { it.day }).distinct().sortedDescending()
            dates.forEach { day ->
                item(key = "header-$day") { SectionTitle(if (day == today()) "Today · $day" else day) }
                items(sessions.filter { it.day == day }, key = { "session-${it.session.id}" }) { SessionJournalCard(it.session, it.notes, data, openNote) }
                items(notes.filter { localDate(it.createdAt) == day }, key = { "note-${it.id}" }) { NoteCard(it, data) { openNote(it.id) } }
                items(activities.filter { it.workDate == day }, key = { it.id }) { ActivityCard(it, data) { openActivity(it.id) } }
            }
        }
    }
    if (filters) JournalFilterSheet(data, filter, { filters = false }) { change(it); view = "Day"; filters = false }
    if (savingView) AlertDialog(onDismissRequest = { savingView = false }, title = { Text("Save this view") }, text = { DetailField("Name", viewName) { viewName = it } }, confirmButton = { WorklogActionButton(onClick = { saveView(viewName); savingView = false; viewName = "" }, enabled = viewName.isNotBlank()) { Text("Save") } }, dismissButton = { WorklogActionButton(onClick = { savingView = false }) { Text("Cancel") } })
    if (manageViews) DetailWindow("Saved views", { manageViews = false }) {
        data.views.forEach { saved -> QuietCard {
            Text(saved.name, style = MaterialTheme.typography.titleSmall)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WorklogActionButton(onClick = { change(worklogJson.decodeFromString(saved.filter)); view = "Day"; manageViews = false }) { Text("Open view") }
                WorklogActionButton(onClick = { deletingView = saved }, modifier = Modifier.testTag("delete-view-${saved.id}")) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            }
        } }
    }
    deletingView?.let { saved -> AlertDialog(onDismissRequest = { deletingView = null }, title = { Text("Delete saved view?") }, text = { Text("Delete “${saved.name}”? Your notes, activities and other saved views are kept.") }, confirmButton = { WorklogActionButton(onClick = { deleteView(saved.id); deletingView = null }) { Text("Delete view", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { deletingView = null }) { Text("Cancel") } }) }
}

@Composable private fun SessionJournalCard(session: SessionRow, notes: List<RawNoteRow>, data: JournalData, openNote: (String) -> Unit) {
    var expanded by rememberSaveable(session.id) { mutableStateOf(false) }
    QuietCard {
        Text(data.projectName(session.projectId) ?: "Work session", style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            data.types.find { it.id == session.workTypeId }?.let { TypePill(it.name, it.color) }
            TypePill(if (session.state == "ENDED") "Ended" else session.state.lowercase())
        }
        Text("Start · ${localDate(session.startedAt)} ${localTimeLabel(session.startedAt)}", style = MaterialTheme.typography.bodySmall)
        session.endedAt?.let { Text("End · ${localDate(it)} ${localTimeLabel(it)}", style = MaterialTheme.typography.bodySmall) }
        Text("Duration · ${elapsedLabel(session.knownActiveMs)}", style = MaterialTheme.typography.labelLarge)
        WorklogActionButton(onClick = { expanded = !expanded }, modifier = Modifier.testTag("session-notes-${session.id}")) {
            Text(if (expanded) "Hide notes" else "Show notes (${notes.size})")
        }
        if (expanded) {
            if (notes.isEmpty()) Text("No notes in this session.", style = MaterialTheme.typography.bodySmall)
            notes.forEach { note -> NoteCard(note, data) { openNote(note.id) } }
        }
    }
}

@Composable internal fun CalendarGrid(month: String, counts: Map<String, Int>, select: (String) -> Unit) {
    val offset = dateWeekday(month) - 1; val days = monthDays(month); val cells = ((offset + days + 6) / 7) * 7
    val fontScale = LocalDensity.current.fontScale
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row { listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday").forEach { day -> Text(day.take(1), Modifier.weight(1f).semantics { contentDescription = day }, textAlign = androidx.compose.ui.text.style.TextAlign.Center, style = MaterialTheme.typography.labelMedium) } }
        repeat(cells / 7) { week -> Row {
            repeat(7) { column -> val day = week * 7 + column - offset + 1
                Box(Modifier.weight(1f).height((58 * fontScale.coerceAtLeast(1f)).dp), contentAlignment = Alignment.Center) {
                    if (day in 1..days) {
                        val date = month.take(7) + "-" + day.toString().padStart(2, '0'); val count = counts[date] ?: 0
                        WorklogActionButton(onClick = { select(date) }, contentPadding = PaddingValues(0.dp), modifier = Modifier.fillMaxSize().semantics { contentDescription = "Open entries for $date"; stateDescription = "$count matching records" }) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) { Text(day.toString()); Text(if (count > 0) "•" else " ", style = MaterialTheme.typography.labelSmall) }
                        }
                    }
                }
            }
        } }
    }
}
