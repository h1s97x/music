package com.zenkit.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.zenkit.common.designsystem.ZenKitShapes

/** ColorOS-inspired big-radius shapes, aligned with the shared ZenKit card radius. */
val MusicCardShape = RoundedCornerShape(24.dp)
val MusicLargeShape = RoundedCornerShape(28.dp)
val MusicSmallShape = RoundedCornerShape(16.dp)
val MusicPillShape = RoundedCornerShape(percent = 50)

private val LightColors = lightColorScheme(
    primary = Color(0xFF219653),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8F3E2),
    onPrimaryContainer = Color(0xFF0C3A20),
    secondary = Color(0xFF3DB55E),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F4F3),
    onBackground = Color(0xFF121713),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121713),
    surfaceVariant = Color(0xFFEEF2EF),
    onSurfaceVariant = Color(0xFF667069),
    outline = Color(0xFFD6DDD8),
    outlineVariant = Color(0xFFE7ECE9),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FCF86),
    onPrimary = Color(0xFF05301B),
    primaryContainer = Color(0xFF1C3D2A),
    onPrimaryContainer = Color(0xFFCDEFD9),
    secondary = Color(0xFF4FC37B),
    onSecondary = Color(0xFF05301B),
    background = Color(0xFF0E1210),
    onBackground = Color(0xFFEEF3EF),
    surface = Color(0xFF191F1B),
    onSurface = Color(0xFFEEF3EF),
    surfaceVariant = Color(0xFF232B26),
    onSurfaceVariant = Color(0xFF9AA8A0),
    outline = Color(0xFF37433C),
    outlineVariant = Color(0xFF28322C),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
)

private val MusicShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = ZenKitShapes.Card,
    large = MusicCardShape,
    extraLarge = MusicLargeShape,
)

/** App-wide Material 3 theme: light gray canvas, white large-radius cards, ZenKit music green. */
@Composable
fun MusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        shapes = MusicShapes,
        content = content,
    )
}
