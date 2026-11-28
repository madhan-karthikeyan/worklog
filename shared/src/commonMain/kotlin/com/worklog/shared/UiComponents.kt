package com.worklog.shared

import androidx.compose.foundation.background
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity

@Composable internal fun SectionTitle(title: String, action: String? = null, onAction: () -> Unit = {}) {
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        if (action != null && !action.startsWith("New ") && maxWidth < (320 * fontScale).dp) Column {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            WorklogActionButton(onClick = onAction) { Text(action) }
        } else Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            if (action?.startsWith("New ") == true) WorklogIconAction(action, "Add", onClick = onAction)
            else if (action != null) WorklogActionButton(onClick = onAction) { Text(action) }
        }
    }
}
internal val LocalDockClearance = staticCompositionLocalOf { 0.dp }
internal val LocalSoftActions = staticCompositionLocalOf { true }

@Composable internal fun QuietCard(glass: Boolean = true, content: @Composable ColumnScope.() -> Unit) {
    val body: @Composable () -> Unit = {
        Column(Modifier.padding(WorklogDesign.spaceMedium), verticalArrangement = Arrangement.spacedBy(8.dp), content = content)
    }
    if (glass) GlassSurface(Modifier.fillMaxWidth().animateContentSize(tween(180)), content = body)
    else Surface(shape = RoundedCornerShape(WorklogDesign.cardRadius), color = MaterialTheme.colorScheme.surfaceContainerLow, modifier = Modifier.fillMaxWidth().animateContentSize(tween(180)), content = body)
}

/** Static frosted material: translucent tonal layers, no content blur or continuous animation. */
@Composable internal fun GlassSurface(modifier: Modifier = Modifier, dock: Boolean = false, accent: Color? = null, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val dark = colors.background.luminance() < .5f
    val shape = RoundedCornerShape(if (dock) WorklogDesign.dockRadius else WorklogDesign.cardRadius)
    val base = colors.surfaceContainer
    val tint = accent ?: colors.primary
    // The dock gets a slightly denser frosted layer so scrolling text beneath it
    // is softened visually without blurring the dock's icons or labels.
    val material = Brush.linearGradient(listOf(
        lerp(base, tint, if (dock) .09f else .035f).copy(alpha = if (dock) .93f else .96f),
        colors.surfaceContainerLow.copy(alpha = if (dock) .91f else .94f),
        lerp(base, tint, .025f).copy(alpha = if (dock) .94f else .97f)))
    val edge = Brush.linearGradient(listOf(
        Color.White.copy(alpha = if (dark) .2f else .9f),
        colors.outlineVariant.copy(alpha = .2f),
        tint.copy(alpha = .16f)))
    // No rectangular shadow layer around a floating rounded dock.
    val panel = modifier.background(material, shape)
    if (onClick != null) Surface(onClick = onClick, modifier = panel, shape = shape, color = Color.Transparent,
        border = BorderStroke(1.dp, edge), shadowElevation = 0.dp, content = content)
    else Surface(modifier = panel, shape = shape, color = Color.Transparent,
        border = BorderStroke(1.dp, edge), shadowElevation = 0.dp, content = content)
}

