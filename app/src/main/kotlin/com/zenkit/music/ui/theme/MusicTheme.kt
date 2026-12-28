package com.zenkit.music.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zenkit.common.designsystem.ZenKitShapes

/** ColorOS-inspired big-radius shapes, aligned with the shared ZenKit card radius. */
val MusicCardShape = RoundedCornerShape(24.dp)
val MusicLargeShape = RoundedCornerShape(28.dp)
val MusicSmallShape = RoundedCornerShape(16.dp)
val MusicRowShape = RoundedCornerShape(20.dp)
val MusicPillShape = RoundedCornerShape(percent = 50)

/** Deterministic gradient palette used while album artwork is missing or loading. */
@Immutable
data class ArtTone(
    val start: Color,
    val end: Color,
    val accent: Color,
)

/** Extra semantic colors that Material 3 has no slot for (hairline cards, washes, placeholder art). */
@Immutable
data class MusicColors(
    val cardBorder: Color,
    val selectedBorder: Color,
    val tabTrack: Color,
    val headerWash: Color,
    val miniPlayerShadow: Color,
    val placeholderTones: List<ArtTone>,
)

private val LightPlaceholderTones = listOf(
    ArtTone(Color(0xFFD8F3E2), Color(0xFFB7E5CB), Color(0xFF219653)),
    ArtTone(Color(0xFFD9F0EC), Color(0xFFB4DFD8), Color(0xFF1F8A7A)),
    ArtTone(Color(0xFFDDE8F7), Color(0xFFBAD2F0), Color(0xFF3B6FD4)),
    ArtTone(Color(0xFFE8E2F6), Color(0xFFCDC1EC), Color(0xFF6C55C8)),
    ArtTone(Color(0xFFF7E7D5), Color(0xFFEBCDA9), Color(0xFFB6792B)),
    ArtTone(Color(0xFFF8E0E6), Color(0xFFEEC0CB), Color(0xFFC25573)),
)

private val DarkPlaceholderTones = listOf(
    ArtTone(Color(0xFF1C3D2A), Color(0xFF16301F), Color(0xFF5FCF86)),
    ArtTone(Color(0xFF163A36), Color(0xFF112B28), Color(0xFF4FC3B4)),
    ArtTone(Color(0xFF1B2C46), Color(0xFF152238), Color(0xFF7AA7F0)),
    ArtTone(Color(0xFF2A2342), Color(0xFF1E1933), Color(0xFFB39BEF)),
    ArtTone(Color(0xFF3A2C1C), Color(0xFF2C2013), Color(0xFFE7B36A)),
    ArtTone(Color(0xFF3D2027), Color(0xFF2E171C), Color(0xFFE98AA1)),
)

private val LightColors = lightColorScheme(
    primary = Color(0xFF219653),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8F3E2),
    onPrimaryContainer = Color(0xFF0C3A20),
    secondary = Color(0xFF3DB55E),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE3F5E9),
    onSecondaryContainer = Color(0xFF12351F),
    tertiary = Color(0xFF2F8F83),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFD5EFEA),
    onTertiaryContainer = Color(0xFF0C332E),
    background = Color(0xFFF2F4F3),
    onBackground = Color(0xFF121713),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF121713),
    surfaceVariant = Color(0xFFEEF2EF),
    onSurfaceVariant = Color(0xFF667069),
    surfaceTint = Color.Transparent,
    outline = Color(0xFFD6DDD8),
    outlineVariant = Color(0xFFE7ECE9),
    error = Color(0xFFE5484D),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBE0E1),
    onErrorContainer = Color(0xFF5C1518),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFF2B322D),
    inverseOnSurface = Color(0xFFF0F4F1),
    inversePrimary = Color(0xFF5FCF86),
    surfaceDim = Color(0xFFE6EAE8),
    surfaceBright = Color(0xFFF8FAF9),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFAFCFB),
    surfaceContainer = Color(0xFFF5F8F6),
    surfaceContainerHigh = Color(0xFFEFF3F1),
    surfaceContainerHighest = Color(0xFFE9EEEC),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF5FCF86),
    onPrimary = Color(0xFF05301B),
    primaryContainer = Color(0xFF1C3D2A),
    onPrimaryContainer = Color(0xFFCDEFD9),
    secondary = Color(0xFF4FC37B),
    onSecondary = Color(0xFF05301B),
    secondaryContainer = Color(0xFF1B3A29),
    onSecondaryContainer = Color(0xFFC8EED6),
    tertiary = Color(0xFF56C2B4),
    onTertiary = Color(0xFF003730),
    tertiaryContainer = Color(0xFF143C37),
    onTertiaryContainer = Color(0xFFC2F1EA),
    background = Color(0xFF0E1210),
    onBackground = Color(0xFFEEF3EF),
    surface = Color(0xFF191F1B),
    onSurface = Color(0xFFEEF3EF),
    surfaceVariant = Color(0xFF232B26),
    onSurfaceVariant = Color(0xFF9AA8A0),
    surfaceTint = Color.Transparent,
    outline = Color(0xFF37433C),
    outlineVariant = Color(0xFF28322C),
    error = Color(0xFFFF6B6F),
    onError = Color(0xFF2A0505),
    errorContainer = Color(0xFF4A1417),
    onErrorContainer = Color(0xFFFFDADB),
    scrim = Color(0xFF000000),
    inverseSurface = Color(0xFFE3E8E4),
    inverseOnSurface = Color(0xFF2B322D),
    inversePrimary = Color(0xFF219653),
    surfaceDim = Color(0xFF0E1210),
    surfaceBright = Color(0xFF2A332D),
    surfaceContainerLowest = Color(0xFF0A0D0B),
    surfaceContainerLow = Color(0xFF141815),
    surfaceContainer = Color(0xFF191F1B),
    surfaceContainerHigh = Color(0xFF222924),
    surfaceContainerHighest = Color(0xFF2B342E),
)

