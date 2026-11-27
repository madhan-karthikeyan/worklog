package com.worklog.shared

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.runtime.Composable
import androidx.compose.material3.ColorScheme

// Define the container and text roles together so default purple surfaces do not
// leak into the journal's teal palette. Fixed roles are shared across both modes.
private val lightWorklogColors = lightColorScheme(
    primary = Color(0xff246b5d), onPrimary = Color.White,
    primaryContainer = Color(0xffc5ebdd), onPrimaryContainer = Color(0xff0b3d31),
    inversePrimary = Color(0xff8bd3bd),
    secondary = Color(0xff4c6357), onSecondary = Color.White,
    secondaryContainer = Color(0xffd0e8d9), onSecondaryContainer = Color(0xff263e31),
    tertiary = Color(0xff4d607d), onTertiary = Color.White,
    tertiaryContainer = Color(0xffd8e4fc), onTertiaryContainer = Color(0xff233953),
    background = Color(0xfff7faf8), onBackground = Color(0xff18211c),
    surface = Color(0xfff7faf8), onSurface = Color(0xff18211c),
    surfaceVariant = Color(0xffdfe9e2), onSurfaceVariant = Color(0xff465a4f),
    surfaceTint = Color(0xff246b5d),
    inverseSurface = Color(0xff2d3831), inverseOnSurface = Color(0xffeef5ef),
    error = Color(0xffba1a1a), onError = Color.White,
    errorContainer = Color(0xffffdad6), onErrorContainer = Color(0xff6d1111),
    outline = Color(0xff677b70), outlineVariant = Color(0xffbccdc2), scrim = Color.Black,
    surfaceBright = Color(0xfff7faf8), surfaceDim = Color(0xffd6e2da),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xfff0f5f1),
    surfaceContainer = Color(0xffe9f0eb), surfaceContainerHigh = Color(0xffe3ece5),
    surfaceContainerHighest = Color(0xffdce7df),
    primaryFixed = Color(0xffc5ebdd), primaryFixedDim = Color(0xff8bd3bd),
    onPrimaryFixed = Color(0xff002117), onPrimaryFixedVariant = Color(0xff0b3d31),
    secondaryFixed = Color(0xffd0e8d9), secondaryFixedDim = Color(0xffb5cfc0),
    onSecondaryFixed = Color(0xff102118), onSecondaryFixedVariant = Color(0xff263e31),
    tertiaryFixed = Color(0xffd8e4fc), tertiaryFixedDim = Color(0xffb4c7e7),
    onTertiaryFixed = Color(0xff0c1c32), onTertiaryFixedVariant = Color(0xff233953),
)

private val darkWorklogColors = darkColorScheme(
    primary = Color(0xff8bd3bd), onPrimary = Color(0xff00382b),
    primaryContainer = Color(0xff135142), onPrimaryContainer = Color(0xffc5ebdd),
    inversePrimary = Color(0xff246b5d),
    secondary = Color(0xffb5cfc0), onSecondary = Color(0xff20372b),
    secondaryContainer = Color(0xff374e41), onSecondaryContainer = Color(0xffd0e8d9),
    tertiary = Color(0xffb4c7e7), onTertiary = Color(0xff1d324d),
    tertiaryContainer = Color(0xff354a66), onTertiaryContainer = Color(0xffd8e4fc),
    background = Color(0xff101614), onBackground = Color(0xffe1ebe4),
    surface = Color(0xff101614), onSurface = Color(0xffe1ebe4),
    surfaceVariant = Color(0xff33463a), onSurfaceVariant = Color(0xffbbcbc0),
    surfaceTint = Color(0xff8bd3bd),
    inverseSurface = Color(0xffe1ebe4), inverseOnSurface = Color(0xff26322a),
    error = Color(0xffffb4ab), onError = Color(0xff690005),
    errorContainer = Color(0xff93000a), onErrorContainer = Color(0xffffdad6),
    outline = Color(0xff8a9f90), outlineVariant = Color(0xff405348), scrim = Color.Black,
    surfaceBright = Color(0xff344239), surfaceDim = Color(0xff101614),
    surfaceContainerLowest = Color(0xff0b110e), surfaceContainerLow = Color(0xff161e19),
    surfaceContainer = Color(0xff1d2821), surfaceContainerHigh = Color(0xff27342b),
    surfaceContainerHighest = Color(0xff334038),
    primaryFixed = Color(0xffc5ebdd), primaryFixedDim = Color(0xff8bd3bd),
    onPrimaryFixed = Color(0xff002117), onPrimaryFixedVariant = Color(0xff0b3d31),
    secondaryFixed = Color(0xffd0e8d9), secondaryFixedDim = Color(0xffb5cfc0),
    onSecondaryFixed = Color(0xff102118), onSecondaryFixedVariant = Color(0xff263e31),
    tertiaryFixed = Color(0xffd8e4fc), tertiaryFixedDim = Color(0xffb4c7e7),
    onTertiaryFixed = Color(0xff0c1c32), onTertiaryFixedVariant = Color(0xff233953),
)

