package com.worklog.shared

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp

@Composable internal fun SessionBar(repository: Repository, session: SessionRow, open: () -> Unit, pauseResume: () -> Unit, stop: () -> Unit) {
    GlassSurface(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp).testTag("active-session-controls")) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                WorklogActionButton(subtle = true, onClick = open, modifier = Modifier.testTag("active-session-open")) {
                    Icon(remember { navIcon("Timer") }, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(6.dp))
                    SessionElapsed(repository, session)
                }
                SessionControlButton(if (session.state == "ACTIVE") "Pause session" else "Resume session", if (session.state == "ACTIVE") "Pause" else "Play", pauseResume, accentSurface(MaterialTheme.colorScheme.primary), MaterialTheme.colorScheme.primary)
                SessionControlButton("Stop session", "Stop", stop, MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error, Modifier.testTag("active-session-stop"))
            }
            if (session.recoveryRequired || session.state == "INTERRUPTED") {
                WorklogActionButton(onClick = open) { Text("Review interrupted session") }
            }
        }
    }
}

@Composable private fun SessionControlButton(label: String, icon: String, onClick: () -> Unit, background: androidx.compose.ui.graphics.Color, tint: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier) {
    IconButton(onClick = onClick, modifier = modifier.size(48.dp)) {
        Surface(shape = CircleShape, color = background, modifier = Modifier.size(38.dp)) {
            Box(contentAlignment = Alignment.Center) {
                Icon(remember(icon) { navIcon(icon) }, label, Modifier.size(19.dp), tint = tint)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun StoppedSessionPrompt(review: () -> Unit, dismiss: () -> Unit) {
    FlowRow(Modifier.fillMaxWidth().padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Session stopped", modifier = Modifier.align(androidx.compose.ui.Alignment.CenterVertically))
        WorklogActionButton(onClick = review) { Text("Review session") }
        WorklogActionButton(onClick = dismiss) { Text("Dismiss") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun ActiveSessionDetail(repository: Repository, data: JournalData, session: SessionRow, close: () -> Unit, pauseResume: () -> Unit, stop: () -> Unit, switch: () -> Unit) {
    DetailWindow("Active timer", close, actions = {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WorklogIconAction(if (session.state == "ACTIVE") "Pause session" else "Resume session", if (session.state == "ACTIVE") "Pause" else "Play", onClick = pauseResume)
            WorklogIconAction("Stop session", "Stop", destructive = true, onClick = stop)
        }
    }) {
        QuietCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Icon(remember { navIcon("Timer") }, null, Modifier.size(22.dp))
                Spacer(Modifier.width(8.dp)); TypePill(session.state.lowercase())
            }
            Text(data.projectName(session.projectId) ?: "Work session", style = MaterialTheme.typography.headlineSmall)
            SessionElapsed(repository, session)
            Text("Started ${localDate(session.startedAt)} · ${localTimeLabel(session.startedAt)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        data.types.find { it.id == session.workTypeId }?.let { TypePill(it.name, it.color) }
        OutlinedButton(onClick = switch) { Text("Change project or work type") }
        if (session.recoveryRequired) Text("An interruption left unknown time. Review the interrupted session before continuing.", color = MaterialTheme.colorScheme.error)
    }
}
