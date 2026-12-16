package com.scamshield.app.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.messages.MessageScanResult
import com.scamshield.app.messages.UrlRiskStatus
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.EmptyState
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.RakshakElevation
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase UI-4 Offline SMS Scam & Phishing Link Scanner screen.
 * Supports paste and Android Share -> CallRakshak without requesting READ_SMS
 * or showing a fake SMS inbox. Stores scan metadata only (never raw SMS bodies).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MessagesHubScreen(
    inputText: String = "",
    wasSharedInput: Boolean = false,
    latestResult: MessageScanResult? = null,
    scanHistory: List<MessageScanEntity> = emptyList(),
    onInputChange: (String) -> Unit = {},
    onScanClick: () -> Unit = {},
    onClearInput: () -> Unit = {},
    onDeleteScanRecord: (Long) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onOpenDemoMode: () -> Unit = {},
    onOpenPrivacyCentre: () -> Unit = {}
) {
    val clipboard = LocalClipboardManager.current
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Messages", fontWeight = FontWeight.Bold) },
                actions = {
                    IconButton(onClick = onOpenPrivacyCentre) {
                        Icon(Icons.Default.Lock, contentDescription = "Privacy Centre")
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
            // Honest Android SMS permission & inbox disclosure
            item {
                WarningBanner(
                    title = "No SMS Inbox Access",
                    reason = "CallRakshak is your Default Phone app (ROLE_DIALER), not a default SMS app. It never reads your SMS inbox (no READ_SMS) and never saves scanned message bodies.",
                    tone = BannerTone.INFO
                )
            }

            if (wasSharedInput && inputText.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(RakshakRadius.pill),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "Shared into CallRakshak — review text below before scanning",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            // Paste / Shared Message Input Card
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Offline Scam & Link Scanner",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Row {
                                TextButton(
                                    onClick = {
                                        val clipText = clipboard.getText()?.text.orEmpty()
                                        if (clipText.isNotBlank()) {
                                            onInputChange(clipText)
                                        }
                                    }
                                ) {
                                    Icon(Icons.Default.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Paste")
                                }
                                if (inputText.isNotEmpty()) {
                                    IconButton(onClick = onClearInput) {
                                        Icon(Icons.Default.Clear, contentDescription = "Clear message")
                                    }
                                }
                            }
                        }

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            label = { Text("Paste suspicious SMS, Hinglish text, or link") },
                            placeholder = {
                                Text("Example: Your bank account will be blocked today. Update KYC at http://...")
                            },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(RakshakRadius.md),
                            modifier = Modifier.fillMaxWidth()
                        )

                        // Try Sample Pills (explicitly fills input for local test; does not add fake history)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                        ) {
                            AssistChip(
                                onClick = {
                                    onInputChange("Your bank account will be blocked in 10 minutes. Click http://sbi-kyc-update.xyz to verify KYC immediately.")
                                },
                                label = { Text("Sample: Fake KYC") }
                            )
                            AssistChip(
                                onClick = {
                                    onInputChange("Aapka India Post parcel customs me ruka hai, turant bit.ly/parcel-fee par Rs 25 pay karein.")
                                },
                                label = { Text("Sample: Hinglish Parcel") }
                            )
                            AssistChip(
                                onClick = {
                                    onInputChange("Your monthly statement is available in your official banking application. Never share your OTP with anyone.")
                                },
                                label = { Text("Sample: Safe Alert") }
                            )
                        }

                        PrimaryButton(
                            text = "Scan Message Offline",
                            icon = Icons.Default.Security,
                            enabled = inputText.isNotBlank(),
                            onClick = onScanClick
                        )
                    }
                }
            }

            // Offline Scan Result Panel
            if (latestResult != null) {
                item {
                    val bannerTone = when (latestResult.riskLevel) {
                        ThreatLevel.HIGH, ThreatLevel.CRITICAL -> BannerTone.HIGH_RISK
                        ThreatLevel.MEDIUM -> BannerTone.WARNING
                        ThreatLevel.LOW, ThreatLevel.SAFE -> BannerTone.INFO
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)) {
                        RiskBadge(level = latestResult.riskLevel)
                        WarningBanner(
                            title = "${latestResult.headline} • ${latestResult.scamCategory}",
                            reason = "${latestResult.reason}\n\nRecommended action: ${latestResult.recommendedAction}",
                            tone = bannerTone
                        )

                        if (latestResult.urlFindings.isNotEmpty()) {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RakshakRadius.md),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Column(
                                    modifier = Modifier.padding(RakshakSpacing.md),
                                    verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                                ) {
                                    Text(
                                        text = "Offline Link Inspection (${latestResult.urlFindings.size})",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Links are shown as plain text only and will never open automatically.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    latestResult.urlFindings.forEach { finding ->
                                        val urlThreat = when (finding.status) {
                                            UrlRiskStatus.IP_ADDRESS, UrlRiskStatus.SUSPICIOUS_PATTERN -> ThreatLevel.HIGH
                                            UrlRiskStatus.MALFORMED, UrlRiskStatus.SHORTENED -> ThreatLevel.MEDIUM
                                            UrlRiskStatus.UNVERIFIED_EXTERNAL -> ThreatLevel.LOW
                                        }
                                        Surface(
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(RakshakRadius.sm),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(RakshakSpacing.xs),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Link,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                        Spacer(Modifier.width(4.dp))
                                                        Text(
                                                            text = finding.rawUrl,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            fontFamily = FontFamily.Monospace
                                                        )
                                                    }
                                                    RiskBadge(level = urlThreat, customLabel = finding.status.label)
                                                }
                                                Text(
                                                    text = finding.explanation,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Local Message Scan History Header
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = RakshakSpacing.xs),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Local Scan History (${scanHistory.size})",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Only risk category & time are saved locally (no SMS text)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (scanHistory.isNotEmpty()) {
                        TextButton(onClick = onClearHistory) {
                            Text("Clear All")
                        }
                    }
                }
            }

            if (scanHistory.isEmpty()) {
                item {
                    EmptyState(
                        icon = Icons.AutoMirrored.Filled.Message,
                        title = "No Scans Logged Yet",
                        subtitle = "Paste a suspicious message above or use Android Share -> CallRakshak from SMS or WhatsApp."
                    )
                }
            } else {
                items(scanHistory, key = { it.id }) { item ->
                    val parsedLevel = runCatching { ThreatLevel.valueOf(item.riskLevel) }
                        .getOrDefault(ThreatLevel.LOW)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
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
                                    RiskBadge(level = parsedLevel)
                                    Text(
                                        text = item.scamCategory,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${dateFormat.format(Date(item.timestamp))} • ${item.sourceType} • ${item.urlCount} link(s)",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onDeleteScanRecord(item.id) }) {
                                Icon(
                                    imageVector = Icons.Default.Delete,
                                    contentDescription = "Delete scan record"
                                )
                            }
                        }
                    }
                }
            }

            item {
                OutlinedButton(
                    onClick = onOpenDemoMode,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(RakshakRadius.md)
                ) {
                    Icon(Icons.Default.Science, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(RakshakSpacing.xs))
                    Text("Test Voice Scam Demo Scenarios")
                }
            }
        }
    }
}
