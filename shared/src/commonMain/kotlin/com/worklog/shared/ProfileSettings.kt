package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ProfileSettings(platform: PlatformServices, onChanged: () -> Unit) {
    val scope = rememberCoroutineScope()
    var profiles by remember { mutableStateOf(platform.profiles()) }
    var active by remember { mutableStateOf(platform.activeProfileId()) }
    var editing by remember { mutableStateOf<WorklogProfile?>(null) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var deleting by remember { mutableStateOf<WorklogProfile?>(null) }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    fun refresh() { profiles = platform.profiles(); active = platform.activeProfileId() }
    fun runProfileChange(block: suspend () -> Unit, restart: Boolean = false) {
        if (busy) return
        scope.launch {
            busy = true; error = null
            try { block(); refresh(); if (restart) onChanged() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (e: Exception) { error = e.message ?: "Could not update this profile." }
            finally { busy = false }
        }
    }
    QuietCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsHeading("Profiles", "Projects")
            if (busy) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
        }
        Text("Each profile keeps its own projects, notes, attachments and time history. Tags, work types and templates follow you when you switch profiles.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        profiles.forEach { profile ->
            Surface(
                onClick = { if (profile.id != active) runProfileChange({ platform.selectProfile(profile.id) }, restart = true) },
                color = if (profile.id == active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .7f) else MaterialTheme.colorScheme.surfaceContainerHigh,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shape = MaterialTheme.shapes.medium,
                border = androidx.compose.foundation.BorderStroke(1.dp, if (profile.id == active) MaterialTheme.colorScheme.primary.copy(alpha = .65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = .4f)),
            ) {
                Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(start = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(navIcon(projectIconName(profile.icon)), null, Modifier.size(21.dp), tint = MaterialTheme.colorScheme.primary)
                    Column(Modifier.weight(1f)) {
                        Text(profile.name, style = MaterialTheme.typography.titleSmall)
                        if (profile.id == active) Text("Current profile", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    WorklogIconAction("Edit ${profile.name} profile", "Edit") { editing = profile }
                    if (profile.id != active && profiles.size > 1) WorklogIconAction("Delete ${profile.name} profile", "Delete", destructive = true) { deleting = profile }
                }
            }
        }
        WorklogActionButton(onClick = { creating = true }, enabled = !busy) {
            Icon(navIcon("Add"), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Add profile")
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
    if (creating || editing != null) {
        val original = editing
        var name by rememberSaveable(original?.id, creating) { mutableStateOf(original?.name.orEmpty()) }
        var icon by rememberSaveable(original?.id, creating) { mutableStateOf(original?.icon ?: "folder") }
        AlertDialog(
            onDismissRequest = { if (!busy) { creating = false; editing = null } },
            title = { Text(if (original == null) "New profile" else "Edit profile") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(name, { name = it.take(32) }, label = { Text("Name") }, singleLine = true, enabled = !busy)
                Text("Choose an icon", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(projectIconChoices) { choice ->
                        FilterChip(selected = icon == choice, onClick = { icon = choice }, label = { Text(projectIconLabel(choice)) }, leadingIcon = { Icon(navIcon(choice), null, Modifier.size(18.dp)) })
                    }
                }
            } },
            confirmButton = { WorklogActionButton(onClick = {
                runProfileChange({
                    if (original == null) { val created = platform.createProfile(name, icon) ?: error("Profile creation is unavailable."); platform.selectProfile(created.id) }
                    else platform.updateProfile(original.copy(name = name.trim(), icon = icon))
                    creating = false; editing = null
                }, restart = original == null)
            }, enabled = !busy && name.trim().isNotEmpty()) { Text(if (busy) "Saving…" else "Save") } },
            dismissButton = { WorklogActionButton(onClick = { creating = false; editing = null }, enabled = !busy) { Text("Cancel") } },
        )
    }
    deleting?.let { profile ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${profile.name} profile?") },
            text = { Text("This permanently deletes this profile's projects, notes, work items, sessions, time entries and attachments from this device. Shared tags, work types and templates are kept in the other profiles. This cannot be undone.") },
            confirmButton = { WorklogActionButton(onClick = { runProfileChange({ platform.deleteProfile(profile.id); deleting = null }) }, enabled = !busy) { Text("Delete profile", color = MaterialTheme.colorScheme.error) } },
            dismissButton = { WorklogActionButton(onClick = { deleting = null }, enabled = !busy) { Text("Cancel") } },
        )
    }
}
