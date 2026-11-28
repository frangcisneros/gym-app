package com.gymapp.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object GymColors {
    val Background = Color(0xFF0E1116)
    val Surface = Color(0xFF161B22)
    val SurfaceVariant = Color(0xFF21262D)
    val Primary = Color(0xFF2F81F7)
    val CompletedGreen = Color(0xFF2EA043)
    val WarmupAmber = Color(0xFFD29922)
    val DangerRed = Color(0xFFF85149)
    val TextPrimary = Color(0xFFF0F6FC)
    val TextSecondary = Color(0xFF8B949E)
    val Border = Color(0xFF30363D)
}

private val GymDarkScheme = darkColorScheme(
    primary = GymColors.Primary,
    onPrimary = Color.White,
    background = GymColors.Background,
    onBackground = GymColors.TextPrimary,
    surface = GymColors.Surface,
    onSurface = GymColors.TextPrimary,
    surfaceVariant = GymColors.SurfaceVariant,
    onSurfaceVariant = GymColors.TextSecondary,
    error = GymColors.DangerRed,
    onError = Color.White
)

@Composable
fun GymTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = GymDarkScheme,
        content = content
    )
}
