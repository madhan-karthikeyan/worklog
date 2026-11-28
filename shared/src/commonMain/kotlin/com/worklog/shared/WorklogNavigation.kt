package com.worklog.shared

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable internal fun WorklogNavigation(selected: String, choose: (String) -> Unit) {
    val destinations = listOf("Home", "Journal", "Projects", "Insights", "Settings")
    val fontScale = LocalDensity.current.fontScale
    BoxWithConstraints(Modifier.fillMaxWidth().windowInsetsPadding(NavigationBarDefaults.windowInsets).padding(horizontal = 12.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
        // At very large text sizes the full-name menu avoids clipped dock labels.
        if (maxWidth < (300 * fontScale).dp) {
            var expanded by remember { mutableStateOf(false) }
            GlassSurface(dock = true) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Surface(shape = CircleShape, color = navigationSelectedContainer(MaterialTheme.colorScheme)) {
                        Icon(remember(selected) { navIcon(selected, 2f) }, null, Modifier.padding(4.dp).size(20.dp), tint = navigationSelectedContent(MaterialTheme.colorScheme))
                    }
                    Text(selected, style = MaterialTheme.typography.labelLarge)
                    Box {
                        WorklogActionButton(onClick = { expanded = true }, modifier = Modifier.testTag("navigation-menu")) { Text("Navigate") }
                        DropdownMenu(expanded, { expanded = false }) {
                            destinations.forEach { name -> DropdownMenuItem(text = { Text(name) }, onClick = { expanded = false; choose(name) }, leadingIcon = { Icon(remember(name) { navIcon(name) }, null) }) }
                        }
                    }
                }
            }
        } else GlassSurface(
            modifier = Modifier.widthIn(max = 460.dp).fillMaxWidth().testTag("navigation-dock"), dock = true,
        ) {
            Row(Modifier.selectableGroup().padding(6.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                destinations.forEach { name ->
                    val active = name == selected
                    val background by animateColorAsState(
                        if (active) navigationSelectedContainer(MaterialTheme.colorScheme) else Color.Transparent,
                        tween(180),
                    )
                    val foreground by animateColorAsState(if (active) navigationSelectedContent(MaterialTheme.colorScheme) else MaterialTheme.colorScheme.onSurfaceVariant, tween(180))
                    Box(Modifier.weight(1f).height(48.dp), contentAlignment = Alignment.Center) {
                        Surface(shape = RoundedCornerShape(24.dp), color = background, contentColor = foreground, modifier = Modifier.fillMaxWidth().height(48.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .selectable(active, role = Role.Tab, onClick = { choose(name) })
                                    .semantics(mergeDescendants = true) { contentDescription = name },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(remember(name) { navIcon(name, 2f) }, contentDescription = name, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Match the dark-theme selected tab to the app's primary action (for example, Start session). */
internal fun navigationSelectedContainer(colors: ColorScheme): Color =
    if (colors.surface.luminance() < .5f) colors.primary
    else colors.primaryContainer

internal fun navigationSelectedContent(colors: ColorScheme): Color =
    if (colors.surface.luminance() < .5f) colors.onPrimary
    else colors.onPrimaryContainer
