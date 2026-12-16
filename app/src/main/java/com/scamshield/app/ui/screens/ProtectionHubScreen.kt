package com.scamshield.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.ProtectionStatusCard
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.AmberWarning
import com.scamshield.app.ui.theme.CrimsonAlert
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.EmeraldTrustContainer
import com.scamshield.app.ui.theme.RakshakElevation
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.TabularNumberStyle
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase UI-5 Security & AI Protection Dashboard backed strictly by real Room records,
 * live sherpa-onnx speech status & inference latencies, and real device permissions.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ProtectionHubScreen(
    isProtectionEnabled: Boolean = true,
    detectionCount: Int = 0,
    latestThreatLevel: ThreatLevel? = null,
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    engineReady: Boolean = true,
    engineMessage: String = "sherpa-onnx Whisper Tiny INT8 + Silero VAD v4 (100% offline)",
    localDetections: List<DetectionEntity> = emptyList(),
    messageScans: List<MessageScanEntity> = emptyList(),
    latestAlertModel: ScamAlertUiModel? = null,
    isDefaultDialer: Boolean = false,
    hasMicPermission: Boolean = false,
    hasContactsPermission: Boolean = false,
    hasCallLogPermission: Boolean = false,
    hasNotificationsPermission: Boolean = false,
    storedBytes: Long = 0L,
    onOpenStartCall: () -> Unit = {},
    onOpenDemoMode: () -> Unit = {},
    onOpenScamAlert: () -> Unit = {},
    onOpenHistory: () -> Unit = {},
    onOpenDetectionDetail: (Long) -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenPrivacy: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onOpenSettings: () -> Unit = {}
) {
    val telemetry = remember(localDetections, messageScans) {
        buildProtectionTelemetry(localDetections, messageScans)
    }
    val effectiveCallCount = maxOf(detectionCount, telemetry.totalCallDetections)
    val recentDetections = remember(localDetections) { localDetections.take(3) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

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
                .testTag("protection_dashboard_list")
                .padding(paddingValues)
                .padding(horizontal = RakshakSpacing.md),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm),
            contentPadding = PaddingValues(top = RakshakSpacing.xs, bottom = 96.dp)
        ) {
            // 1. Flagship Hero Protection Card
            item {
                ProtectionStatusCard(
                    title = if (isProtectionEnabled) "AI Scam Guard Active" else "Protection Paused",
                    subtitle = "${speechStatus.activeModelName} • Zero cloud AI uploads",
                    isProtectionActive = isProtectionEnabled,
                    badgeLabel = if (engineReady) "OFFLINE AI READY" else "MODEL CHECK",
                    secondaryMetric = "$effectiveCallCount call log(s) • ${telemetry.totalMessageScans} message scan(s)"
                )
            }

            // 2. Primary Call & Quick Protection Tools (visible above the fold)
            item {
                PrimaryButton(
                    text = "Start / Join Protected VoIP Call",
                    icon = Icons.Default.Call,
                    onClick = onOpenStartCall
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        QuickToolCard(
                            icon = Icons.Default.Science,
                            title = "Demo Mode",
                            subtitle = "Test Hinglish rules",
                            onClick = onOpenDemoMode,
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolCard(
                            icon = Icons.Default.Warning,
                            title = "Scam Alert",
                            subtitle = latestThreatLevel?.displayName ?: "Status Ready",
                            onClick = onOpenScamAlert,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        QuickToolCard(
                            icon = Icons.Default.History,
                            title = "History",
                            subtitle = "$effectiveCallCount call alert(s)",
                            onClick = onOpenHistory,
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolCard(
                            icon = Icons.Default.Lock,
                            title = "Privacy Centre",
                            subtitle = "0 cloud uploads",
                            onClick = onOpenPrivacy,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // 3. Offline AI Readiness & Real Latency Telemetry
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RakshakRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
                ) {
                    Column(
                        modifier = Modifier.padding(RakshakSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Speed,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "On-Device AI & Latency Metrics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        TelemetryMetricRow(
                            label = "Speech Engine",
                            value = if (engineReady) "Offline Ready" else "Needs Check",
                            highlightColor = if (engineReady) EmeraldTrust else AmberWarning
                        )
                        Text(
                            text = engineMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TelemetryMetricRow(
                            label = "Last ASR Inference Latency",
                            value = if (speechStatus.lastInferenceLatencyMs > 0L) {
                                "${speechStatus.lastInferenceLatencyMs} ms"
                            } else {
                                "Not measured yet"
                            }
                        )
                        TelemetryMetricRow(
                            label = "Last Scam Alert Latency",
                            value = latestAlertModel?.detectionLatencyMs?.let { "$it ms (Target < 3000 ms)" }
                                ?: "Run Demo Mode or VoIP call"
                        )
                        TelemetryMetricRow(
                            label = "Cellular SIM Audio Policy",
                            value = "Live audio unavailable (VoIP only)",
                            highlightColor = AmberWarning
                        )
                    }
                }
            }

            // 4. Real Risk Distribution Card (Calls + Messages)
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RakshakRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
                ) {
                    Column(
                        modifier = Modifier.padding(RakshakSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
                    ) {
                        Text(
                            text = "Real Risk Distribution (Local DB)",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        DistributionSection(
                            heading = "Voice Call Logs (${telemetry.totalCallDetections})",
                            high = telemetry.highRiskCalls,
                            medium = telemetry.mediumRiskCalls,
                            low = telemetry.lowOrSafeCalls,
                            total = telemetry.totalCallDetections
                        )

                        DistributionSection(
                            heading = "Message Scans (${telemetry.totalMessageScans})",
                            high = telemetry.highRiskMessages,
                            medium = telemetry.mediumRiskMessages,
                            low = telemetry.lowRiskMessages,
                            total = telemetry.totalMessageScans
                        )
                    }
                }
            }

            // 5. Device & Permission Readiness Summary
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenSettings),
                    shape = RoundedCornerShape(RakshakRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
                ) {
                    Column(
                        modifier = Modifier.padding(RakshakSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Device & Permission Readiness",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs),
                            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                        ) {
                            ReadinessStatusPill("Offline AI", engineReady)
                            ReadinessStatusPill("Microphone", hasMicPermission)
                            ReadinessStatusPill("Default Phone", isDefaultDialer)
                            ReadinessStatusPill("Contacts", hasContactsPermission)
                            ReadinessStatusPill("Call Log", hasCallLogPermission)
                            ReadinessStatusPill("Alerts", hasNotificationsPermission)
                        }
                    }
                }
            }

            // 6. Recent Stored Alerts (Zero fabricated entries)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = RakshakSpacing.xxs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recent Alerts ($effectiveCallCount)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "View History",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.clickable(onClick = onOpenHistory)
                    )
                }
            }

            if (recentDetections.isEmpty()) {
                item {
                    WarningBanner(
                        title = "No Recent Scam Alerts",
                        reason = "No call alerts have been logged locally yet. Start a LiveKit VoIP call or test Demo Mode to evaluate live detection.",
                        tone = BannerTone.INFO
                    )
                }
            } else {
                items(recentDetections, key = { "prot_det_${it.id}" }) { entity ->
                    val level = if (entity.userMarkedSafe) {
                        ThreatLevel.SAFE
                    } else {
                        runCatching { ThreatLevel.valueOf(entity.threatLevel) }.getOrDefault(ThreatLevel.HIGH)
                    }
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenDetectionDetail(entity.id) },
                        shape = RoundedCornerShape(RakshakRadius.md),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                                ) {
                                    RiskBadge(level = level)
                                    Text(
                                        text = entity.scamType,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${entity.phoneNumber ?: "VoIP Session"} • ${dateFormat.format(Date(entity.timestamp))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(Icons.Default.ChevronRight, contentDescription = null)
                        }
                    }
                }
            }

            // 7. Additional Tools & Storage Links
            item {
                ProtectionNavRow(
                    icon = Icons.AutoMirrored.Filled.Message,
                    title = "Offline Message Scanner",
                    subtitle = "${telemetry.totalMessageScans} scan(s) logged • Zero READ_SMS",
                    onClick = onOpenMessages
                )
            }

            item {
                ProtectionNavRow(
                    icon = Icons.Default.GraphicEq,
                    title = "Audio Streams",
                    subtitle = if (storedBytes > 0L) {
                        "Stream A & B PCM • $storedBytes B local DB"
                    } else {
                        "Inspect live Stream A (Mic) & Stream B (Remote WebRTC) PCM"
                    },
                    onClick = onOpenDiagnostics
                )
            }

            // 8. Educational Safety Tips
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RakshakRadius.lg),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier.padding(RakshakSpacing.md),
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                        ) {
                            Icon(Icons.Default.Lightbulb, contentDescription = null, tint = AmberWarning)
                            Text(
                                text = "Scam Safety Guidelines",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        SafetyTipRow("Digital Arrest is always fake: Police or CBI never conduct video-call interrogations or ask for bail transfers.")
                        SafetyTipRow("Never enter UPI PIN to receive money: PIN entry only authorizes debits from your account.")
                        SafetyTipRow("Refuse AnyDesk / TeamViewer / APK installs requested by unknown callers or support agents.")
                        SafetyTipRow("Verify bank KYC notices only inside your bank's official app — never via SMS links.")
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickToolCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = RakshakElevation.card)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun TelemetryMetricRow(
    label: String,
    value: String,
    highlightColor: Color? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = TabularNumberStyle.copy(
                fontSize = MaterialTheme.typography.labelLarge.fontSize,
                fontWeight = FontWeight.SemiBold
            ),
            color = highlightColor ?: MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun DistributionSection(
    heading: String,
    high: Int,
    medium: Int,
    low: Int,
    total: Int
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            text = heading,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold
        )
        DistributionBarRow("HIGH RISK", high, total, CrimsonAlert)
        DistributionBarRow("MEDIUM RISK", medium, total, AmberWarning)
        DistributionBarRow("LOW / SAFE", low, total, EmeraldTrust)
    }
}

@Composable
private fun DistributionBarRow(
    label: String,
    count: Int,
    total: Int,
    barColor: Color
) {
    val fraction = if (total > 0) (count.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(90.dp)
        )
        LinearProgressIndicator(
            progress = { fraction },
            color = barColor,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(RakshakRadius.pill))
        )
        Text(
            text = count.toString(),
            style = TabularNumberStyle.copy(
                fontSize = MaterialTheme.typography.labelMedium.fontSize,
                fontWeight = FontWeight.Bold
            ),
            modifier = Modifier.width(28.dp)
        )
    }
}

@Composable
private fun ReadinessStatusPill(label: String, isReady: Boolean) {
    Surface(
        shape = RoundedCornerShape(RakshakRadius.pill),
        color = if (isReady) EmeraldTrustContainer else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = if (isReady) Icons.Default.CheckCircle else Icons.Default.Shield,
                contentDescription = null,
                tint = if (isReady) EmeraldTrust else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (isReady) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SafetyTipRow(tip: String) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
    ) {
        Text(
            text = "•",
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        Text(
            text = tip,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
