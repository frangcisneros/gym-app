package com.gymapp.ui

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

object GymColors {
    val Background = Color(0xFF0E1116)
    val Surface = Color(0xFF161B22)
    val SurfaceVariant = Color(0xFF21262D)
    val Primary = Color(0xFF4C9AFF)
    val CompletedGreen = Color(0xFF3FB950)
    val WarmupAmber = Color(0xFFD29922)
    val FeederTeal = Color(0xFF39C5CF)
    val SupersetViolet = Color(0xFFA371F7)
    val DangerRed = Color(0xFFF85149)
    val TextPrimary = Color(0xFFF0F6FC)
    val TextSecondary = Color(0xFF8B949E)
    val Border = Color(0xFF30363D)
}

private val GymDarkScheme = darkColorScheme(
    primary = GymColors.Primary,
    onPrimary = Color(0xFF001D36),
    primaryContainer = Color(0xFF004A77),
    onPrimaryContainer = Color(0xFFC2E7FF),
    secondary = GymColors.FeederTeal,
    onSecondary = Color(0xFF002022),
    secondaryContainer = Color(0xFF1F333B),
    onSecondaryContainer = Color(0xFFB8EAEE),
    tertiary = GymColors.WarmupAmber,
    background = GymColors.Background,
    onBackground = GymColors.TextPrimary,
    surface = GymColors.Surface,
    onSurface = GymColors.TextPrimary,
    surfaceVariant = GymColors.SurfaceVariant,
    onSurfaceVariant = GymColors.TextSecondary,
    outline = GymColors.Border,
    error = GymColors.DangerRed,
    onError = Color.White
)

private val GymShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun GymTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val colorScheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicDarkColorScheme(context)
    } else {
        GymDarkScheme
    }
    MaterialTheme(
        colorScheme = colorScheme,
        shapes = GymShapes,
        content = content
    )
}
