package com.worklog.shared

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

internal fun WorkTimeTotals.value(source: String): Long = when (source) {
    "Timer" -> timerMs / 1000
    "Manual exact" -> manualExactSeconds
    else -> estimatedSeconds
}

/** All chart values and drill-down identifiers come from the authoritative time projection. */
@Composable internal fun TimeInsightCharts(data: JournalData, from: String, to: String, project: String?, openTime: (String) -> Unit, openSession: (String) -> Unit) {
    var source by rememberSaveable { mutableStateOf("Timer") }
    var chart by rememberSaveable { mutableStateOf("Bars") }
    var selected by rememberSaveable(from, to, project) { mutableStateOf<String?>(null) }
    var drill by remember { mutableStateOf<TimeInsightDrillDown?>(null) }
    val insights = data.timeInsights(TimeInsightScope(from, to, project))
    val dates = daysInRange(from, to, 367).take(366)
    val byDate = insights.days.associateBy { it.date }
    val values = dates.map { byDate[it]?.totals?.value(source) ?: 0L }
    val maximum = (values.maxOrNull() ?: 0L).coerceAtLeast(60)
    val accent = timeChartColor(source)
    QuietCard(glass = true) {
        Text("Recorded work time", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(minutesLabel(insights.totals.value(source)), style = MaterialTheme.typography.displaySmall, modifier = Modifier.testTag("insights-time-total"))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Timer", "Manual exact", "Estimates").forEach { name -> WorklogFilterChip(source == name, { source = name }, label = { Text(name) }) }
        }
        Text("$from — $to", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) { listOf("Bars", "Line", "Pie", "Heatmap").forEach { name -> WorklogFilterChip(chart == name, { chart = name }, label = { Text(name) }) } }
        if (chart != "Pie") Text("Hours per day", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (chart == "Pie") TimePieChart(insights, data, source) { drill = it }
        if (chart == "Line") {
            Row(verticalAlignment = androidx.compose.ui.Alignment.Top) {
                InsightYAxis(maximum, 120.dp)
                val grid = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)
                Canvas(Modifier.weight(1f).height(120.dp).semantics { contentDescription = "$source daily trend from 0 to ${minutesLabel(maximum)}." }) {
                    val widthStep = size.width / (values.size - 1).coerceAtLeast(1)
                    listOf(6f, size.height / 2, size.height - 6).forEach { y -> drawLine(grid, Offset(0f, y), Offset(size.width, y), 1.dp.toPx()) }
                    val points = values.mapIndexed { index, value -> Offset(index * widthStep, size.height - 6 - (size.height - 12) * value.toFloat() / maximum) }
                    points.zipWithNext().forEach { (a,b) -> drawLine(accent, a, b, 2.dp.toPx(), StrokeCap.Round) }
                    points.forEach { drawCircle(accent, 3.dp.toPx(), it) }
                }
            }
        }
        if (chart == "Heatmap") CalendarTimeHeatmap(dates, values, maximum, source, selected) { selected = it }
        else if (chart != "Pie") Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
            if (chart == "Bars") InsightYAxis(maximum, 100.dp)
            Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                dates.forEachIndexed { index, day ->
                    val value = values[index]
                    val fraction by animateFloatAsState(value.toFloat() / maximum, tween(220))
                    Column(Modifier.width(48.dp).clickable { selected = day }.semantics(mergeDescendants = true) { contentDescription = "$day, $source, ${minutesLabel(value)}. ${if (byDate[day] == null) "No recorded time; work unknown." else "Show sources."}" }.padding(vertical = 4.dp), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                        if (chart == "Bars") Box(Modifier.height(100.dp).fillMaxWidth(), contentAlignment = androidx.compose.ui.Alignment.BottomCenter) {
                            Box(Modifier.width(18.dp).height((if (value > 0) (fraction * 92).coerceAtLeast(4f) else 2f).dp).background(accent.copy(alpha = if (value > 0) .94f else .2f), RoundedCornerShape(10.dp)))
                        }
                        if (chart == "Heatmap") {
                            val fraction by animateFloatAsState(value.toFloat() / maximum, tween(220), label = "heatmap-$day")
                            val intensity = if (value == 0L) .08f else .22f + .68f * fraction
                            Box(Modifier.size(36.dp).background(lerp(MaterialTheme.colorScheme.surfaceContainerLow, accent, intensity), RoundedCornerShape(10.dp)))
                        }
                        Text(day.takeLast(2), style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        if (dates.size >= 366) Text("Chart limited to the first 366 days. Narrow the range for detail.", style = MaterialTheme.typography.bodySmall)
        selected?.takeIf { chart != "Pie" }?.let { day ->
            val row = byDate[day]
            Text("$day · ${minutesLabel(row?.totals?.value(source) ?: 0)} $source", style = MaterialTheme.typography.titleSmall)
            if (row != null) WorklogActionButton(onClick = { drill = row.drillDown }) { Text("View time sources") }
        }
        Text("Timer, manual exact and estimates stay separate. Empty dates mean no recorded time; work may be unrecorded. Activity durations are excluded.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (chart != "Pie" && insights.days.isNotEmpty()) listOf("By project" to insights.projects, "By work item" to insights.workItems, "By work type" to insights.workTypes).forEach { (heading, buckets) ->
        QuietCard {
            SectionTitle(heading)
            val ordered = buckets.filter { it.totals.value(source) > 0 }.sortedByDescending { it.totals.value(source) }
            if (ordered.isEmpty()) Text("No ${source.lowercase()} recorded in this range.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            ordered.forEach { bucket ->
                val seconds = bucket.totals.value(source)
                Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)).clickable { drill = bucket.drillDown }.padding(12.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    val bucketColor = when (heading) {
                        "By project" -> data.projects.find { it.id == bucket.id }?.accent(data.preferences) ?: stableAccent(bucket.label)
                        "By work type" -> data.types.find { it.id == bucket.id }?.let { androidx.compose.ui.graphics.Color(it.color.toInt()) } ?: stableAccent(bucket.label)
                        else -> stableAccent("item:${bucket.id ?: bucket.label}")
                    }
                    Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = bucketColor) { Spacer(Modifier.size(10.dp)) }
                        Text(bucket.label + if (bucket.archived) " · archived" else "", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        Text(minutesLabel(seconds), style = MaterialTheme.typography.labelLarge, color = bucketColor)
                    }
                    LinearProgressIndicator(progress = { (seconds.toFloat() / insights.totals.value(source).coerceAtLeast(1)).coerceIn(0f, 1f) }, color = bucketColor, trackColor = MaterialTheme.colorScheme.surfaceContainerHighest, modifier = Modifier.fillMaxWidth().height(4.dp))
                }
            }
        }
    }
    drill?.let { detail -> DetailWindow("Time sources", { drill = null }) {
        Text("${detail.scope.from} — ${detail.scope.to}", style = MaterialTheme.typography.bodySmall)
        Text("Source records can extend beyond this chart range. The chart counts only matching recorded time.", style = MaterialTheme.typography.bodySmall)
        detail.sessionIds.filter { source == "Timer" }.forEach { id -> data.sessions.find { it.id == id }?.let { session ->
            WorklogActionButton(onClick = { drill = null; openSession(id) }) { Text("Timer · ${localDate(session.startedAt)} · ${data.workItemName(session.workItemId) ?: data.projectName(session.projectId) ?: "Unassigned"}") }
        } }
        detail.manualTimeIds.forEach { id -> data.manualTimes.find { it.id == id && !it.deleted && it.source == (if (source == "Manual exact") "MANUAL_EXACT" else if (source == "Estimates") "USER_ESTIMATE" else "NONE") }?.let { entry ->
            WorklogActionButton(onClick = { drill = null; openTime(id) }) { Text("${entry.workDate} · ${minutesLabel(entry.durationSeconds)} · ${if (entry.source == "USER_ESTIMATE") "estimate" else "manual exact"}") }
        } }
    } }
}

@Composable private fun InsightYAxis(maximum: Long, height: androidx.compose.ui.unit.Dp) {
    Column(
        Modifier.width(58.dp).height(height).testTag("insights-y-axis").semantics { contentDescription = "Y-axis scale: 0 to ${minutesLabel(maximum)}" },
        verticalArrangement = Arrangement.SpaceBetween,
        horizontalAlignment = androidx.compose.ui.Alignment.End,
    ) {
        Text(minutesLabel(maximum), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(minutesLabel(maximum / 2), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text("0 min", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Calendar-aligned weeks: Monday at top. Every date retains a full 48dp target. */
@Composable private fun CalendarTimeHeatmap(dates: List<String>, values: List<Long>, maximum: Long, source: String, selected: String?, choose: (String) -> Unit) {
    val offset = dates.firstOrNull()?.let { dateWeekday(it) - 1 } ?: 0
    val weeks = (offset + dates.size + 6) / 7
    val accent = timeChartColor(source)
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
        Column { listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { day -> Box(Modifier.width(36.dp).height(48.dp), contentAlignment = androidx.compose.ui.Alignment.Center) { Text(day.take(1), style = MaterialTheme.typography.labelSmall) } } }
        repeat(weeks) { week -> Column {
            repeat(7) { weekday ->
                val index = week * 7 + weekday - offset
                if (index !in dates.indices) Spacer(Modifier.size(48.dp))
                else {
                    val day = dates[index]; val value = values[index]
                    val fraction by animateFloatAsState(value.toFloat() / maximum, tween(220), label = "calendar-heatmap-$day")
                    val intensity = if (value == 0L) .08f else .22f + .68f * fraction
                    val cellColor = lerp(MaterialTheme.colorScheme.surfaceContainerLow, accent, intensity)
                    Box(Modifier.size(48.dp).clickable { choose(day) }.semantics { contentDescription = "$day, $source, ${minutesLabel(value)}. Show sources." }, contentAlignment = androidx.compose.ui.Alignment.Center) {
                        Surface(shape = RoundedCornerShape(9.dp), color = cellColor, border = if (selected == day) androidx.compose.foundation.BorderStroke(2.dp, accent) else null) {
                            Box(Modifier.size(32.dp), contentAlignment = androidx.compose.ui.Alignment.Center) {
                                Text(day.takeLast(2), color = if (cellColor.luminance() > .179f) Color.Black else Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            }
        } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        Text("Less", style = MaterialTheme.typography.labelSmall)
        listOf(.12f, .35f, .6f, .9f).forEach { intensity ->
            Box(Modifier.size(16.dp).background(lerp(MaterialTheme.colorScheme.surfaceContainerLow, accent, intensity), RoundedCornerShape(4.dp)))
        }
        Text("More recorded time", style = MaterialTheme.typography.labelSmall)
    }
    Text("Calendar weeks · Monday to Sunday", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
