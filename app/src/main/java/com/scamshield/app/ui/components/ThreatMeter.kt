package com.scamshield.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.model.ThreatLevel

// Threat level colors
private val SafeColor = Color(0xFF4CAF50)
private val LowColor = Color(0xFF8BC34A)
private val MediumColor = Color(0xFFFFC107)
private val HighColor = Color(0xFFFF9800)
private val CriticalColor = Color(0xFFF44336)

/**
 * Visual threat meter showing current call risk level.
 * Large, easy to understand circular gauge for elderly users.
 *
 * Features:
 * - Animated circular gauge visualization
 * - Color transitions based on threat level
 * - Large percentage display
 * - Clear threat level label
 */
@Composable
fun ThreatMeter(
    threatLevel: ThreatLevel,
    modifier: Modifier = Modifier,
    score: Int = threatLevel.score
) {
    // Animate the score value
    val animatedScore by animateFloatAsState(
        targetValue = score.toFloat(),
        animationSpec = tween(
            durationMillis = 1000,
            easing = FastOutSlowInEasing
        ),
        label = "scoreAnimation"
    )

    // Animate the color based on threat level
    val gaugeColor by animateColorAsState(
        targetValue = getThreatColor(threatLevel),
        animationSpec = tween(durationMillis = 500),
        label = "colorAnimation"
    )

    // Background track color
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(
        modifier = modifier.padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Circular Gauge
        Box(
            modifier = Modifier.size(200.dp),
            contentAlignment = Alignment.Center
        ) {
            // Draw the gauge
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 24.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    (size.width - diameter) / 2,
                    (size.height - diameter) / 2
                )
                val arcSize = Size(diameter, diameter)

                // Start angle at bottom-left, sweep 270 degrees (3/4 circle)
                val startAngle = 135f
                val sweepAngle = 270f

                // Background track
                drawArc(
                    color = trackColor,
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Filled arc based on score
                val filledSweep = (animatedScore / 100f) * sweepAngle
                drawArc(
                    color = gaugeColor,
                    startAngle = startAngle,
                    sweepAngle = filledSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            // Center content - Score percentage
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "${animatedScore.toInt()}%",
                    fontSize = 48.sp,
                    fontWeight = FontWeight.Bold,
                    color = gaugeColor
                )
                Text(
                    text = "Risk",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Threat level label
        Text(
            text = threatLevel.displayName,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = gaugeColor
        )

        Spacer(modifier = Modifier.height(8.dp))

        // Description
        Text(
            text = threatLevel.description,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Threat level indicators
        ThreatLevelLegend(currentLevel = threatLevel)
    }
}

/**
 * Returns the color for a given threat level.
 */
private fun getThreatColor(level: ThreatLevel): Color {
    return when (level) {
        ThreatLevel.SAFE -> SafeColor
        ThreatLevel.LOW -> LowColor
        ThreatLevel.MEDIUM -> MediumColor
        ThreatLevel.HIGH -> HighColor
        ThreatLevel.CRITICAL -> CriticalColor
    }
}

/**
 * Shows a legend of all threat levels with the current one highlighted.
 */
@Composable
private fun ThreatLevelLegend(currentLevel: ThreatLevel) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        ThreatLevel.entries.forEach { level ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Canvas(
                    modifier = Modifier.size(12.dp)
                ) {
                    drawCircle(
                        color = if (level == currentLevel)
                            getThreatColor(level)
                        else
                            getThreatColor(level).copy(alpha = 0.3f)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = when (level) {
                        ThreatLevel.SAFE -> "Safe"
                        ThreatLevel.LOW -> "Low"
                        ThreatLevel.MEDIUM -> "Med"
                        ThreatLevel.HIGH -> "High"
                        ThreatLevel.CRITICAL -> "!"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (level == currentLevel)
                        getThreatColor(level)
                    else
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    fontWeight = if (level == currentLevel) FontWeight.Bold else FontWeight.Normal
                )
            }
        }
    }
}

/**
 * Compact version of ThreatMeter for use in overlays and notifications.
 */
@Composable
fun CompactThreatMeter(
    threatLevel: ThreatLevel,
    modifier: Modifier = Modifier,
    score: Int = threatLevel.score
) {
    val gaugeColor = getThreatColor(threatLevel)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Mini gauge
        Box(
            modifier = Modifier.size(48.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokeWidth = 6.dp.toPx()
                val diameter = size.minDimension - strokeWidth
                val topLeft = Offset(
                    (size.width - diameter) / 2,
                    (size.height - diameter) / 2
                )
                val arcSize = Size(diameter, diameter)
                val startAngle = 135f
                val sweepAngle = 270f

                // Background
                drawArc(
                    color = Color.Gray.copy(alpha = 0.3f),
                    startAngle = startAngle,
                    sweepAngle = sweepAngle,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )

                // Filled
                val filledSweep = (score / 100f) * sweepAngle
                drawArc(
                    color = gaugeColor,
                    startAngle = startAngle,
                    sweepAngle = filledSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                )
            }

            Text(
                text = "$score",
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = gaugeColor
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Column {
            Text(
                text = threatLevel.displayName,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = gaugeColor
            )
            Text(
                text = threatLevel.description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
