package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun SettingsScreen(repository: Repository, prefs: Map<String, String>, manageTypes: () -> Unit, manageTags: () -> Unit, manageTemplates: () -> Unit, backup: () -> Unit, restore: () -> Unit, perform: (String?, suspend () -> Unit) -> Unit, profileChanged: () -> Unit = {}) {
    var diagnostics by rememberSaveable { mutableStateOf(false) }
    CompositionLocalProvider(LocalSoftActions provides true) {
    LazyColumn(modifier = Modifier.testTag("settings-scroll"), verticalArrangement = Arrangement.spacedBy(16.dp), contentPadding = PaddingValues(top = 8.dp, bottom = LocalDockClearance.current + 24.dp)) {
        if (repository.platform.profiles().isNotEmpty()) item { ProfileSettings(repository.platform, profileChanged) }
        item { QuietCard {
            SettingsHeading("Appearance", "Settings")
            Choice("Theme", prefs["theme"] ?: "System", listOf("System", "Light", "Dark"), subtle = true) { perform(null) { repository.preference("theme", it) } }
            Choice("Colour palette", prefs["palette"] ?: "Default", worklogPalettes, subtle = true) { perform(null) { repository.preference("palette", it) } }
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Text("OLED black"); Text("Pure black canvas in dark mode", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                Switch(prefs["oled"] == "true", { enabled -> perform(null) { repository.preference("oled", enabled.toString()) } }, modifier = Modifier.testTag("oled-switch"))
            }
            Text(if (prefs["palette"] == "Dynamic") "Uses your Android wallpaper colours where supported. Default colours are used elsewhere." else "Default uses restrained teal emphasis. Monochrome removes accent colour; work, projects and status use colour where helpful.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        item { QuietCard {
            SettingsHeading("Labels & templates", "Journal")
            SettingsLink("Manage work types", "Categories, colours and ordering", manageTypes)
            SettingsLink("Manage tags", "Create, recolour, rename or remove labels", manageTags)
            SettingsLink("Note templates", "Reusable starting points for capture", manageTemplates)
        } }
        item { QuietCard {
            SettingsHeading("Local AI", "Insights")
            LocalModelStatus(repository.platform, prefs["model"])
            Text("Notes save immediately. Local AI runs only when you organise a note or explicitly enable automatic processing.", style = MaterialTheme.typography.bodySmall)
            Row { Text("Organise after saving", Modifier.weight(1f)); Switch(prefs["autoExtract"] == "true", { enabled -> perform(null) { repository.preference("autoExtract", enabled.toString()) } }, modifier = Modifier.testTag("auto-extract-switch")) }
            Row { Text("Save organisation automatically", Modifier.weight(1f)); Switch(prefs["autoSaveOrganisation"] == "true", { enabled -> perform(null) { repository.preference("autoSaveOrganisation", enabled.toString()) } }) }
            Text("Validated details are saved without review. Missing fields show None detected; original notes and manual choices stay unchanged.", style = MaterialTheme.typography.bodySmall)
            WorklogActionButton(subtle = true, onClick = { perform("Notes queued for background organisation. Already organised notes are kept.") { repository.organiseAllNotes() } }, enabled = prefs["model"] != null) { Text("Organise all notes in background") }
            Text("AI uses the phone's CPU and battery while running. Automatic processing is off by default; phone processing can take a minute or longer.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            WorklogActionButton(subtle = true, onClick = { perform(null) { val path = repository.platform.importModel(); if (path != null) repository.preference("model", path) } }) { Text("Choose local model") }
            if (prefs["model"] != null) WorklogActionButton(subtle = true, onClick = { perform("Model disabled. Your notes remain saved.") { repository.removeModel() } }) { Text("Disable model") }
        } }
        if (repository.platform.platformName == "Android") item { QuietCard {
            SettingsHeading("Notifications & Live Alerts", "Timer")
            Row { Text("Session notifications", Modifier.weight(1f)); Switch(prefs["notifications"] == "true", { enabled -> if (enabled) repository.platform.requestNotifications(); perform(null) { if (enabled) repository.showSessionNotification() else repository.preference("notifications", "false") } }) }
            Row { Text("Request Live Alerts", Modifier.weight(1f)); Switch(prefs["liveAlerts"] == "true", { enabled -> if (enabled) repository.platform.requestNotifications(); perform(null) { if (enabled) repository.showSessionNotification(); repository.preference("liveAlerts", enabled.toString()) } }) }
            Text("OnePlus chooses the pill presentation. A standard ongoing notification is available as fallback.", style = MaterialTheme.typography.bodySmall)
            Text(repository.platform.notificationStatus(), style = MaterialTheme.typography.bodySmall)
            prefs["notificationError"]?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            WorklogActionButton(subtle = true, onClick = { repository.platform.openNotificationSettings() }) { Text("System notification settings") }
            WorklogActionButton(subtle = true, onClick = { repository.platform.openLiveAlertSettings() }) { Text("System Live Alert settings") }
        } }
        item { QuietCard {
            SettingsHeading("Privacy", "Journal")
            Text("All notes, models and attachments stay local. No account, analytics or remote inference.", style = MaterialTheme.typography.bodySmall)
            Text("Clear cache keeps your journal. Clear storage / Clear data removes projects, notes, sessions, imported files and models. Create a backup first if you want to start over.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (repository.platform.platformName == "Android")             Row { Text("Show work type in session alerts", Modifier.weight(1f)); Switch(prefs["notificationsProjectNames"] != "false", { enabled -> perform(null) { repository.preference("notificationsProjectNames", enabled.toString()) } }) }
            Text("Work details are hidden on the lock screen by default.", style = MaterialTheme.typography.bodySmall)
        } }
        if (repository.platform.localFilesAvailable) item { QuietCard { SettingsHeading("Backup & restore", "Archive"); Text("Protect your journal with a local Worklog backup. Choose where to save it. Model files are excluded. Uninstalling Worklog removes its local notes and imported files; local storage alone is not a backup.", style = MaterialTheme.typography.bodySmall); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { WorklogActionButton(subtle = true, onClick = backup) { Text("Create backup") }; WorklogActionButton(subtle = true, onClick = restore) { Text("Restore backup") } } } }
        if (repository.platform.localFilesAvailable) item { StorageSettings(repository, prefs["model"], perform) }
        if (repository.platform.canClearJournal) item { ResetDataSettings(repository::clearRecordedData) }
        item { QuietCard { SectionTitle("About", if (diagnostics) "Hide diagnostics" else "Diagnostics", { diagnostics = !diagnostics }); Text("Worklog 1.0.0 · ${repository.platform.platformName}", style = MaterialTheme.typography.bodyMedium)
            if (diagnostics) { Text(repository.platform.notificationStatus(), style = MaterialTheme.typography.bodySmall); Text(prefs["model"]?.substringAfterLast('/') ?: "Model not configured", style = MaterialTheme.typography.bodySmall); prefs["notificationError"]?.let { Text(it, color = MaterialTheme.colorScheme.error) }; Text("CPU inference · no network access · database v8", style = MaterialTheme.typography.bodySmall) }
        } }
    }
    }
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun TagManager(data: JournalData, prefs: Map<String, String>, close: () -> Unit, save: (TagRow?, String, Long) -> Unit, delete: (TagRow) -> Unit) {
    var editing by remember { mutableStateOf<TagRow?>(null) }; var adding by remember { mutableStateOf(false) }; var deleting by remember { mutableStateOf<TagRow?>(null) }
    DetailWindow("Tags", close) {
        Text("Tags add flexible labels to work. Renaming or deleting a tag updates saved activity labels without changing your original notes.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            Text("Your tags", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium)
            WorklogIconAction("Create tag", "Add") { adding = true }
        }
        if (data.tags.isEmpty()) EmptyMessage("No tags yet", "Add a tag here, or create one while editing an activity.")
        data.tags.forEach { tag ->
            val color = parseAccent(prefs["tagColor:${tag.id}"], tag.name)
            QuietCard {
                TypePill("#${tag.name}", accentCode(color))
                Row {
                    WorklogIconAction("Edit #${tag.name}", "Edit") { editing = tag }
                    WorklogIconAction("Delete #${tag.name}", "Delete", destructive = true) { deleting = tag }
                }
            }
        }
    }
    if (adding || editing != null) {
        val selected = editing
        val initialColor = selected?.let { parseAccent(prefs["tagColor:${it.id}"], it.name) } ?: stableAccent("new-tag")
        val initialHex = selected?.let { prefs["tagColor:${it.id}"] } ?: colorHex(initialColor)
        var name by rememberSaveable(selected?.id) { mutableStateOf(selected?.name.orEmpty()) }
        var hex by rememberSaveable(selected?.id) { mutableStateOf(initialHex) }
        val parsed = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { it or 0xff000000L }
        val dismiss = rememberEditorDismiss(name != selected?.name.orEmpty() || parsed != accentCode(initialColor), dismiss = { adding = false; editing = null })
        AlertDialog(onDismissRequest = dismiss, title = { Text(if (selected == null) "New tag" else "Edit tag") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailField("Tag name", name) { name = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    worklogAccentColors.forEachIndexed { index, color ->
                        val colorValue = accentHex(color)
                        AccentChoice(worklogAccentNames[index], color, hex.equals(colorValue, true)) { hex = colorValue }
                    }
                }
                OutlinedTextField(hex, { hex = it }, label = { Text("Tag colour · hex RRGGBB") }, singleLine = true, isError = parsed == null, modifier = Modifier.fillMaxWidth())
                parsed?.let { TypePill("#${name.ifBlank { "preview" }}", it) }
            }
        }, confirmButton = { WorklogActionButton(subtle = true, onClick = { save(selected, name, requireNotNull(parsed)); adding = false; editing = null }, enabled = name.isNotBlank() && parsed != null) { Text("Save") } }, dismissButton = { WorklogActionButton(subtle = true, onClick = dismiss) { Text("Cancel") } })
    }
    deleting?.let { tag ->
        AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete #${tag.name}?") }, text = { Text("This removes the tag from matching activities. Original notes and all other activity details remain unchanged.") }, confirmButton = {
            WorklogActionButton(subtle = true, onClick = { delete(tag); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
        }, dismissButton = { WorklogActionButton(subtle = true, onClick = { deleting = null }) { Text("Cancel") } })
    }
}
private fun storageFileCount(count: Int) = if (count == 1) "1 file" else "$count files"

@Composable private fun StorageSettings(repository: Repository, model: String?, perform: (String?, suspend () -> Unit) -> Unit) {
    var usage by remember { mutableStateOf<LocalStorageUsage?>(null) }
    var loading by remember { mutableStateOf(true) }; var cleaning by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }; var refresh by remember { mutableIntStateOf(0) }
    var confirm by remember { mutableStateOf(false) }; var result by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(repository, model, refresh) {
        loading = true; error = null
        try { usage = repository.storageUsage(); if (usage == null) error = "Storage details are unavailable." }
        catch (e: kotlinx.coroutines.CancellationException) { throw e }
        catch (_: Exception) { error = "Could not read storage usage. Try refreshing." }
        finally { loading = false }
    }
    QuietCard {
        SectionTitle("Local storage", "Refresh", { if (!cleaning) refresh++ })
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        usage?.let { current ->
            Text("Attachments: ${fileSizeLabel(current.attachmentBytes)} · ${storageFileCount(current.attachmentFiles)}", style = MaterialTheme.typography.bodyMedium)
            Text("Local models: ${fileSizeLabel(current.modelBytes)}", style = MaterialTheme.typography.bodyMedium)
            Text("Abandoned imports: ${fileSizeLabel(current.recoverableBytes)} · ${storageFileCount(current.recoverableFiles)}", style = MaterialTheme.typography.bodySmall)
            WorklogActionButton(subtle = true, onClick = { confirm = true }, enabled = !loading && !cleaning && error == null && current.recoverableFiles > 0) { Text(if (cleaning) "Cleaning…" else "Clean abandoned imports") }
        }
        result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Text("Counts include imported files and unfinished copies, not your database or files in other apps. Create a backup to protect saved work.", style = MaterialTheme.typography.bodySmall)
    }
    if (confirm) AlertDialog(onDismissRequest = { confirm = false }, title = { Text("Clean abandoned imports?") }, text = { Text("Remove unfinished or unreferenced imports older than 24 hours. Saved note and draft attachments, complete model files, restore staging and backups are kept. Worklog checks the references again before removing files.") }, confirmButton = { WorklogActionButton(subtle = true, onClick = {
        confirm = false; cleaning = true
        perform(null) { try { val cleaned = repository.cleanStaleImports(); result = "Removed ${storageFileCount(cleaned.removedFiles)} · freed ${fileSizeLabel(cleaned.freedBytes)}" } finally { cleaning = false; refresh++ } }
    }) { Text("Clean imports") } }, dismissButton = { WorklogActionButton(subtle = true, onClick = { confirm = false }) { Text("Cancel") } })
}
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun TypeManager(data: JournalData, close: () -> Unit, save: (WorkTypeRow?, String, Long) -> Unit, archive: (WorkTypeRow) -> Unit, delete: (WorkTypeRow) -> Unit, move: (WorkTypeRow, Int) -> Unit) {
    var editing by remember { mutableStateOf<WorkTypeRow?>(null) }; var adding by remember { mutableStateOf(false) }; var deleting by remember { mutableStateOf<WorkTypeRow?>(null) }
    DetailWindow("Work types", close) {
        Text("One optional work type per activity. Tags add more context. Unused types can be deleted; archive a type used by history to keep its records.", style = MaterialTheme.typography.bodySmall)
        Row { Text("Categories", modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleMedium); WorklogIconAction("New work type", "Add") { adding = true } }
        data.types.forEach { type -> QuietCard {
            TypePill(type.name + if (type.archived) " · archived" else "", type.color)
            Row { WorklogIconAction("Edit ${type.name}", "Edit") { editing = type }; WorklogIconAction("${if (type.archived) "Restore" else "Archive"} ${type.name}", "Archive") { archive(type) }; WorklogIconAction("Delete ${type.name}", "Delete", destructive = true) { deleting = type }; WorklogIconAction("Move ${type.name} up", "Up") { move(type, -1) }; WorklogIconAction("Move ${type.name} down", "Down") { move(type, 1) } }
        } }
    }
    if (adding || editing != null) {
        val selected = editing
        var name by rememberSaveable(selected?.id) { mutableStateOf(selected?.name.orEmpty()) }
        var hex by rememberSaveable(selected?.id) { mutableStateOf((selected?.color ?: workTypeColors.first()).toString(16).takeLast(6).padStart(6, '0')) }
        val parsed = hex.removePrefix("#").takeIf { it.length == 6 }?.toLongOrNull(16)?.let { it or 0xff000000L }
        val dismiss = rememberEditorDismiss(name != selected?.name.orEmpty() || parsed != (selected?.color ?: workTypeColors.first()), dismiss = { adding = false; editing = null })
        AlertDialog(onDismissRequest = dismiss, title = { Text(if (selected == null) "New work type" else "Edit work type") }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                DetailField("Name", name) { name = it }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    workTypeColors.forEachIndexed { index, value ->
                        WorklogFilterChip(parsed == value, { hex = value.toString(16).takeLast(6) }, label = { TypePill(workTypeColorNames[index], value) })
                    }
                }
                OutlinedTextField(hex, { hex = it }, label = { Text("Custom colour · hex RRGGBB") }, singleLine = true, isError = parsed == null, modifier = Modifier.fillMaxWidth())
                if (parsed != null) TypePill(name.ifBlank { "Preview" }, parsed)
                else Text("Enter six hexadecimal digits, for example 7AA2F7.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }, confirmButton = { WorklogActionButton(subtle = true, onClick = { save(selected, name, requireNotNull(parsed)); adding = false; editing = null }, enabled = name.isNotBlank() && parsed != null) { Text("Save") } }, dismissButton = { WorklogActionButton(subtle = true, onClick = dismiss) { Text("Cancel") } })
    }
    deleting?.let { type -> AlertDialog(onDismissRequest = { deleting = null }, title = { Text("Delete work type?") }, text = { Text("Delete “${type.name}”? This is allowed only when it is unused. If it has saved history, archive it instead so those records keep their context.") }, confirmButton = { WorklogActionButton(subtle = true, onClick = { delete(type); deleting = null }) { Text("Delete", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(subtle = true, onClick = { deleting = null }) { Text("Cancel") } }) }
}