private val LightMusicColors = MusicColors(
    cardBorder = Color(0x0F121713),
    selectedBorder = Color(0x38219653),
    tabTrack = Color(0xFFE6ECE8),
    headerWash = Color(0xFFDCF1E5),
    miniPlayerShadow = Color(0x1F0F1F17),
    placeholderTones = LightPlaceholderTones,
)

private val DarkMusicColors = MusicColors(
    cardBorder = Color(0x14FFFFFF),
    selectedBorder = Color(0x4D5FCF86),
    tabTrack = Color(0xFF232B26),
    headerWash = Color(0xFF142E20),
    miniPlayerShadow = Color(0x66000000),
    placeholderTones = DarkPlaceholderTones,
)

private val MusicTypography: Typography = Typography().let { base ->
    base.copy(
        headlineLarge = base.headlineLarge.copy(
            fontSize = 30.sp,
            lineHeight = 36.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.2).sp,
        ),
        headlineMedium = base.headlineMedium.copy(
            fontSize = 26.sp,
            lineHeight = 32.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = (-0.1).sp,
        ),
        headlineSmall = base.headlineSmall.copy(
            fontSize = 22.sp,
            lineHeight = 28.sp,
            fontWeight = FontWeight.Bold,
        ),
        titleLarge = base.titleLarge.copy(
            fontSize = 19.sp,
            lineHeight = 25.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        titleMedium = base.titleMedium.copy(
            fontSize = 16.sp,
            lineHeight = 22.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        titleSmall = base.titleSmall.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        bodyLarge = base.bodyLarge.copy(
            fontSize = 15.sp,
            lineHeight = 21.sp,
            fontWeight = FontWeight.Medium,
        ),
        bodyMedium = base.bodyMedium.copy(
            fontSize = 14.sp,
            lineHeight = 20.sp,
        ),
        bodySmall = base.bodySmall.copy(
            fontSize = 12.sp,
            lineHeight = 16.sp,
        ),
        labelLarge = base.labelLarge.copy(
            fontSize = 13.sp,
            lineHeight = 18.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        labelMedium = base.labelMedium.copy(
            fontSize = 11.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.3.sp,
        ),
        labelSmall = base.labelSmall.copy(
            fontSize = 10.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.Medium,
            letterSpacing = 0.4.sp,
        ),
    )
}

private val MusicShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = ZenKitShapes.Card,
    large = MusicCardShape,
    extraLarge = MusicLargeShape,
)

val LocalMusicColors = staticCompositionLocalOf { LightMusicColors }

/** Shorthand accessor for the app's extended color tokens. */
object MusicDesign {
    val colors: MusicColors
        @Composable
        @ReadOnlyComposable
        get() = LocalMusicColors.current
}

/** App-wide Material 3 theme: light gray canvas, white large-radius cards, ZenKit music green. */
@Composable
fun MusicTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    CompositionLocalProvider(
        LocalMusicColors provides if (darkTheme) DarkMusicColors else LightMusicColors,
    ) {
        MaterialTheme(
            colorScheme = if (darkTheme) DarkColors else LightColors,
            shapes = MusicShapes,
            typography = MusicTypography,
            content = content,
        )
    }
}
