package com.scamshield.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Light color scheme - High contrast for readability.
 */
private val LightColorScheme = lightColorScheme(
    primary = RakshakIndigo,
    onPrimary = White,
    primaryContainer = Color(0xFFD6E6F5),
    onPrimaryContainer = RakshakIndigo,

    secondary = RakshakTeal,
    onSecondary = White,
    secondaryContainer = Color(0xFFD0ECE8),
    onSecondaryContainer = RakshakTeal,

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
    primary = RakshakTealLight,
    onPrimary = Black,
    primaryContainer = RakshakIndigo,
    onPrimaryContainer = White,

    secondary = RakshakIndigoLight,
    onSecondary = White,
    secondaryContainer = RakshakTeal.copy(alpha = 0.35f),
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
 * CallRakshak theme.
 * Prioritizes accessibility and clear visual hierarchy during active calls.
 */
@Composable
fun CallRakshakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode && view.context is Activity) {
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

@Composable
fun ScamShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = CallRakshakTheme(darkTheme = darkTheme, content = content)
