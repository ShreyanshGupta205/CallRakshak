package com.scamshield.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Light color scheme - High contrast for readability.
 */
private val LightColorScheme = lightColorScheme(
    primary = SafeGreen,
    onPrimary = White,
    primaryContainer = SafeGreenLight,
    onPrimaryContainer = SafeGreenDark,

    secondary = StatusMonitoring,
    onSecondary = White,
    secondaryContainer = StatusMonitoring.copy(alpha = 0.2f),
    onSecondaryContainer = StatusMonitoring,

    tertiary = WarningOrange,
    onTertiary = White,
    tertiaryContainer = WarningYellow,
    onTertiaryContainer = Black,

    error = DangerRed,
    onError = White,
    errorContainer = DangerRedLight,
    onErrorContainer = DangerRedDark,

    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = LightGray,
    onSurfaceVariant = TextSecondaryLight,

    outline = MediumGray,
    outlineVariant = LightGray
)

/**
 * Dark color scheme - High contrast maintained.
 */
private val DarkColorScheme = darkColorScheme(
    primary = SafeGreenLight,
    onPrimary = Black,
    primaryContainer = SafeGreenDark,
    onPrimaryContainer = SafeGreenLight,

    secondary = StatusMonitoring,
    onSecondary = White,
    secondaryContainer = StatusMonitoring.copy(alpha = 0.3f),
    onSecondaryContainer = White,

    tertiary = WarningYellow,
    onTertiary = Black,
    tertiaryContainer = WarningOrange,
    onTertiaryContainer = White,

    error = DangerRedLight,
    onError = Black,
    errorContainer = DangerRedDark,
    onErrorContainer = DangerRedLight,

    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = DarkGray,
    onSurfaceVariant = TextSecondaryDark,

    outline = MediumGray,
    outlineVariant = DarkGray
)

/**
 * Scam Shield theme.
 * Prioritizes accessibility for elderly users:
 * - High contrast (7:1 ratio minimum)
 * - Large typography
 * - Clear visual hierarchy
 */
@Composable
fun ScamShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as Activity).window
            window.statusBarColor = colorScheme.background.toArgb()
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !darkTheme
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ScamShieldTypography,
        content = content
    )
}
