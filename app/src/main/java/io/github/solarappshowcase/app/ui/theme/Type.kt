package io.github.solarappshowcase.app.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

private val DefaultTypography = Typography()

// INVARIANT: Every M3 role gets an explicit font family to avoid implicit typography defaults.
val Typography = DefaultTypography.copy(
    displayLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Bold,
        fontSize = 48.sp,
        lineHeight = 56.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 36.sp
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    displayMedium = DefaultTypography.displayMedium.copy(fontFamily = FontFamily.Default),
    displaySmall = DefaultTypography.displaySmall.copy(fontFamily = FontFamily.Default),
    headlineLarge = DefaultTypography.headlineLarge.copy(fontFamily = FontFamily.Default),
    headlineSmall = DefaultTypography.headlineSmall.copy(fontFamily = FontFamily.Default),
    titleSmall = DefaultTypography.titleSmall.copy(fontFamily = FontFamily.Default),
    bodySmall = DefaultTypography.bodySmall.copy(fontFamily = FontFamily.Default),
    labelLarge = DefaultTypography.labelLarge.copy(fontFamily = FontFamily.Default),
    labelSmall = DefaultTypography.labelSmall.copy(fontFamily = FontFamily.Default)
)
