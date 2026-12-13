package com.developers_stop.smartcalc.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// AMOLED-friendly palette: true black background, soft dark-gray keys, orange accent.
object CalcColors {
    val Background = Color(0xFF000000)
    val KeyNumber = Color(0xFF1C1C1E)
    val KeyFunction = Color(0xFF2C2C2E)
    val KeyScientific = Color(0xFF141416)
    val Accent = Color(0xFFFF9F0A)
    val OnAccent = Color(0xFF000000)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF9A9AA0)
    val Danger = Color(0xFFFF6B6B)
    val Sheet = Color(0xFF111113)
}

private val DarkColors = darkColorScheme(
    primary = CalcColors.Accent,
    onPrimary = CalcColors.OnAccent,
    background = CalcColors.Background,
    onBackground = CalcColors.TextPrimary,
    surface = CalcColors.Background,
    onSurface = CalcColors.TextPrimary,
    surfaceVariant = CalcColors.KeyNumber,
    error = CalcColors.Danger
)

/** The app is dark-only by design. */
@Composable
fun SmartCalcTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = DarkColors, typography = Typography(), content = content)
}
