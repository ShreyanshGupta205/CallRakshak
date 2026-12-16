package com.scamshield.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.ProtectionStatusCard
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.theme.RakshakElevation
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing

/**
 * Protection tab hub linking real on-device AI telemetry, Room detection history,
 * Demo Mode, Privacy Centre, and Audio Diagnostics (full metrics dashboard expands in Phase UI-5).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProtectionHubScreen(
    isProtectionEnabled: Boolean = true,
    detectionCount: Int = 0,
    latestThreatLevel: ThreatLevel? = null,
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    onOpenStartCall: () -> Unit = {},
    onOpenDemoMode: () -> Unit = {},
    onOpenScamAlert: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Protection", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Default.Settings, contentDescription = "Settings")
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = RakshakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm),
            contentPadding = PaddingValues(top = RakshakSpacing.xs, bottom = 92.dp)
        ) {
            item {
                ProtectionStatusCard(
                    title = if (isProtectionEnabled) "AI Scam Guard Active" else "Protection Paused",
                    subtitle = "${speechStatus.activeModelName} • Local on-device evaluation",
                    isProtectionActive = isProtectionEnabled,
                    secondaryMetric = if (detectionCount > 0) {
                        "$detectionCount local detection log(s)"
                    } else {
                        "No scam alerts logged locally"
                    }
                )
            }

            item {
                PrimaryButton(
                    text = "Start / Join Protected VoIP Call",
                    icon = Icons.Default.Call,
                    onClick = onOpenStartCall
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.Science,
                    title = "Demo Mode",
                    subtitle = "Test offline Hinglish & English scam rules",
                    onClick = onOpenDemoMode
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.Warning,
                    title = "Scam Alert",
                    subtitle = latestThreatLevel?.let { "Latest: ${it.displayName}" } ?: "No alerts yet",
                    trailingBadge = latestThreatLevel,
                    onClick = onOpenScamAlert
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.History,
                    title = "Scam Detection History",
                    subtitle = if (detectionCount == 0) "No logs yet" else "$detectionCount alert log(s) stored locally",
                    onClick = onOpenHistory
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.Lock,
                    title = "Privacy Centre",
                    subtitle = "0 cloud AI uploads • Inspect or delete local metadata",
                    onClick = onOpenPrivacy
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.GraphicEq,
                    title = "Audio Streams",
                    subtitle = "Inspect live Stream A (Mic) & Stream B (Remote WebRTC) PCM",
                    onClick = onOpenDiagnostics
                )
            }
        }
    }
}

@Composable
private fun ProtectionNavRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    trailingBadge: ThreatLevel? = null,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RakshakSpacing.md, vertical = RakshakSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (trailingBadge != null) {
                RiskBadge(level = trailingBadge)
            }
            Spacer(Modifier.width(4.dp))
            Icon(
                imageVector = Icons.Default.ChevronRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
