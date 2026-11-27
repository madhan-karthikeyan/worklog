package com.worklog.shared

import androidx.compose.foundation.Image
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag

fun fileSizeLabel(bytes: Long): String = when { bytes >= 1024*1024 -> "${bytes / (1024*1024)} MB"; bytes >= 1024 -> "${bytes / 1024} KB"; else -> "$bytes bytes" }
@Composable internal fun AttachmentPicker(platform: PlatformServices, enabled: Boolean = true, pick: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    if (platform.localFilesAvailable) Box {
        Button(onClick = { expanded = true }, enabled = enabled) {
            Icon(remember { navIcon("Add") }, null, Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Attach")
        }
        DropdownMenu(expanded, { expanded = false }) { platform.captureKinds.forEach { kind -> DropdownMenuItem(text = { Text(when(kind) { "PHOTO" -> "Choose images"; "CAMERA" -> "Take photo"; else -> "Choose documents / files" }) }, onClick = { expanded = false; pick(kind) }) } }
    }
}
@Composable internal fun AttachmentTile(file: AttachmentRow, platform: PlatformServices, open: () -> Unit, remove: (() -> Unit)? = null) {
    val preview by produceState<ImageBitmap?>(null, file.id, file.hash) {
        if (file.mime.startsWith("image/")) try { value = platform.attachmentPreview(file, 256) } catch (_: Exception) { value = null }
    }
    Card(onClick = open, shape = MaterialTheme.shapes.medium, colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHigh), modifier = Modifier.fillMaxWidth().testTag("attachment-${file.id}")) { Row(Modifier.padding(10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        preview?.let { Image(it, "Preview of ${file.name}", Modifier.size(56.dp).clip(MaterialTheme.shapes.small), contentScale = ContentScale.Crop) }
        Column(Modifier.weight(1f)) { Text(file.name, style = MaterialTheme.typography.labelLarge, maxLines = 2); Text("${fileSizeLabel(file.size)} · ${file.mime}", style = MaterialTheme.typography.bodySmall, maxLines = 1); if (file.caption.isNotBlank()) Text(file.caption, style = MaterialTheme.typography.bodySmall, maxLines = 2) }
        remove?.let { WorklogActionButton(onClick = it) { Text("Remove") } }
    } }
}
@Composable internal fun AttachmentViewer(file: AttachmentRow, platform: PlatformServices, close: () -> Unit, saveCaption: (String) -> Unit, remove: () -> Unit, perform: (String?, suspend () -> Unit) -> Unit) {
    var caption by rememberSaveable(file.id) { mutableStateOf(file.caption) }; var scale by remember { mutableFloatStateOf(1f) }; var pan by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }; var error by remember { mutableStateOf<String?>(null) }; var loading by remember { mutableStateOf(true) }; var deleting by remember { mutableStateOf(false) }
    val preview by produceState<ImageBitmap?>(null, file.id, file.hash) { try { value = platform.attachmentPreview(file) } catch (_: Exception) { error = "Preview unavailable. Open the original in another app." } finally { loading = false } }
    DetailWindow("Attachment", close) {
        Text(file.name, style = MaterialTheme.typography.titleMedium); Text("${fileSizeLabel(file.size)} · ${file.mime}", style = MaterialTheme.typography.bodySmall)
        if (loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        preview?.let { bitmap ->
            Text(if (file.mime == "application/pdf" || file.name.endsWith(".pdf", true)) "First page · open original for all pages" else "Pinch to zoom · drag to move", style = MaterialTheme.typography.bodySmall)
            Box(Modifier.fillMaxWidth().height(360.dp).clipToBounds().transformable(rememberTransformableState { zoom, offset, _ -> scale = (scale * zoom).coerceIn(1f, 5f); pan += offset })) {
                Image(bitmap, file.name, Modifier.fillMaxSize().graphicsLayer(scaleX = scale, scaleY = scale, translationX = pan.x, translationY = pan.y), contentScale = ContentScale.Fit)
            }
            WorklogActionButton(onClick = { scale = 1f; pan = androidx.compose.ui.geometry.Offset.Zero }) { Text("Reset zoom") }
        }
        error?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Button(onClick = { perform(null) { platform.openAttachment(file) } }) { Text("Open original") }; if (platform.canShareFiles) OutlinedButton(onClick = { perform(null) { platform.shareAttachment(file) } }) { Text("Share file") } }
        DetailField("Caption (optional)", caption) { caption = it }; WorklogActionButton(onClick = { saveCaption(caption) }, enabled = caption != file.caption) { Text("Save caption") }
        file.sourceUrl?.let { Text(it); WorklogActionButton(onClick = { perform(null) { platform.openLink(it) } }) { Text("Open source link") } }
        Text("Imported ${localDate(file.createdAt)} · original file stays unchanged", style = MaterialTheme.typography.bodySmall)
        WorklogActionButton(onClick = { deleting = true }) { Text("Remove local attachment", color = MaterialTheme.colorScheme.error) }
    }
    if (deleting) AlertDialog(onDismissRequest = { deleting = false }, title = { Text("Remove this attachment?") }, text = { Text("This removes Worklog's private copy. The original file and note remain unchanged.") }, confirmButton = { WorklogActionButton(onClick = remove) { Text("Remove", color = MaterialTheme.colorScheme.error) } }, dismissButton = { WorklogActionButton(onClick = { deleting = false }) { Text("Keep") } })
}