@Composable internal fun EmptyMessage(title: String, text: String) {
    Column(Modifier.fillMaxWidth().padding(vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium); Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
@Composable internal fun ProjectChoice(projects: List<ProjectRow>, selected: String?, choose: (String?) -> Unit, all: Boolean = false, modifier: Modifier = Modifier, prefs: Map<String, String> = emptyMap()) {
    var expanded by remember { mutableStateOf(false) }
    val project = projects.find { it.id == selected }
    val accent = project?.accent(prefs) ?: MaterialTheme.colorScheme.primary
    val label = project?.name ?: if (all && selected == null) "All projects" else "No project"
    Box(modifier) { OutlinedButton(
        onClick = { expanded = true },
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = accentSurface(accent), contentColor = accent),
        border = BorderStroke(1.5.dp, accent),
    ) { ChoiceLabel(label, accent) }
        DropdownMenu(expanded, { expanded = false }) {
            if (all) DropdownMenuItem(text = { Text("All projects") }, onClick = { choose(null); expanded = false })
            DropdownMenuItem(text = { Text("No project") }, onClick = { choose(if (all) "UNASSIGNED" else null); expanded = false })
            projects.filter { it.status == "ACTIVE" || all || it.id == selected }.forEach { p ->
                DropdownMenuItem(text = { ChoiceLabel(p.name + if (p.status == "ARCHIVED") " · archived" else "", p.accent(prefs)) }, onClick = { choose(p.id); expanded = false })
            }
        }
    }
}
@Composable internal fun WorkTypeChoice(types: List<WorkTypeRow>, selected: String?, choose: (String?) -> Unit, all: Boolean = false, label: String = "Work type", modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    val type = types.find { it.id == selected }
    val accent = type?.let { Color(it.color.toInt()) } ?: MaterialTheme.colorScheme.primary
    val choiceLabel = type?.name ?: if (all && selected == "UNLABELLED") "No $label" else if (all) "All work types" else label
    Box { OutlinedButton(
        onClick = { expanded = true },
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.outlinedButtonColors(containerColor = accentSurface(accent), contentColor = accent),
        border = BorderStroke(1.5.dp, accent),
    ) { ChoiceLabel(choiceLabel, accent) }
        DropdownMenu(expanded, { expanded = false }) {
            DropdownMenuItem(text = { Text(if (all) "All work types" else "No $label") }, onClick = { choose(null); expanded = false })
            if (all) DropdownMenuItem(text = { Text("No work type") }, onClick = { choose("UNLABELLED"); expanded = false })
            types.filter { !it.archived || all || it.id == selected }.forEach { item ->
                DropdownMenuItem(text = { ChoiceLabel(item.name + if (item.archived) " · archived" else "", Color(item.color.toInt())) }, onClick = { choose(item.id); expanded = false })
            }
        }
    }
}
@Composable private fun ChoiceLabel(label: String, accent: Color) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Surface(shape = CircleShape, color = accent, modifier = Modifier.size(9.dp)) {}
        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
@Composable internal fun WorklogFilterChip(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    label: @Composable () -> Unit,
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = label,
        modifier = modifier,
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ),
        border = BorderStroke(
            if (selected) 1.5.dp else 1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        ),
    )
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun CaptureTagChoices(tags: List<TagRow>, selected: Set<String>, choose: (String) -> Unit, prefs: Map<String, String>) {
    if (tags.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        tags.forEach { tag ->
            val accent = parseAccent(prefs["tagColor:${tag.id}"], tag.name)
            val isSelected = tag.id in selected
            FilterChip(
                selected = isSelected,
                onClick = { choose(tag.id) },
                label = { Text("#${tag.name}") },
                colors = FilterChipDefaults.filterChipColors(
                    containerColor = accent.copy(alpha = .1f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow),
                    labelColor = accent,
                    selectedContainerColor = accent.copy(alpha = .24f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow),
                    selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                ),
                border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) accent else accent.copy(alpha = .7f)),
            )
        }
    }
}
internal fun workTypeTint(color: Long): Color = Color(color.toInt()).copy(alpha = .15f)
internal val worklogAccentColors = listOf(
    0xff3976b8L, 0xff27856fL, 0xffb36b25L, 0xff9a5bb5L,
    0xffc04e55L, 0xff428d9fL, 0xff728b32L, 0xff5d6fb4L,
    0xffc14f78L, 0xff598b57L, 0xffa7832dL, 0xff677d9aL,
)
internal val worklogAccentNames = listOf("Blue", "Teal", "Amber", "Violet", "Coral", "Aqua", "Olive", "Indigo", "Rose", "Forest", "Gold", "Slate")
@Composable internal fun AccentChoice(name: String, color: Long, selected: Boolean, choose: () -> Unit) {
    WorklogFilterChip(selected, choose, label = {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(shape = CircleShape, color = Color(color.toInt()), modifier = Modifier.size(12.dp)) {}
            Text(name)
        }
    })
}
internal fun stableAccent(key: String): Color = Color(worklogAccentColors[(key.hashCode() and Int.MAX_VALUE) % worklogAccentColors.size].toInt())
internal fun parseAccent(value: String?, fallbackKey: String): Color {
    val parsed = value?.removePrefix("#")?.takeIf { it.length == 6 }?.toLongOrNull(16)
    return parsed?.let { Color((it or 0xff000000L).toInt()) } ?: stableAccent(fallbackKey)
}
internal fun accentHex(value: Long) = value.toString(16).takeLast(6).padStart(6, '0')
internal fun colorHex(color: Color) = (color.toArgb().toLong() and 0xffffffffL).toString(16).takeLast(6)
internal fun accentCode(color: Color) = color.toArgb().toLong() and 0xffffffffL
internal fun ProjectRow.accent(prefs: Map<String, String>) = parseAccent(prefs["projectColor:$id"], id)
internal fun ProjectRow.icon(prefs: Map<String, String>) = projectIconName(prefs["projectIcon:$id"])
internal val projectIconChoices = listOf("briefcase-business", "database", "chart-no-axes-combined", "graduation-cap", "book-open", "code", "workflow", "brain-circuit", "zap", "folder")
internal fun projectIconName(value: String?) = when (value) {
    "Briefcase", "briefcase-business" -> "briefcase-business"
    "Database", "database" -> "database"
    "Insights", "chart-no-axes-combined" -> "chart-no-axes-combined"
    "Science", "graduation-cap" -> "graduation-cap"
    "Book", "Journal", "book-open" -> "book-open"
    "Code", "Terminal", "code" -> "code"
    "Globe", "Rocket", "workflow" -> "workflow"
    "brain-circuit" -> "brain-circuit"
    "Coffee", "Timer", "Music", "zap" -> "zap"
    "Palette" -> "chart-no-axes-combined"
    "Projects", "Star", "folder", null -> "folder"
    else -> "folder"
}
internal fun JournalData.tagAccent(name: String): Color {
    val tag = tags.find { it.name.equals(name, true) }
    return parseAccent(tag?.let { preferences["tagColor:${it.id}"] }, name)
}
@Composable internal fun accentSurface(color: Color) = color.copy(alpha = .13f).compositeOver(MaterialTheme.colorScheme.surfaceContainerLow)
@Composable internal fun TypePill(name: String, color: Long? = null) {
    Surface(color = if (color == null) MaterialTheme.colorScheme.surfaceContainerHighest else workTypeTint(color), shape = RoundedCornerShape(8.dp)) {
        Text(name, Modifier.padding(horizontal = 8.dp, vertical = 4.dp), style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ActivityCard(a: ActivityRow, data: JournalData, open: () -> Unit) {
    val d = a.details(); val m = data.meta(a)
    GlassSurface(onClick = open, modifier = Modifier.fillMaxWidth().testTag("activity-${a.id}")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            val accent = stableAccent(a.id)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(shape = RoundedCornerShape(8.dp), color = accent.copy(alpha = .17f)) {
                    Icon(remember { navIcon("Journal") }, null, Modifier.padding(6.dp).size(18.dp), tint = accent)
                }
                Text(data.title(a), style = MaterialTheme.typography.titleSmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (m.pinned) Text("Pinned", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                data.projects.find { it.id == a.projectId }?.let { TypePill(it.name, accentCode(it.accent(data.preferences))) }; data.type(a)?.let { TypePill(it.name, it.color) }; data.workItemName(data.workItemId(a))?.let { TypePill(it) }
                d.tags.take(3).forEach { TypePill("#$it", accentCode(data.tagAccent(it))) }
            }
            Text(listOfNotNull("Added ${localTimeLabel(a.createdAt)}", a.durationSeconds?.let { "${minutesLabel(it)} · ${if (a.durationQualifier == "EXACT") "explicit" else if (a.durationQualifier == "APPROXIMATE") "estimated" else "uncertain"}" }, if (d.blockers.isNotBlank() && !m.blockerResolved) "Blocker" else null, if (d.outcome.isNotBlank()) "Outcome" else null, if (d.evidence.isNotBlank() || data.attachments.any { it.activityId == a.id }) "Evidence" else null).joinToString(" · "), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (a.stale) Text("Note revised · review needed", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
        }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun NoteCard(n: RawNoteRow, data: JournalData, open: () -> Unit) {
    val context = data.contexts.find { it.noteId == n.id }
    GlassSurface(onClick = open, modifier = Modifier.fillMaxWidth().testTag("note-${n.id}")) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Text(data.noteTitle(n), style = MaterialTheme.typography.bodyMedium, maxLines = 3, overflow = TextOverflow.Ellipsis)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) { data.projects.find { it.id == context?.projectId }?.let { TypePill(it.name, accentCode(it.accent(data.preferences))) }; data.workItemName(context?.workItemId)?.let { TypePill(it) }; data.types.find { it.id == context?.workTypeId }?.let { TypePill(it.name, it.color) }; data.noteTagNames(n).forEach { TypePill("#$it", accentCode(data.tagAccent(it))) } }
            Text("${localTimeLabel(n.createdAt)} · ${data.reviewStatus(n)}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val progress = remember(n.currentRevisionId, data.runs, data.activities, data.reviewDecisions) { data.run(n)?.takeIf { it.status in listOf("READY", "APPROVED", "REVIEWED") }?.let { run -> runCatching { data.extractionReviewProgress(run.id) }.getOrNull() } }
            if (progress != null && progress.saved + progress.skipped > 0) Text(reviewProgressText(progress), style = MaterialTheme.typography.bodySmall)
            if (data.noteFiles(n).isNotEmpty()) Text("${data.noteFiles(n).size} attachments · ${data.noteFiles(n).first().name}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
        }
    }
}
@Composable internal fun BreakdownRow(label: String, count: Int, max: Int, subtitle: String? = null, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)).clickable(onClick = onClick).padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Row { Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium); Text(count.toString(), style = MaterialTheme.typography.labelLarge) }
        LinearProgressIndicator(progress = { (count.toFloat() / max.coerceAtLeast(1)).coerceIn(0f, 1f) }, modifier = Modifier.fillMaxWidth().height(5.dp))
        subtitle?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}
internal fun navIcon(name: String, strokeWidth: Float = 1.7f): ImageVector = ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
    projectGlyphPaths[name]?.let { svg ->
        addPath(pathData = androidx.compose.ui.graphics.vector.PathParser().parsePathString(svg).toNodes(),
            fill = null, stroke = androidx.compose.ui.graphics.SolidColor(Color.Black),
            strokeLineWidth = strokeWidth, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round,
            strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round)
        return@apply
    }
    path(fill = if (name == "StarFilled") androidx.compose.ui.graphics.SolidColor(Color.White) else null, stroke = androidx.compose.ui.graphics.SolidColor(Color.Black), strokeLineWidth = strokeWidth, strokeLineCap = androidx.compose.ui.graphics.StrokeCap.Round, strokeLineJoin = androidx.compose.ui.graphics.StrokeJoin.Round) {
        when(name) {
            "Timer" -> { moveTo(9f, 2f); lineTo(15f, 2f); moveTo(12f, 2f); lineTo(12f, 5f); moveTo(18f, 5f); lineTo(20f, 3f); moveTo(21f, 13f); arcToRelative(9f, 9f, 0f, true, true, -18f, 0f); arcToRelative(9f, 9f, 0f, true, true, 18f, 0f); moveTo(12f, 8f); lineTo(12f, 13f); lineTo(15f, 15f) }
            "Edit" -> { moveTo(4f, 16f); lineTo(16f, 4f); quadTo(17f, 3f, 18f, 4f); lineTo(20f, 6f); quadTo(21f, 7f, 20f, 8f); lineTo(8f, 20f); lineTo(3f, 21f); close(); moveTo(14f, 6f); lineTo(18f, 10f) }
            "Delete" -> { moveTo(4f, 6f); lineTo(20f, 6f); moveTo(9f, 6f); lineTo(9f, 3f); lineTo(15f, 3f); lineTo(15f, 6f); moveTo(6f, 6f); lineTo(7f, 21f); lineTo(17f, 21f); lineTo(18f, 6f); moveTo(10f, 10f); lineTo(10f, 17f); moveTo(14f, 10f); lineTo(14f, 17f) }
            "Archive" -> { moveTo(3f, 4f); lineTo(21f, 4f); lineTo(21f, 8f); lineTo(3f, 8f); close(); moveTo(5f, 8f); lineTo(5f, 21f); lineTo(19f, 21f); lineTo(19f, 8f); moveTo(10f, 12f); lineTo(14f, 12f) }
            "Add" -> { moveTo(12f, 4f); lineTo(12f, 20f); moveTo(4f, 12f); lineTo(20f, 12f) }
            "Up" -> { moveTo(12f, 20f); lineTo(12f, 4f); moveTo(5f, 11f); lineTo(12f, 4f); lineTo(19f, 11f) }
            "Down" -> { moveTo(12f, 4f); lineTo(12f, 20f); moveTo(5f, 13f); lineTo(12f, 20f); lineTo(19f, 13f) }
            "Close" -> { moveTo(5f, 5f); lineTo(19f, 19f); moveTo(19f, 5f); lineTo(5f, 19f) }
            "Home" -> { moveTo(3f, 11f); lineTo(12f, 3f); lineTo(21f, 11f); moveTo(5f, 9f); lineTo(5f, 21f); lineTo(19f, 21f); lineTo(19f, 9f); moveTo(9f, 21f); lineTo(9f, 14f); lineTo(15f, 14f); lineTo(15f, 21f) }
            "Journal" -> { moveTo(7f, 3f); lineTo(19f, 3f); quadTo(21f, 3f, 21f, 5f); lineTo(21f, 19f); quadTo(21f, 21f, 19f, 21f); lineTo(7f, 21f); quadTo(4f, 21f, 4f, 18f); lineTo(4f, 6f); quadTo(4f, 3f, 7f, 3f); close(); moveTo(7f, 3f); lineTo(7f, 21f); moveTo(8f, 8f); lineTo(17f, 8f); moveTo(8f, 12f); lineTo(17f, 12f); moveTo(8f, 16f); lineTo(14f, 16f) }
            "Projects" -> { moveTo(3f, 6f); lineTo(10f, 6f); lineTo(12f, 8f); lineTo(21f, 8f); lineTo(21f, 20f); lineTo(3f, 20f); close() }
            "Insights" -> { moveTo(4f, 20f); lineTo(4f, 12f); moveTo(10f, 20f); lineTo(10f, 4f); moveTo(16f, 20f); lineTo(16f, 9f); moveTo(22f, 20f); lineTo(22f, 2f) }
            "Pause" -> { moveTo(8f, 5f); lineTo(8f, 19f); moveTo(16f, 5f); lineTo(16f, 19f) }
            "Play" -> { moveTo(7f, 4f); lineTo(19f, 12f); lineTo(7f, 20f); close() }
            "Stop" -> { moveTo(6f, 6f); lineTo(18f, 6f); lineTo(18f, 18f); lineTo(6f, 18f); close() }
            "Star", "StarFilled" -> { moveTo(12f, 3f); lineTo(14.8f, 8.7f); lineTo(21f, 9.6f); lineTo(16.5f, 14f); lineTo(17.6f, 20.5f); lineTo(12f, 17.4f); lineTo(6.4f, 20.5f); lineTo(7.5f, 14f); lineTo(3f, 9.6f); lineTo(9.2f, 8.7f); close() }
            "Code" -> { moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f); moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f); moveTo(14f, 4f); lineTo(10f, 20f) }
            "Book" -> { moveTo(4f, 4f); lineTo(12f, 6f); lineTo(20f, 4f); lineTo(20f, 20f); lineTo(12f, 22f); lineTo(4f, 20f); close(); moveTo(12f, 6f); lineTo(12f, 22f) }
            else -> { moveTo(4f, 6f); lineTo(20f, 6f); moveTo(4f, 12f); lineTo(20f, 12f); moveTo(4f, 18f); lineTo(20f, 18f); moveTo(8f, 3f); lineTo(8f, 9f); moveTo(16f, 9f); lineTo(16f, 15f); moveTo(10f, 15f); lineTo(10f, 21f) }
        }
    }
}.build()

