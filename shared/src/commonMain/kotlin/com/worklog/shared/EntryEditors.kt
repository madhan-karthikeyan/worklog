package com.worklog.shared
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
@Composable internal fun DetailField(label: String, value: String, emptyHint: String? = null, change: (String) -> Unit) {
    OutlinedTextField(
        value,
        change,
        label = { Text(label) },
        placeholder = emptyHint?.let { hint -> { Text(hint, color = MaterialTheme.colorScheme.onSurfaceVariant) } },
        modifier = Modifier.fillMaxWidth(),
    )
}
@Composable internal fun Choice(label: String, value: String, options: List<String>, subtle: Boolean = true, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box { WorklogActionButton(onClick = { expanded = true }, subtle = subtle) { Text("$label: ${choiceLabel(value)}") }; DropdownMenu(expanded, { expanded = false }) { options.forEach { option -> DropdownMenuItem(text = { Text(choiceLabel(option)) }, onClick = { select(option); expanded = false }) } } }
}
@Composable internal fun ProjectEditor(project: ProjectRow?, prefs: Map<String, String>, dismiss: () -> Unit, save: (String, String, String, String) -> Unit) {
    var name by rememberSaveable(project?.id) { mutableStateOf(project?.name.orEmpty()) }; var description by rememberSaveable(project?.id) { mutableStateOf(project?.description.orEmpty()) }
    val initialColor = project?.accent(prefs) ?: stableAccent("new-project")
    val initialIcon = project?.icon(prefs) ?: "Projects"
    var hex by rememberSaveable(project?.id) { mutableStateOf(prefs["projectColor:${project?.id}"] ?: colorHex(initialColor)) }
    var icon by rememberSaveable(project?.id) { mutableStateOf(initialIcon) }
    val parsed = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { it or 0xff000000L }
    val guardedDismiss = rememberEditorDismiss(name != project?.name.orEmpty() || description != project?.description.orEmpty() || parsed != accentCode(initialColor) || icon != initialIcon, dismiss = dismiss)
    AlertDialog(onDismissRequest = guardedDismiss, title = { Text(if (project == null) "New project" else "Edit project") }, text = { Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        DetailField("Name", name) { name = it }
        DetailField("Description (optional)", description) { description = it }
        ProjectIconPicker(icon) { icon = it }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            worklogAccentColors.forEachIndexed { index, color ->
                val colorValue = accentHex(color)
                AccentChoice(worklogAccentNames[index], color, hex.equals(colorValue, true)) { hex = colorValue }
            }
        }
        OutlinedTextField(hex, { hex = it }, label = { Text("Project colour · hex RRGGBB") }, singleLine = true, isError = parsed == null, modifier = Modifier.fillMaxWidth())
        parsed?.let { TypePill(name.ifBlank { "Project preview" }, it) }
    } }, confirmButton = { WorklogActionButton(onClick = { save(name, description, requireNotNull(parsed).toString(16).takeLast(6), icon) }, enabled = name.isNotBlank() && parsed != null) { Text("Save") } }, dismissButton = { WorklogActionButton(onClick = guardedDismiss) { Text("Cancel") } })
}

private fun choiceLabel(value: String) = when(value) { "EXACT" -> "Explicit"; "APPROXIMATE" -> "Estimated"; "UNCERTAIN" -> "Uncertain"; "" -> "Unknown"; else -> value.lowercase().replaceFirstChar { it.uppercase() } }
