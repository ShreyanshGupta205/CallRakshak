package com.scamshield.app.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * CallRakshak color palette.
 * Inspired by modern, trustworthy caller-ID and phone utility apps:
 * Deep Navy, Crisp Caller Blue, Emerald Trust Green, Clean Slate surfaces,
 * Amber caution, and High-Visibility Crimson alerts.
 */

// Core Brand Colors
val RakshakNavy = Color(0xFF0A2540)
val RakshakNavyLight = Color(0xFF163A5F)
val RakshakBlue = Color(0xFF1565C0)
val RakshakBrightBlue = Color(0xFF1E88E5)
val RakshakBlueSoft = Color(0xFFE3F2FD)
val RakshakBlueDarkAccent = Color(0xFF60A5FA)

// Legacy aliases preserved for incremental migration in Phases UI-2..6
val RakshakIndigo = RakshakNavy
val RakshakIndigoLight = Color(0xFF1E56A0)
val RakshakTeal = Color(0xFF0F766E)
val RakshakTealLight = Color(0xFF2DD4BF)
val RakshakSaffron = Color(0xFFF59E0B)

// Trust / Safe Status
val EmeraldTrust = Color(0xFF16A34A)
val EmeraldTrustContainer = Color(0xFFDCFCE7)
val EmeraldTrustDark = Color(0xFF34D399)
val EmeraldTrustDarkContainer = Color(0xFF064E3B)
val SafeGreen = EmeraldTrust
val SafeGreenLight = Color(0xFF22C55E)
val SafeGreenDark = Color(0xFF15803D)

// Caution / Medium Risk
val AmberWarning = Color(0xFFD97706)
val AmberWarningContainer = Color(0xFFFEF3C7)
val AmberWarningDark = Color(0xFFFBBF24)
val AmberWarningDarkContainer = Color(0xFF78350F)
val WarningYellow = Color(0xFFF59E0B)
val WarningOrange = Color(0xFFEA580C)

// Critical / High Scam Risk
val CrimsonAlert = Color(0xFFDC2626)
val CrimsonAlertContainer = Color(0xFFFEE2E2)
val CrimsonAlertDark = Color(0xFFF87171)
val CrimsonAlertDarkContainer = Color(0xFF7F1D1D)
val DangerRed = CrimsonAlert
val DangerRedLight = Color(0xFFEF4444)
val DangerRedDark = Color(0xFFB91C1C)

// Neutral Light & Dark Surfaces
val White = Color(0xFFFFFFFF)
val Black = Color(0xFF000000)
val BackgroundLight = Color(0xFFF5F7FB)
val SurfaceLight = Color(0xFFFFFFFF)
val SurfaceVariantLight = Color(0xFFEAEEF5)
val OutlineLight = Color(0xFFCBD5E1)
val TextPrimaryLight = Color(0xFF0F172A)
val TextSecondaryLight = Color(0xFF475569)

val BackgroundDark = Color(0xFF0B1220)
val SurfaceDark = Color(0xFF131D31)
val SurfaceVariantDark = Color(0xFF1C2A44)
val OutlineDark = Color(0xFF334155)
val TextPrimaryDark = Color(0xFFF8FAFC)
val TextSecondaryDark = Color(0xFF94A3B8)

val DarkGray = SurfaceVariantDark
val MediumGray = Color(0xFF64748B)
val LightGray = SurfaceVariantLight

// Semantic Status Aliases
val StatusProtected = EmeraldTrust
val StatusMonitoring = RakshakBrightBlue
val StatusDisabled = MediumGray
val StatusScamDetected = CrimsonAlert

// Avatar deterministic pastel tones
val AvatarPalette = listOf(
    Color(0xFF1565C0),
    Color(0xFF0F766E),
    Color(0xFF4F46E5),
    Color(0xFF0284C7),
    Color(0xFF7C3AED),
    Color(0xFF0D9488)
)

object ThreatColors {
    val Safe = EmeraldTrust
    val Low = Color(0xFF22C55E)
    val Medium = WarningYellow
    val High = WarningOrange
    val Critical = CrimsonAlert
}