/** Compact secondary actions always retain their full accessibility name. */
@Composable internal fun WorklogIconAction(name: String, icon: String, destructive: Boolean = false, selected: Boolean = false, onClick: () -> Unit) {
    val activeStar = selected && icon == "Star"
    IconButton(onClick = onClick) {
        Icon(remember(icon, activeStar) { navIcon(if (activeStar) "StarFilled" else icon) }, name,
            tint = if (destructive) MaterialTheme.colorScheme.error else if (activeStar) Color.Unspecified else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(21.dp))
    }
}

@Composable internal fun SettingsHeading(title: String, icon: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(shape = RoundedCornerShape(50), color = MaterialTheme.colorScheme.surfaceContainerHighest) {
            Icon(remember(icon) { navIcon(icon) }, null, Modifier.padding(9.dp).size(18.dp))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
    }
}

@Composable internal fun SettingsLink(title: String, supporting: String, action: () -> Unit) {
    Surface(onClick = action, color = MaterialTheme.colorScheme.surfaceContainerHigh, contentColor = MaterialTheme.colorScheme.onSurface, border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = .45f)), shape = MaterialTheme.shapes.medium) {
        Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.bodyLarge)
                Text(supporting, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable internal fun DetailMetric(label: String, value: String, supporting: String? = null) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.headlineMedium)
        supporting?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

