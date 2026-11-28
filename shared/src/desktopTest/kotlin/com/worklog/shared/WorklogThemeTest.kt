package com.worklog.shared

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WorklogThemeTest {
    private fun contrast(a: Color, b: Color): Double {
        val first = a.luminance().toDouble(); val second = b.luminance().toDouble()
        return (maxOf(first, second) + .05) / (minOf(first, second) + .05)
    }

    @Test fun ordinaryTextHasContrastOnItsActualThemeSurfaces() {
        worklogPalettes.forEach { palette -> listOf(false, true).forEach { dark -> listOf(false, true).forEach { oled ->
            val c = worklogColors(dark, palette, oled)
            val pairs = listOf(
                "primary" to (c.onPrimary to c.primary),
                "primary container" to (c.onPrimaryContainer to c.primaryContainer),
                "secondary" to (c.onSecondary to c.secondary),
                "secondary container" to (c.onSecondaryContainer to c.secondaryContainer),
                "tertiary" to (c.onTertiary to c.tertiary),
                "tertiary container" to (c.onTertiaryContainer to c.tertiaryContainer),
                "background" to (c.onBackground to c.background),
                "inverse surface" to (c.inverseOnSurface to c.inverseSurface),
                "error" to (c.onError to c.error),
                "error container" to (c.onErrorContainer to c.errorContainer),
                "surface variant" to (c.onSurfaceVariant to c.surfaceVariant),
                "fixed primary" to (c.onPrimaryFixedVariant to c.primaryFixedDim),
                "fixed secondary" to (c.onSecondaryFixedVariant to c.secondaryFixedDim),
                "fixed tertiary" to (c.onTertiaryFixedVariant to c.tertiaryFixedDim),
            ) + listOf(c.surface, c.surfaceContainerLowest, c.surfaceContainerLow,
                c.surfaceContainer, c.surfaceContainerHigh, c.surfaceContainerHighest).flatMapIndexed { index, background ->
                listOf("surface $index" to (c.onSurface to background),
                    "secondary text $index" to (c.onSurfaceVariant to background),
                    "text action $index" to (c.primary to background))
            }
            pairs.forEach { (name, pair) ->
                val ratio = contrast(pair.first, pair.second)
                assertTrue("$palette OLED=$oled ${if (dark) "Dark" else "Light"} $name text contrast is $ratio", ratio >= 4.5)
            }
        } } }
    }

    @Test fun essentialControlAndOutlineColorsHaveContrastAgainstThePage() {
        worklogPalettes.forEach { palette -> listOf(false, true).forEach { dark -> listOf(false, true).forEach { oled ->
            val c = worklogColors(dark, palette, oled)
            listOf("outline" to c.outline, "primary action" to c.primary, "error" to c.error).forEach { (name, color) ->
                val ratio = contrast(color, c.surface)
                assertTrue("$palette OLED=$oled ${if (dark) "Dark" else "Light"} $name contrast is $ratio", ratio >= 3.0)
            }
        } } }
    }
    @Test fun oledRetainsEachPaletteButUsesATrueBlackCanvas() {
        worklogPalettes.forEach { palette ->
            val normal = worklogColors(true, palette)
            val oled = worklogColors(true, palette, true)
            org.junit.Assert.assertNotEquals("$palette must visibly change when OLED black is enabled", normal.background, oled.background)
            org.junit.Assert.assertEquals(Color.Black, oled.background)
            org.junit.Assert.assertEquals(Color.Black, oled.surface)
            org.junit.Assert.assertEquals(normal.primary, oled.primary)
        }
    }

    @Test fun defaultUsesARestrainedTealAccentAndUnknownPaletteFallsBackSafely() {
        org.junit.Assert.assertEquals(Color(0xff101614), worklogColors(true).background)
        org.junit.Assert.assertEquals(Color.Black, worklogColors(true, "Default", true).background)
        org.junit.Assert.assertEquals(Color(0xff8bd3bd), worklogColors(true).primary)
        org.junit.Assert.assertNotEquals(worklogColors(true).surfaceContainerLow, worklogColors(true, "Default", true).surfaceContainerLow)
        val fallback = worklogColors(true, "future-or-invalid")
        org.junit.Assert.assertEquals(worklogColors(true).primary, fallback.primary)
        org.junit.Assert.assertEquals(worklogColors(true).background, fallback.background)
        org.junit.Assert.assertEquals(worklogColors(true).surfaceContainerHighest, fallback.surfaceContainerHighest)
    }

    @Test fun selectedNavigationPillIsBrighterOnlyInDarkThemesAndKeepsReadableContrast() {
        worklogPalettes.forEach { palette -> listOf(false, true).forEach { dark -> listOf(false, true).forEach { oled ->
            val colors = worklogColors(dark, palette, oled)
            val selected = navigationSelectedContainer(colors)
            if (dark) {
                assertEquals("$palette OLED=$oled selected tab matches the primary action background", colors.primary, selected)
                assertEquals("$palette OLED=$oled selected icon matches primary action content", colors.onPrimary, navigationSelectedContent(colors))
            } else {
                assertEquals("$palette light selected color remains unchanged", colors.primaryContainer, selected)
                assertEquals(colors.onPrimaryContainer, navigationSelectedContent(colors))
            }
            assertTrue("$palette dark=$dark OLED=$oled selected icon contrast should remain readable",
                contrast(navigationSelectedContent(colors), selected) >= 4.5)
        } } }
    }

    @Test fun projectTagWorkTypeAndThemeChoicesMeetTheTwelveOptionMinimum() {
        assertTrue("Project and tag colors need at least twelve distinct choices.", worklogAccentColors.distinct().size >= 12)
        assertEquals(worklogAccentColors.size, worklogAccentNames.size)
        assertTrue("Work types need at least twelve distinct preset colors.", workTypeColors.distinct().size >= 12)
        assertEquals(workTypeColors.size, workTypeColorNames.size)
        assertTrue("Theme palette list should offer at least twelve choices.", worklogPalettes.size >= 12)
    }

}
