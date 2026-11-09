package com.tapovya.app.core.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val DarkColors = darkColorScheme(
    primary = Accent,
    onPrimary = OnAccent,
    primaryContainer = AccentContainer,
    onPrimaryContainer = Accent,
    secondary = TextSecondary,
    onSecondary = Bg,
    secondaryContainer = SurfaceVariant,
    onSecondaryContainer = TextPrimary,
    tertiary = Info,
    onTertiary = Bg,
    tertiaryContainer = InfoContainer,
    onTertiaryContainer = Info,
    background = Bg,
    onBackground = TextPrimary,
    surface = Surface,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceVariant,
    onSurfaceVariant = TextSecondary,
    surfaceTint = Color.Transparent,
    inverseSurface = TextPrimary,
    inverseOnSurface = Bg,
    error = Danger,
    onError = Bg,
    errorContainer = DangerContainer,
    onErrorContainer = Danger,
    outline = Outline,
    outlineVariant = OutlineHigh,
    scrim = Scrim,
)

private val LightColors = lightColorScheme(
    primary = AccentLight,
    onPrimary = OnAccentLight,
    primaryContainer = Color(0xFFE6F2BE),
    onPrimaryContainer = Color(0xFF233000),
    background = BgLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceHighLight,
    onSurfaceVariant = TextSecondaryLight,
    error = Color(0xFFB3271E),
    outline = OutlineLight,
    outlineVariant = Color(0xFFC4C2B8),
)

/** Dark mode is the design reference; light mode is fully supported. */
@Composable
fun TapovyaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = TapovyaTypography,
        shapes = TapovyaShapes,
        content = content,
    )
}