@Composable internal fun WorklogActionButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, contentPadding: PaddingValues = PaddingValues(horizontal = 14.dp, vertical = 10.dp), subtle: Boolean = LocalSoftActions.current, content: @Composable RowScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val container = if (subtle) colors.primary.copy(alpha = .08f).compositeOver(colors.surfaceContainerHigh) else Color.White
    val foreground = if (subtle) colors.onSurface else Color(0xFF1D2924)
    val border = if (subtle) BorderStroke(1.dp, Brush.linearGradient(listOf(colors.onSurface.copy(alpha = .16f), colors.outlineVariant.copy(alpha = .3f), colors.primary.copy(alpha = .18f)))) else BorderStroke(1.dp, Color(0xFFD2DAD5))
    val shape = RoundedCornerShape(14.dp)
    val material = if (subtle && enabled) Modifier.background(Brush.linearGradient(listOf(lerp(container, colors.primary, .035f), container)), shape) else Modifier
    val scheme = if (subtle) colors else colors.copy(onSurface = foreground, onSurfaceVariant = Color(0xFF50635A), error = Color(0xFFB3261E))
    MaterialTheme(colorScheme = scheme) {
        OutlinedButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp).then(material), enabled = enabled,
            shape = shape, border = border,
            colors = ButtonDefaults.outlinedButtonColors(containerColor = if (subtle) Color.Transparent else container, contentColor = foreground,
                disabledContainerColor = container.copy(alpha = .35f), disabledContentColor = foreground.copy(alpha = .38f)),
            contentPadding = contentPadding, content = content)
    }
}

