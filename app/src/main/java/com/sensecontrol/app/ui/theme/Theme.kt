package com.sensecontrol.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val BgDark = Color(0xFF0A0E17)
val SurfaceCard = Color(0xFF131B2E)
val SurfaceCardAlt = Color(0xFF1A243B)
val BorderSubtle = Color(0xFF24304C)

val EyeAccent = Color(0xFF38BDF8)
val HandAccent = Color(0xFFA78BFA)
val VoiceAccent = Color(0xFF34D399)
val AmberAccent = Color(0xFFFBBF24)
val DangerAccent = Color(0xFFF87171)

val TextPrimary = Color(0xFFF1F5F9)
val TextSecondary = Color(0xFF94A3B8)

private val SenseDarkColors = darkColorScheme(
    primary = EyeAccent,
    secondary = HandAccent,
    tertiary = VoiceAccent,
    background = BgDark,
    surface = SurfaceCard,
    surfaceVariant = SurfaceCardAlt,
    onPrimary = Color(0xFF06131F),
    onSecondary = Color(0xFF160B2E),
    onTertiary = Color(0xFF052419),
    onBackground = TextPrimary,
    onSurface = TextPrimary,
    onSurfaceVariant = TextSecondary,
    error = DangerAccent
)

@Composable
fun SenseControlTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = SenseDarkColors,
        content = content
    )
}