/** Default uses restrained teal emphasis; Monochrome keeps neutral styling available. */
internal val worklogPalettes = listOf("Default", "Dynamic", "Catppuccin", "Green Apple", "Lavender", "Midnight", "Dusk", "Nord", "Tokyo Night", "Rose Pine", "Ocean", "Monochrome")

internal fun worklogColors(dark: Boolean, palette: String = "Default", oled: Boolean = false): ColorScheme {
    val (lightAccent, darkAccent, night) = when (palette) {
        "Default" -> Triple(0xff246b5d, 0xff8bd3bd, 0xff101614)
        "Catppuccin" -> Triple(0xff6834a0, 0xffcba6f7, 0xff1e1e2e)
        "Green Apple" -> Triple(0xff346518, 0xffb0dc8a, 0xff121810)
        "Lavender" -> Triple(0xff64449a, 0xffd0b8ff, 0xff191520)
        "Midnight" -> Triple(0xff275791, 0xffa8caff, 0xff0c1321)
        "Dusk" -> Triple(0xff8b425c, 0xfff1b4c7, 0xff21151d)
        "Nord" -> Triple(0xff315f70, 0xff88c0d0, 0xff242c38)
        "Tokyo Night" -> Triple(0xff4556a6, 0xffa8b8ff, 0xff1a1b26)
        "Rose Pine" -> Triple(0xff8b4f69, 0xffebbcba, 0xff191724)
        "Ocean" -> Triple(0xff176b83, 0xff7dd3e8, 0xff0d1b24)
        "Monochrome" -> Triple(0xff252525, 0xffffffff, 0xff141414)
        else -> Triple(0xff246b5d, 0xff8bd3bd, 0xff101614)
    }
    val accent = Color(if (dark) darkAccent else lightAccent)
    val neutral = palette == "Monochrome"
    val neutralSurfaces = palette !in listOf("Catppuccin", "Green Apple", "Lavender", "Midnight", "Dusk", "Nord", "Tokyo Night", "Rose Pine", "Ocean")
    val page = if (dark) { if (oled) Color.Black else Color(night) } else Color(0xfffafafa)
    fun surface(level: Float): Color {
        // Surface tokens are sRGB intensities; perceptual lerp makes near-black cards too dark.
        val amount = if (neutralSurfaces) level else level * .65f
        return if (dark) Color(page.red + (1 - page.red) * amount, page.green + (1 - page.green) * amount, page.blue + (1 - page.blue) * amount)
        else Color(1 - level / 2, 1 - level / 2, 1 - level / 2)
    }
    val container = if (dark) lerp(Color.Black, accent, .20f) else lerp(Color.White, accent, .12f)
    val foreground = if (dark) Color.White else Color(0xff171717)
    val secondaryText = if (dark) Color(0xffb8b8b8) else Color(0xff565656)
    val base = if (dark) darkWorklogColors else lightWorklogColors
    return base.copy(
        primary = accent, onPrimary = if (dark) Color(0xff111111) else Color.White,
        primaryContainer = if (neutral && dark) Color.White else container,
        onPrimaryContainer = if (neutral && dark) Color.Black else foreground,
        inversePrimary = Color(if (dark) lightAccent else darkAccent),
        secondary = accent, onSecondary = if (dark) Color.Black else Color.White,
        secondaryContainer = container, onSecondaryContainer = foreground,
        tertiary = accent, onTertiary = if (dark) Color.Black else Color.White,
        tertiaryContainer = container, onTertiaryContainer = foreground,
        background = page, onBackground = foreground, surface = page, onSurface = foreground,
        surfaceVariant = surface(.12f), onSurfaceVariant = secondaryText,
        surfaceTint = Color.Transparent,
        surfaceDim = page, surfaceBright = surface(.145f),
        surfaceContainerLowest = page, surfaceContainerLow = surface(.078f),
        surfaceContainer = surface(.114f), surfaceContainerHigh = surface(.145f),
        surfaceContainerHighest = surface(.17f),
        outline = if (dark) Color(0xff909090) else Color(0xff727272),
        outlineVariant = if (dark) Color(0xff333333) else Color(0xffdedede),
        inverseSurface = if (dark) Color(0xffeeeeee) else Color(0xff252525),
        inverseOnSurface = if (dark) Color(0xff171717) else Color.White,
    )
}

@Composable internal expect fun platformDynamicColors(dark: Boolean): ColorScheme?

@Composable internal fun resolvedWorklogColors(dark: Boolean, palette: String, oled: Boolean): ColorScheme {
    val dynamic = if (palette == "Dynamic") platformDynamicColors(dark) else null
    val colors = dynamic ?: worklogColors(dark, palette, oled)
    return if (dark && oled) colors.copy(background = Color.Black, surface = Color.Black,
        surfaceDim = Color.Black, surfaceContainerLowest = Color.Black) else colors
}