internal val projectGlyphPaths = mapOf(
    "briefcase-business" to "M3 7H21V21H3ZM8 7V4H16V7M3 13H21M11 11H13V15H11Z",
    "database" to "M4 6C4 1 20 1 20 6C20 11 4 11 4 6V18C4 23 20 23 20 18V6M4 12C4 17 20 17 20 12",
    "chart-no-axes-combined" to "M3 20H21M5 17V12H9V17M12 17V7H16V17M18 17V4M4 9L9 6L13 9L20 3",
    "graduation-cap" to "M2 9L12 3L22 9L12 15ZM6 12V18C10 21 14 21 18 18V12M22 9V16",
    "book-open" to "M12 6C8 3 5 3 2 4V20C6 19 9 19 12 22C15 19 18 19 22 20V4C19 3 16 3 12 6V22",
    "code" to "M8 7L3 12L8 17M16 7L21 12L16 17M14 4L10 20",
    "workflow" to "M6 4H18V9H6ZM3 16H9V21H3ZM15 16H21V21H15ZM12 9V12M6 12V16M18 12V16M6 12H18",
    "brain-circuit" to "M9 4C6 2 3 4 4 7C1 9 3 13 5 13C3 16 5 19 8 18C9 22 13 22 13 19V5C13 2 10 2 9 4ZM15 6H19V10H15ZM17 10V14M14 14H20V19H14M8 7H5M8 12H5",
    "zap" to "M13 2L4 13H11L10 22L20 9H13Z",
    "folder" to "M3 6H10L12 8H21V20H3Z",
    "Coffee" to "M4 8H16V14C16 21 4 21 4 14ZM16 9C23 8 23 16 16 15M3 22H19M7 2V5M12 2V5",
    "Terminal" to "M3 4H21V20H3ZM6 9L9 12L6 15M12 16H17",
    "Database" to "M4 6C4 1 20 1 20 6C20 11 4 11 4 6V18C4 23 20 23 20 18V6M4 12C4 17 20 17 20 12",
    "Book" to "M12 6C8 3 5 3 2 4V20C6 19 9 19 12 22C15 19 18 19 22 20V4C19 3 16 3 12 6V22",
    "Science" to "M9 2H15M10 2V9L4 19L5 22H19L20 19L14 9V2M7 15H17",
    "Globe" to "M12 2C25 2 25 22 12 22C-1 22 -1 2 12 2ZM2 12H22M12 2C5 7 5 17 12 22C19 17 19 7 12 2",
    "Briefcase" to "M3 7H21V21H3ZM8 7V3H16V7M3 13H21M11 11H13V15H11Z",
    "Rocket" to "M8 16C7 9 14 3 22 2C21 10 15 17 8 16L5 21M8 9L3 10L2 16H8V22L14 21L15 16M14 8L16 10",
    "Palette" to "M12 2C0 2 -1 22 11 22C16 22 10 16 16 16C26 17 24 2 12 2ZM6 9H6.5M10 6H10.5M16 6H16.5M19 11H19.5",
    "Music" to "M9 18V5L21 2V15C21 20 14 20 14 17C14 14 21 14 21 15M9 18C9 23 2 23 2 20C2 17 9 17 9 18",
)
internal fun projectIconLabel(icon: String) = when (projectIconName(icon)) {
    "briefcase-business" -> "Briefcase"
    "database" -> "Database"
    "chart-no-axes-combined" -> "Analytics"
    "graduation-cap" -> "Learning"
    "book-open" -> "Research"
    "code" -> "Code"
    "workflow" -> "Automation"
    "brain-circuit" -> "AI / ML"
    "zap" -> "Energy"
    else -> "Folder"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ProjectIconPicker(selected: String, choose: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    WorklogActionButton(onClick = { expanded = !expanded }) {
        Icon(remember(selected) { navIcon(selected) }, null, Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp)); Text("Icon: " + projectIconLabel(selected))
    }
    if (expanded) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        projectIconChoices.forEach { name ->
            FilterChip(selected = name == selected, onClick = { choose(name); expanded = false },
                label = { Text(projectIconLabel(name)) },
                leadingIcon = { Icon(remember(name) { navIcon(name) }, null, Modifier.size(20.dp)) })
        }
    }
}
