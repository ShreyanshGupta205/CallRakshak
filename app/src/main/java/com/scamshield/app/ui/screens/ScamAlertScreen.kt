package com.scamshield.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.theme.AmberWarning
import com.scamshield.app.ui.theme.CrimsonAlert
import com.scamshield.app.ui.theme.DangerRed
import com.scamshield.app.ui.theme.DangerRedDark
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.White
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class ScamAlertUiModel(
    val riskLevel: ThreatLevel,
    val headline: String,
    val speakerLabel: String,
    val scamCategory: String,
    val reason: String,
    val safeResponse: String,
    val recommendedAction: String,
    val indicators: List<String> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis(),
    val detectionLatencyMs: Long? = null,
    val isDemoPreview: Boolean = false
) {
    companion object {
        fun noActiveAlert(): ScamAlertUiModel = ScamAlertUiModel(
            riskLevel = ThreatLevel.SAFE,
            headline = "NO ACTIVE SCAM ALERT",
            speakerLabel = "ON-DEVICE MONITOR",
            scamCategory = "Safe / Monitoring Ready",
            reason = "No scam patterns have been detected in the current or recent calls.",
            safeResponse = "Continue normal conversation. CallRakshak will warn you immediately if a threat appears.",
            recommendedAction = "Never share OTPs, PINs, or remote-access codes over phone calls.",
            indicators = emptyList(),
            timestampMs = System.currentTimeMillis(),
            detectionLatencyMs = null,
            isDemoPreview = false
        )
    }
}

/**
 * Dedicated CallRakshak Scam Alert screen with clear reason, speaker attribution,
 * recommended safe response, and immediate End Call action.
 */
@Composable
fun ScamAlertScreen(
    alert: ScamAlertUiModel = ScamAlertUiModel.noActiveAlert(),
    onEndCall: () -> Unit,
    onMarkSafe: () -> Unit,
    onDismiss: () -> Unit
) {
    val bgColor = when (alert.riskLevel) {
        ThreatLevel.CRITICAL -> DangerRedDark
        ThreatLevel.HIGH -> CrimsonAlert
        ThreatLevel.MEDIUM -> AmberWarning
        ThreatLevel.LOW -> Color(0xFFB45309)
        ThreatLevel.SAFE -> EmeraldTrust
    }

    val timeStr = SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(alert.timestampMs))

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(bgColor)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (alert.isDemoPreview) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.25f)
            ) {
                Text(
                    text = "ALERT UI PREVIEW / DEMO",
                    color = White,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }

        Icon(
            imageVector = Icons.Default.Warning,
            contentDescription = "Scam Risk Detected",
            tint = White,
            modifier = Modifier.size(72.dp)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (alert.riskLevel == ThreatLevel.SAFE) "STATUS CHECK" else "SCAM RISK DETECTED",
            fontSize = 26.sp,
            fontWeight = FontWeight.Black,
            color = White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = alert.headline,
            fontSize = 22.sp,
            fontWeight = FontWeight.Bold,
            color = White,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
            RiskBadge(level = alert.riskLevel)
            Surface(
                shape = RoundedCornerShape(RakshakRadius.pill),
                color = Color.Black.copy(alpha = 0.25f)
            ) {
                Text(
                    text = "Risk: ${alert.riskLevel.name}",
                    color = White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(RakshakRadius.pill),
                color = Color.Black.copy(alpha = 0.25f)
            ) {
                Text(
                    text = "Source: ${alert.speakerLabel}",
                    color = White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(containerColor = White)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Category: ${alert.scamCategory}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A1A)
                )
                Text(
                    text = "Why this warning appeared",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = DangerRed
                )
                Text(
                    text = alert.reason,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF212121)
                )
                if (alert.indicators.isNotEmpty()) {
                    Text(
                        text = "Detected signals: ${alert.indicators.joinToString(", ")}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF424242)
                    )
                }
                Text(
                    text = "Suggested safe response",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF0D3B66)
                )
                Text(
                    text = alert.safeResponse,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color(0xFF212121)
                )
                Text(
                    text = "Recommended action: ${alert.recommendedAction}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF424242)
                )
                Text(
                    text = buildString {
                        append("Detected at $timeStr")
                        alert.detectionLatencyMs?.let { append(" • Latency ${it} ms") }
                        append(" • Analyzed 100% on-device")
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF616161)
                )
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onEndCall,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp),
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = White,
                contentColor = DangerRed
            )
        ) {
            Icon(Icons.Default.CallEnd, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Text(
                text = "END CALL NOW",
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedButton(
                onClick = onMarkSafe,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = White)
            ) {
                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Mark Safe")
            }

            TextButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.textButtonColors(contentColor = White)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Dismiss")
            }
        }
    }
}
