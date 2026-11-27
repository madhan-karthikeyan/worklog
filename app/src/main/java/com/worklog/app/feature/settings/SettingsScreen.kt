package com.worklog.app.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.worklog.app.BuildConfig
import com.worklog.app.ui.ScreenHeading

@Composable
fun SettingsScreen() {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)) {
        ScreenHeading("Settings", "A private record of your work.")
        Text("Worklog ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleLarge)
        Text("Capture once. Organise reliably. Report whenever needed.", style = MaterialTheme.typography.bodyLarge)
        HorizontalDivider()
        Text("Local storage", style = MaterialTheme.typography.titleMedium)
        Text("Your journal stays in this app's private storage on this device. No account or internet connection is required.")
        Text("Backup and export are not available in this version. Uninstalling the app or clearing its data removes your records.",
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        HorizontalDivider()
        Text("Appearance", style = MaterialTheme.typography.titleMedium)
        Text("Follows your device's light or dark theme.")
    }
}

