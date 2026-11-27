package com.worklog.shared

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared foundations: compact hierarchy, generous touch targets, neutral surfaces. */
internal object WorklogDesign {
    val spaceSmall = 8.dp
    val spaceMedium = 16.dp
    val spaceSection = 24.dp
    val cardRadius = 20.dp
    val dockRadius = 32.dp
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
        medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(cardRadius),
        extraLarge = RoundedCornerShape(28.dp),
    )
    private fun style(size: Int, height: Int, weight: FontWeight = FontWeight.Normal) =
        TextStyle(fontFamily = FontFamily.SansSerif, fontSize = size.sp, lineHeight = height.sp, fontWeight = weight)
    val typography = Typography(
        displayLarge = style(44, 50, FontWeight.Bold), displayMedium = style(38, 44, FontWeight.Bold),
        displaySmall = style(32, 38, FontWeight.Bold),
        headlineLarge = style(30, 36, FontWeight.Bold), headlineMedium = style(26, 32, FontWeight.Bold),
        headlineSmall = style(22, 28, FontWeight.SemiBold),
        titleLarge = style(26, 32, FontWeight.Bold), titleMedium = style(18, 24, FontWeight.SemiBold),
        titleSmall = style(15, 21, FontWeight.SemiBold),
        bodyLarge = style(16, 24), bodyMedium = style(14, 21), bodySmall = style(12, 18),
        labelLarge = style(14, 20, FontWeight.Medium), labelMedium = style(12, 16, FontWeight.Medium),
        labelSmall = style(11, 15, FontWeight.Medium),
    )
}
