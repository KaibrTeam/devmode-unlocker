package com.devmode.unlocker.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.MaterialTheme
import androidx.tv.material3.darkColorScheme

val BgDark = Color(0xFF0D0D1A)
val BgCard = Color(0xFF1A1A2E)
val AccentGreen = Color(0xFF00E676)
val AccentTeal = Color(0xFF80CBC4)
val TextPrimary = Color(0xFFFFFFFF)
val TextSecondary = Color(0xFFB0B0B0)
val ErrorRed = Color(0xFFFF5252)
val WarningYellow = Color(0xFFFFD740)
val SuccessGreen = Color(0xFF69F0AE)

@OptIn(ExperimentalTvMaterial3Api::class)
private val DarkColorScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = BgDark,
    secondary = AccentTeal,
    onSecondary = BgDark,
    background = BgDark,
    onBackground = TextPrimary,
    surface = BgCard,
    onSurface = TextPrimary,
    error = ErrorRed,
    onError = TextPrimary
)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DevModeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkColorScheme,
        content = content
    )
}
