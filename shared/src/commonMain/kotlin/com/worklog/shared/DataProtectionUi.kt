package com.worklog.shared

import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@Composable internal fun LocalModelStatus(platform: PlatformServices, path: String?) {
    var checked by remember(path) { mutableStateOf(false) }
    var available by remember(path) { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(path) { available = path?.let { platform.modelAvailable(it) }; checked = true }
    Text(when {
        path == null -> "No local model selected"
        !checked -> "Checking local model…"
        available == true -> "Loaded on device · ready to organise"
        available == false -> "Model file unavailable · choose it again"
        else -> "Local model selected"
    }, style = MaterialTheme.typography.bodyMedium)
    if (path != null) {
        Text("Selected model file", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SelectionContainer { Text(path, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("model-file-path")) }
        Text("The file stays on this device. It loads into memory only while organising and is released afterwards.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable internal fun ResetDataSettings(clearRecordedData: suspend () -> String?) {
    var confirming by rememberSaveable { mutableStateOf(false) }
    var result by rememberSaveable { mutableStateOf<String?>(null) }
    QuietCard {
        SettingsHeading("Start from scratch", "Delete")
        Text("Remove saved notes, activities, sessions, projects and imported attachments. Keep work types, tags, templates, model and app settings.", style = MaterialTheme.typography.bodySmall)
        WorklogActionButton(onClick = { confirming = true }, modifier = Modifier.testTag("reset-data-open")) {
            Text("Clear recorded work", color = MaterialTheme.colorScheme.error)
        }
        result?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    if (confirming) ResetDataDialog({ confirming = false }, {
        val warning = clearRecordedData()
        result = warning ?: "Recorded work cleared. Work types, tags, templates and app settings were kept."
        confirming = false
        null
    })
}

@Composable internal fun ResetDataDialog(close: () -> Unit, reset: suspend () -> String?) {
    var phrase by rememberSaveable { mutableStateOf("") }
    var resetting by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var warning by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    AlertDialog(onDismissRequest = { if (!resetting) close() }, title = { Text("Clear recorded work?") }, text = {
        Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("This cannot be undone. It deletes saved notes and revisions, organised activities, sessions, manual time, projects, work items, imported attachments, reflections and saved views. Running timers and note organisation stop.")
            Text("Work types, tags, templates, your local model and app settings are kept. Project links in templates are cleared. Back up your journal first if you may need it later.")
            Text("Type RESET to clear recorded work.")
            OutlinedTextField(phrase, { phrase = it; failed = false }, singleLine = true, enabled = !resetting, label = { Text("Type RESET") }, modifier = Modifier.fillMaxWidth().testTag("reset-confirmation"))
            if (resetting) Text("Clearing recorded work…")
            if (failed) Text(warning ?: "Could not clear recorded work. Try again.", color = MaterialTheme.colorScheme.error)
        }
    }, confirmButton = {
        WorklogActionButton(onClick = {
            resetting = true
            scope.launch {
                try {
                    warning = reset()
                    resetting = false
                    if (warning == null) close() else failed = true
                } catch (_: Exception) { resetting = false; failed = true; warning = null }
            }
        }, enabled = phrase == "RESET" && !resetting, modifier = Modifier.testTag("reset-data-confirm")) {
            Text("Clear recorded work", color = MaterialTheme.colorScheme.error)
        }
    }, dismissButton = { WorklogActionButton(onClick = close, enabled = !resetting) { Text("Cancel") } })
}
