package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun InsightsScreen(data: JournalData, open: (JournalFilter) -> Unit, openActivity: (String) -> Unit, timeHistory: (JournalFilter) -> Unit, openTime: (String) -> Unit, openSession: (String) -> Unit) {
    var range by rememberSaveable { mutableStateOf("This week") }; var anchor by rememberSaveable { mutableStateOf(today()) }; var customStart by rememberSaveable { mutableStateOf(today()) }; var customEnd by rememberSaveable { mutableStateOf(today()) }; var project by rememberSaveable { mutableStateOf<String?>(null) }
    var activityDetails by rememberSaveable { mutableStateOf(false) }
    val start = when(range) {
        "Yesterday" -> shiftDate(anchor, -1)
        "Last 7 days" -> shiftDate(anchor, -6)
        "This week" -> weekStart(anchor)
        "Last 30 days" -> shiftDate(anchor, -29)
        "This month" -> anchor.take(7) + "-01"
        "Custom" -> customStart
        else -> anchor
    }
    val end = when(range) {
        "Yesterday" -> shiftDate(anchor, -1)
        "This week" -> if (start == weekStart(today())) today() else shiftDate(start, 6)
        "This month" -> if (start.take(7) == today().take(7)) minOf(anchor, today()) else shiftDate(shiftMonth(start, 1), -1)
        "Custom" -> customEnd
        else -> anchor
    }
    val canAdvance = end < today()
    fun shiftPeriod(direction: Int) {
        when (range) {
            "This month" -> anchor = shiftMonth(anchor.take(7) + "-01", direction.toLong())
            "This week", "Last 7 days" -> anchor = shiftDate(anchor, direction * 7L)
            "Last 30 days" -> anchor = shiftDate(anchor, direction * 30L)
            "Custom" -> {
                val days = (daysInRange(customStart, customEnd, 367).size).coerceAtLeast(1).toLong() * direction
                customStart = shiftDate(customStart, days); customEnd = shiftDate(customEnd, days)
            }
            else -> anchor = shiftDate(anchor, direction.toLong())
        }
    }
    val f = JournalFilter(project = project, from = start, to = end)
    LazyColumn(modifier = Modifier.testTag("insights-scroll"), verticalArrangement = Arrangement.spacedBy(12.dp), contentPadding = PaddingValues(top = 8.dp, bottom = LocalDockClearance.current + 24.dp)) {
        item { Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Today", "Yesterday", "Last 7 days", "This week", "Last 30 days", "This month", "Custom").forEach { value -> WorklogFilterChip(range == value, { range = value; anchor = today() }, label = { Text(value) }) } } }
        item { Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            IconButton(onClick = { shiftPeriod(-1) }, modifier = Modifier.semantics { contentDescription = "Previous insights period" }) { Text("‹", style = MaterialTheme.typography.titleLarge) }
            Text("$start — $end", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            IconButton(onClick = { shiftPeriod(1) }, enabled = canAdvance, modifier = Modifier.semantics { contentDescription = "Next insights period" }) { Text("›", style = MaterialTheme.typography.titleLarge) }
        } }
        item { ProjectChoice(data.projects, project, { project = it }, true) }
        if (range == "Custom") item { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { OutlinedTextField(customStart, { customStart = it }, label = { Text("From YYYY-MM-DD") }, modifier = Modifier.weight(1f)); OutlinedTextField(customEnd, { customEnd = it }, label = { Text("To YYYY-MM-DD") }, modifier = Modifier.weight(1f)) } }
        if (!f.valid()) item { Text("Enter a valid date range.", color = MaterialTheme.colorScheme.error) }
        else {
            val rows = data.filteredActivities(f).filter { !it.stale }; val total = activityTotals(rows)
            val captures = data.notesInRange(start, end, project)
            item {
                Column(
                    modifier = Modifier.pointerInput(range, start, end) {
                        var drag = 0f
                        detectHorizontalDragGestures(
                            onDragStart = { drag = 0f },
                            onHorizontalDrag = { change, amount -> drag += amount; change.consume() },
                            onDragEnd = { if (drag > 80f) shiftPeriod(-1) else if (drag < -80f && canAdvance) shiftPeriod(1) },
                        )
                    },
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) { TimeInsightCharts(data, start, end, project, openTime, openSession) }
            }
            item { QuietCard { SectionTitle("Time entries", "Browse time", { timeHistory(f) }); WorkTimeSummary(data, start, end, project); Text("Timer, manual exact and user estimates are separate. Activity durations below are not added to these totals.", style = MaterialTheme.typography.bodySmall) } }
            item { QuietCard {
                SectionTitle("${captures.size} saved notes", "Browse notes", { open(f.copy(capturesOnly = true)) })
                Text("Notes count immediately, even without AI or metadata.", style = MaterialTheme.typography.bodySmall)
                SectionTitle("${total.count} approved activities", "View records", { open(f) })
                Text(timeSummary(total), style = MaterialTheme.typography.bodyMedium)
                Text("${rows.mapNotNull { it.projectId }.distinct().size} projects with activity", style = MaterialTheme.typography.bodySmall)
                Text("Unknown time stays unknown. Sessions are never added to activity totals.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            } }
            item { WorklogActionButton(onClick = { activityDetails = !activityDetails }) { Text(if (activityDetails) "Hide activity analytics" else "Activity analytics") } }
            if (activityDetails) {
            if (captures.isNotEmpty()) item { QuietCard {
                SectionTitle("Notes captured by day")
                val groups = captures.groupBy { localDate(it.createdAt) }; val max = groups.values.maxOf { it.size }
                groups.toSortedMap().forEach { (date, notes) -> BreakdownRow(date, notes.size, max, "Saved captures · no AI required") { open(f.copy(from = date, to = date, capturesOnly = true)) } }
            } }
            if (rows.isEmpty()) item { EmptyMessage(if (captures.isEmpty()) "Your work history starts with a note" else "Your notes are already in the journal", if (captures.isEmpty()) "Capture text or a file. AI organisation and time are optional." else "Browse saved captures now. Add time and organisation when useful; unknown time stays unknown.") }
            else {
                val byDay = rows.groupBy { it.workDate }; val days = daysInRange(start, end, 367)
                item { QuietCard { SectionTitle("Activity by day")
                    val visibleDays = days.takeLast(14)
                    if (days.size > visibleDays.size) Text("Showing the latest ${visibleDays.size} days. Browse the full range in Journal.", style = MaterialTheme.typography.bodySmall)
                    visibleDays.forEach { day -> val dayRows = byDay[day].orEmpty(); BreakdownRow(day, dayRows.size, byDay.values.maxOfOrNull { it.size } ?: 1, if (dayRows.isEmpty()) "No records · time unknown" else timeSummary(activityTotals(dayRows))) { open(f.copy(from = day, to = day)) } }
                    if (days.size > visibleDays.size) WorklogActionButton(onClick = { open(f) }) { Text("Open full range in Journal") }
                } }
                item { QuietCard { SectionTitle("Recorded duration by day")
                    val max = byDay.values.maxOf { activityTotals(it).let { t -> t.explicitSeconds + t.estimatedSeconds } }.coerceAtLeast(1)
                    byDay.toSortedMap().entries.toList().takeLast(14).forEach { (day, entries) -> val t = activityTotals(entries)
                        WorklogActionButton(onClick = { open(f.copy(from = day, to = day)) }, contentPadding = PaddingValues(0.dp)) { Text(day) }
                        if (t.explicitSeconds > 0) { Text("${minutesLabel(t.explicitSeconds)} explicit", style = MaterialTheme.typography.bodySmall); LinearProgressIndicator(progress = { (t.explicitSeconds.toFloat() / max).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth()) }
                        if (t.estimatedSeconds > 0) { Text("${minutesLabel(t.estimatedSeconds)} estimated", style = MaterialTheme.typography.bodySmall); LinearProgressIndicator(progress = { (t.estimatedSeconds.toFloat() / max).coerceIn(0f, 1f) }, color = MaterialTheme.colorScheme.tertiary, modifier = Modifier.fillMaxWidth()) }
                        if (t.unknown > 0) Text("${t.unknown} activities with unknown time", style = MaterialTheme.typography.bodySmall)
                    }
                } }
                item { QuietCard { SectionTitle("Work types")
                    val groups = rows.groupBy { data.meta(it).workTypeId }; groups.entries.sortedByDescending { it.value.size }.forEach { (id, entries) -> BreakdownRow(data.types.find { it.id == id }?.name ?: "Unlabelled", entries.size, rows.size, timeSummary(activityTotals(entries))) { open(f.copy(workType = id ?: "UNLABELLED")) } }
                } }
                item { QuietCard { SectionTitle("Projects")
                    rows.groupBy { it.projectId }.entries.sortedByDescending { it.value.size }.forEach { (id, entries) -> BreakdownRow(data.projectName(id) ?: "No project", entries.size, rows.size, timeSummary(activityTotals(entries))) { open(f.copy(project = id ?: "UNASSIGNED")) } }
                } }
                val tags = rows.flatMap { it.details().tags }.groupingBy { it.lowercase() }.eachCount()
                if (tags.isNotEmpty()) item { QuietCard {
                    SectionTitle("Tags")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        tags.entries.sortedByDescending { it.value }.take(20).forEach { (tag, count) ->
                            val tint = data.tagAccent(tag)
                            Surface(onClick = { open(f.copy(tag = tag)) }, shape = MaterialTheme.shapes.medium, color = tint.copy(alpha = .14f)) {
                                Row(Modifier.padding(horizontal = 10.dp, vertical = 7.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                    Text("#$tag", style = MaterialTheme.typography.labelLarge)
                                    Text(count.toString(), style = MaterialTheme.typography.labelSmall, color = tint)
                                }
                            }
                        }
                    }
                } }
                item { QuietCard { SectionTitle("Calendar overview"); val month = end.take(7) + "-01"; Text(month.take(7), style = MaterialTheme.typography.labelLarge); CalendarGrid(month, byDay.mapValues { it.value.size }) { day -> open(f.copy(from = day, to = day)) } } }
                val blockers = rows.filter { it.details().blockers.isNotBlank() && !data.meta(it).blockerResolved }
                if (blockers.isNotEmpty()) item { QuietCard { SectionTitle("Open blockers", "View all", { open(f.copy(blockers = true)) }); blockers.take(8).forEach { a -> WorklogActionButton(onClick = { openActivity(a.id) }) { Text(a.details().blockers) } } } }
            }
            }
        }
    }
}
