package com.worklog.shared

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlin.math.atan2
import kotlin.math.min

internal fun timeChartColor(source: String): Color = when (source) {
    "Timer" -> Color(0xFF477BE4)
    "Manual exact" -> Color(0xFF138D80)
    else -> Color(0xFFC38321)
}

internal data class TimePieEntry(val label: String, val seconds: Long, val sources: TimeInsightDrillDown)

/** Bound drawing and legends without hiding time: all remaining buckets become Other. */
internal fun timePieEntries(buckets: List<TimeInsightBucket>, source: String): List<TimePieEntry> {
    val entries = buckets.map { TimePieEntry(it.label, it.totals.value(source), it.drillDown) }
        .filter { it.seconds > 0 }.sortedByDescending { it.seconds }
    if (entries.size <= 20) return entries
    val rest = entries.drop(19)
    val scopes = rest.map { it.sources.scope }
    val sources = rest.first().sources.copy(
        scope = scopes.first().copy(project = scopes.map { it.project }.distinct().singleOrNull(),
            workItem = scopes.map { it.workItem }.distinct().singleOrNull(),
            workType = scopes.map { it.workType }.distinct().singleOrNull()),
        sessionIds = rest.flatMap { it.sources.sessionIds }.distinct(),
        manualTimeIds = rest.flatMap { it.sources.manualTimeIds }.distinct())
    return entries.take(19) + TimePieEntry("Other", rest.sumOf { it.seconds }, sources)
}

@Composable internal fun TimePieChart(insights: TimeInsights, data: JournalData, source: String, open: (TimeInsightDrillDown) -> Unit) {
    var group by rememberSaveable { mutableStateOf("Projects") }
    Choice("Group by", group, listOf("Projects", "Work items", "Work types")) { group = it }
    val buckets = when (group) { "Work items" -> insights.workItems; "Work types" -> insights.workTypes; else -> insights.projects }
    val entries = timePieEntries(buckets, source)
    if (entries.isEmpty()) {
        Text("No " + source.lowercase() + " time recorded in this range.", style = MaterialTheme.typography.bodyMedium)
        return
    }
    val colors = entries.map { entry ->
        when (group) {
            "Projects" -> data.projects.find { it.id == entry.sources.scope.project }?.accent(data.preferences)
            "Work types" -> data.types.find { it.id == entry.sources.scope.workType }?.let { Color(it.color.toInt()) }
            else -> null
        } ?: stableAccent(group + ":" + entry.label)
    }
    val total = entries.sumOf { it.seconds.toDouble() }
    val angles = entries.map { (it.seconds / total * 360).toFloat() }
    Canvas(Modifier.fillMaxWidth().height(200.dp).testTag("insights-pie")
        .semantics { contentDescription = source + " time by " + group.lowercase() + ". Use the labelled legend to open source records." }
        .pointerInput(entries, source, group) {
            detectTapGestures { point ->
                val radius = min(size.width, size.height) / 2f
                val dx = point.x - size.width / 2f; val dy = point.y - size.height / 2f
                if (dx * dx + dy * dy <= radius * radius) {
                    val angle = ((atan2(dy, dx) * 180 / kotlin.math.PI + 450) % 360).toFloat()
                    var boundary = 0f
                    val index = angles.indexOfFirst { boundary += it; angle < boundary }
                    if (index >= 0) open(entries[index].sources)
                }
            }
        }) {
        val diameter = min(size.width, size.height)
        val topLeft = Offset((size.width - diameter) / 2, (size.height - diameter) / 2)
        var start = -90f
        angles.forEachIndexed { index, angle ->
            drawArc(colors[index], start, angle, true, topLeft, Size(diameter, diameter))
            start += angle
        }
    }
    Text("Tap a slice or legend row to view its source records.", style = MaterialTheme.typography.bodySmall)
    entries.forEachIndexed { index, entry ->
        val percent = (entry.seconds / total * 1000).toInt() / 10.0
        Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).background(colors[index].copy(alpha = .10f), RoundedCornerShape(12.dp)).border(1.dp, colors[index].copy(alpha = .35f), RoundedCornerShape(12.dp)).clickable { open(entry.sources) }.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(color = colors[index], shape = MaterialTheme.shapes.small) { Spacer(Modifier.size(14.dp)) }
            Text(entry.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            Text(minutesLabel(entry.seconds) + " · " + percent + "%", style = MaterialTheme.typography.labelMedium)
        }
    }
    Text(source + " only · estimates and other time sources are not combined.", style = MaterialTheme.typography.bodySmall)
}
