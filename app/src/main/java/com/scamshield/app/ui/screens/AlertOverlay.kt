package com.scamshield.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.detection.ThreatAssessment
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.theme.DangerRed
import com.scamshield.app.ui.theme.White

/**
 * Simple alert overlay for in-app display.
 * Uses the service AlertOverlays for system overlay windows.
 *
 * Accessibility:
 * - Large text (48sp headers, 24sp body)
 * - High contrast colors
 * - 80dp button height
 * - 60dp minimum touch targets
 */
@Composable
fun AlertOverlay(
    assessment: ThreatAssessment? = null,
    onDismiss: () -> Unit = {},
    onEndCall: () -> Unit = {},
    onMarkSafe: () -> Unit = {}
) {
    val threatLevel = assessment?.level ?: ThreatLevel.MEDIUM
    val backgroundColor = when (threatLevel) {
        ThreatLevel.CRITICAL -> DangerRed
        ThreatLevel.HIGH -> Color(0xFFFF9800)
        ThreatLevel.MEDIUM -> Color(0xFFFFEB3B)
        else -> Color(0xFF4CAF50)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(backgroundColor)
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        // Warning Icon
        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Warning",
            modifier = Modifier.size(100.dp),
            tint = White
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Main Title
        Text(
            text = when (threatLevel) {
                ThreatLevel.CRITICAL -> "DANGER!"
                ThreatLevel.HIGH -> "WARNING"
                else -> "CAUTION"
            },
            fontSize = 48.sp,
            fontWeight = FontWeight.Black,
            color = White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Subtitle
        Text(
            text = "CallRakshak Scam Warning",
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold,
            color = White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Scam Type
        assessment?.scamType?.let { scamType ->
            Text(
                text = scamType.displayName,
                fontSize = 24.sp,
                fontWeight = FontWeight.Medium,
                color = White.copy(alpha = 0.9f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = assessment?.explanation?.takeIf { it.isNotBlank() } ?: scamType.warningMessage,
                fontSize = 20.sp,
                color = White,
                textAlign = TextAlign.Center,
                lineHeight = 28.sp,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }

        Spacer(modifier = Modifier.height(40.dp))

        // END CALL Button - Giant, 80dp height
        Button(
            onClick = onEndCall,
            modifier = Modifier
                .fillMaxWidth()
                .height(80.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp)
        ) {
            Icon(
                imageVector = Icons.Default.CallEnd,
                contentDescription = null,
                modifier = Modifier.size(32.dp),
                tint = DangerRed
            )
            Text(
                text = "  END CALL NOW",
                fontSize = 24.sp,
                fontWeight = FontWeight.Bold,
                color = DangerRed
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        // I Know This Caller Button
        OutlinedButton(
            onClick = onMarkSafe,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = White
            )
        ) {
            Text(
                text = "I Know This Caller",
                fontSize = 20.sp,
                color = White
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        // Dismiss Button
        OutlinedButton(
            onClick = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = White.copy(alpha = 0.7f)
            )
        ) {
            Text(
                text = "Dismiss",
                fontSize = 18.sp,
                color = White.copy(alpha = 0.7f)
            )
        }
    }
}
