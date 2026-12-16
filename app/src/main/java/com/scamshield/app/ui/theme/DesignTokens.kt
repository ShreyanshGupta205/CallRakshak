package com.scamshield.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * Consistent spacing, corner radii, elevation, and touch-target design tokens
 * for the CallRakshak UI design system.
 */
object RakshakSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp

    /** Minimum accessible Material touch target dimension. */
    val minTouchTarget = 48.dp
    val buttonHeight = 52.dp
}

object RakshakRadius {
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 28.dp
    val pill = 50 // percentage
}

object RakshakElevation {
    val flat = 0.dp
    val card = 1.dp
    val raised = 3.dp
    val floating = 6.dp
    val modal = 10.dp
}

object RakshakIconSize {
    val sm = 16.dp
    val md = 20.dp
    val lg = 24.dp
    val xl = 32.dp
    val hero = 48.dp
}

val CallRakshakShapes = Shapes(
    extraSmall = RoundedCornerShape(RakshakRadius.xs),
    small = RoundedCornerShape(RakshakRadius.sm),
    medium = RoundedCornerShape(RakshakRadius.md),
    large = RoundedCornerShape(RakshakRadius.lg),
    extraLarge = RoundedCornerShape(RakshakRadius.xl)
)
