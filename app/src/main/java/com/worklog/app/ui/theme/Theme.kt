package com.worklog.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val Light = lightColorScheme(
    primary = Color(0xFF235C53), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEDE7), onPrimaryContainer = Color(0xFF103D34),
    secondary = Color(0xFF52645D), background = Color(0xFFF8F9F6),
    surface = Color(0xFFF8F9F6), surfaceVariant = Color(0xFFE8EDE7),
    onSurface = Color(0xFF1A211E), onSurfaceVariant = Color(0xFF52605A),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFA1D1C1), onPrimary = Color(0xFF10382F),
    primaryContainer = Color(0xFF254C42), onPrimaryContainer = Color(0xFFDCEDE7),
    secondary = Color(0xFFB5C8BD), background = Color(0xFF101513),
    surface = Color(0xFF101513), surfaceVariant = Color(0xFF29332D),
    onSurface = Color(0xFFE0E7E0), onSurfaceVariant = Color(0xFFBBC7BE),
)

@Composable
fun WorklogTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, typography = Typography(), content = content)
}

