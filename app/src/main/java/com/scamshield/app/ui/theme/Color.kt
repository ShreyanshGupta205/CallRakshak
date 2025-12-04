package com.scamshield.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * Scam Shield color palette.
 * Designed for high contrast (7:1 ratio minimum) for elderly users.
 */

// Primary colors - Safe/Protected state
val SafeGreen = Color(0xFF2E7D32)
val SafeGreenLight = Color(0xFF4CAF50)
val SafeGreenDark = Color(0xFF1B5E20)

// Warning colors - Caution state
val WarningYellow = Color(0xFFF9A825)
val WarningOrange = Color(0xFFEF6C00)

// Danger colors - Scam detected
val DangerRed = Color(0xFFD32F2F)
val DangerRedLight = Color(0xFFEF5350)
val DangerRedDark = Color(0xFFB71C1C)

// Neutral colors
val White = Color(0xFFFFFFFF)
val Black = Color(0xFF000000)
val DarkGray = Color(0xFF212121)
val MediumGray = Color(0xFF616161)
val LightGray = Color(0xFFF5F5F5)

// Background colors
val BackgroundLight = Color(0xFFFAFAFA)
val BackgroundDark = Color(0xFF121212)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceDark = Color(0xFF1E1E1E)

// Text colors - High contrast
val TextPrimaryLight = Color(0xFF000000)
val TextPrimaryDark = Color(0xFFFFFFFF)
val TextSecondaryLight = Color(0xFF424242)
val TextSecondaryDark = Color(0xFFE0E0E0)

// Status indicator colors
val StatusProtected = SafeGreen
val StatusMonitoring = Color(0xFF1976D2)
val StatusDisabled = MediumGray
val StatusScamDetected = DangerRed

// Threat level colors (matching ThreatLevel enum)
object ThreatColors {
    val Safe = SafeGreen
    val Low = Color(0xFF8BC34A)
    val Medium = WarningYellow
    val High = WarningOrange
    val Critical = DangerRed
}
