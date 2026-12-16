package com.scamshield.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class ThemePreference(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Light"),
    DARK("Dark")
}

private val LightColorScheme = lightColorScheme(
    primary = RakshakBlue,
    onPrimary = White,
    primaryContainer = RakshakBlueSoft,
    onPrimaryContainer = RakshakNavy,

    secondary = RakshakTeal,
    onSecondary = White,
    secondaryContainer = EmeraldTrustContainer,
    onSecondaryContainer = SafeGreenDark,

    tertiary = AmberWarning,
    onTertiary = White,
    tertiaryContainer = AmberWarningContainer,
    onTertiaryContainer = Color(0xFF78350F),

    error = CrimsonAlert,
    onError = White,
    errorContainer = CrimsonAlertContainer,
    onErrorContainer = DangerRedDark,

    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = TextSecondaryLight,

    outline = OutlineLight,
    outlineVariant = SurfaceVariantLight
)

private val DarkColorScheme = darkColorScheme(
    primary = RakshakBlueDarkAccent,
    onPrimary = RakshakNavy,
    primaryContainer = RakshakNavyLight,
    onPrimaryContainer = White,

    secondary = EmeraldTrustDark,
    onSecondary = BackgroundDark,
    secondaryContainer = EmeraldTrustDarkContainer,
    onSecondaryContainer = EmeraldTrustDark,

    tertiary = AmberWarningDark,
    onTertiary = BackgroundDark,
    tertiaryContainer = AmberWarningDarkContainer,
    onTertiaryContainer = AmberWarningDark,

    error = CrimsonAlertDark,
    onError = BackgroundDark,
    errorContainer = CrimsonAlertDarkContainer,
    onErrorContainer = CrimsonAlertDark,

    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = TextSecondaryDark,

    outline = OutlineDark,
    outlineVariant = SurfaceVariantDark
)

/**
 * CallRakshak Material 3 theme supporting System/Light/Dark modes, clean Truecaller-inspired
 * palette, modern typography, and shared shape tokens.
 */
@Composable
fun CallRakshakTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val resolvedDark = when (themePreference) {
        ThemePreference.SYSTEM -> darkTheme
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }
    val colorScheme = if (resolvedDark) DarkColorScheme else LightColorScheme

    val view = LocalView.current
    if (!view.isInEditMode && view.context is Activity) {
        SideEffect {
            val window = (view.context as Activity).window
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = !resolvedDark
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = CallRakshakTypography,
        shapes = CallRakshakShapes,
        content = content
    )
}

@Composable
fun ScamShieldTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) = CallRakshakTheme(darkTheme = darkTheme, content = content)
