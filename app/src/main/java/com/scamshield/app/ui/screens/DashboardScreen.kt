package com.scamshield.app.ui.screens

import android.app.Activity
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.CallHistoryType
import com.scamshield.app.telecom.CallLogMapper
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.ContactListItem
import com.scamshield.app.ui.components.EmptyState
import com.scamshield.app.ui.components.PermissionCard
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.PrimaryButtonTone
import com.scamshield.app.ui.components.ProtectionStatusCard
import com.scamshield.app.ui.components.RecentCallItem
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.EmeraldTrustContainer
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Phase UI-2 Truecaller-inspired CallRakshak Home Screen:
 * - CallRakshak branding + Settings action
 * - Unified real search over contacts and phone numbers
 * - Compact AI protection status card + LiveKit VoIP call & Dial Pad quick actions
 * - Latest real Room/live protection alert summary
 * - Real CallLog recent calls preview with missed-call badges & caller ID labels
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    isProtectionEnabled: Boolean = true,
    detectionCount: Int = 0,
    latestThreatLevel: ThreatLevel? = null,
    latestAlertModel: ScamAlertUiModel? = null,
    localDetections: List<DetectionEntity> = emptyList(),
    recentCalls: List<CallHistoryEntry> = emptyList(),
    contacts: List<DeviceContact> = emptyList(),
    hasCallLogPermission: Boolean = false,
    isDefaultDialer: Boolean = false,
    onNavigateToStartCall: () -> Unit = {},
    onNavigateToDialer: (String) -> Unit = {},
    onNavigateToCalls: () -> Unit = {},
    onNavigateToContacts: () -> Unit = {},
    onNavigateToProtection: () -> Unit = {},
    onNavigateToScamAlert: () -> Unit = {},
    onNavigateToSettings: () -> Unit = {},
    onRequestDefaultDialerIntent: () -> Intent? = { null },
    onDefaultDialerRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
    onCallNumber: (String) -> Unit = {},
    onOpenMessageScan: () -> Unit = {}
) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val defaultDialerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onDefaultDialerRoleResult(result.resultCode == Activity.RESULT_OK)
    }
    var searchQuery by remember { mutableStateOf("") }
    val trimmedQuery = searchQuery.trim()
    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }

    val matchingContacts = remember(contacts, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else {
            val q = trimmedQuery.lowercase()
            contacts.filter { contact ->
                contact.displayName.lowercase().contains(q) ||
                    contact.allNumbers.any { it.lowercase().contains(q) }
            }.take(5)
        }
    }

    val matchingCalls = remember(recentCalls, trimmedQuery) {
        if (trimmedQuery.isEmpty()) emptyList()
        else {
            val q = trimmedQuery.lowercase()
            recentCalls.filter { call ->
                call.displayTitle().lowercase().contains(q) ||
                    call.phoneNumber.lowercase().contains(q)
            }.take(5)
        }
    }

    val missedCount = remember(recentCalls) {
        recentCalls.count { it.type == CallHistoryType.MISSED }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(
                                text = "CallRakshak",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isDefaultDialer) {
                                    "Default Phone • On-Device Scam Guard"
                                } else {
                                    "Phone & On-Device Scam Guard"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(RakshakRadius.pill),
                        color = if (isProtectionEnabled) EmeraldTrustContainer else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.clickable(onClick = onNavigateToProtection)
                    ) {
                        Text(
                            text = if (isProtectionEnabled) "AI Ready" else "Paused",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isProtectionEnabled) EmeraldTrust else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    IconButton(onClick = onNavigateToSettings) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = "Settings"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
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
            // Search Bar for contacts & phone numbers
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search contacts or dial number...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(RakshakRadius.xl),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (trimmedQuery.isNotEmpty()) {
                // Live Search Results Mode
                val dialCandidate = trimmedQuery.filter { it.isDigit() || it == '+' }
                if (dialCandidate.length >= 3) {
                    item {
                        PrimaryButton(
                            text = "Dial \"$dialCandidate\" in Keypad",
                            icon = Icons.Default.Dialpad,
                            onClick = { onNavigateToDialer(dialCandidate) }
                        )
                    }
                }

                if (matchingContacts.isEmpty() && matchingCalls.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.Search,
                            title = "No Matches Found",
                            subtitle = "No saved contacts or recent calls matched \"$trimmedQuery\"."
                        )
                    }
                } else {
                    if (matchingContacts.isNotEmpty()) {
                        item {
                            Text(
                                text = "Matching Contacts",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingContacts, key = { "search_contact_${it.id}" }) { contact ->
                            ContactListItem(
                                name = contact.displayName,
                                phoneNumber = contact.primaryNumber,
                                photoUri = contact.photoUri,
                                onClick = onNavigateToContacts,
                                onCallClick = { onCallNumber(contact.primaryNumber) },
                                onMessageClick = onOpenMessageScan
                            )
                        }
                    }

                    if (matchingCalls.isNotEmpty()) {
                        item {
                            Text(
                                text = "Matching Recent Calls",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        items(matchingCalls, key = { "search_call_${it.id}" }) { entry ->
                            val risk = matchLocalRiskForNumber(entry.phoneNumber, localDetections)
                            RecentCallItem(
                                callerTitle = entry.displayTitle(),
                                phoneNumber = entry.phoneNumber,
                                callType = entry.type,
                                metadataText = "${CallLogMapper.formatDurationLabel(entry.durationSeconds, entry.type)} • ${dateFormat.format(Date(entry.timestampMs))}",
                                photoUri = entry.photoUri,
                                riskLevel = risk,
                                onRowClick = onNavigateToCalls,
                                onCallClick = { onCallNumber(entry.phoneNumber) }
                            )
                        }
                    }
                }
            } else {
                // Compact Protection Status Hero Card
                item {
                    ProtectionStatusCard(
                        title = if (isProtectionEnabled) "CallRakshak Protection" else "Protection Paused",
                        subtitle = if (isProtectionEnabled) {
                            "Offline Whisper AI active on LiveKit VoIP calls. SIM audio stays private by Android policy."
                        } else {
                            "Enable scam protection in Settings before placing protected VoIP calls."
                        },
                        isProtectionActive = isProtectionEnabled,
                        badgeLabel = if (isDefaultDialer) "DEFAULT DIALER" else null,
                        secondaryMetric = if (detectionCount > 0) {
                            "$detectionCount alert(s) logged locally • Zero cloud uploads"
                        } else {
                            "0 alerts logged • 100% on-device inference"
                        },
                        onClick = onNavigateToProtection
                    )
                }

                // Quick Primary Calling Actions Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                    ) {
                        PrimaryButton(
                            text = "Start / Join Protected Call",
                            icon = Icons.Default.Call,
                            tone = PrimaryButtonTone.PRIMARY,
                            onClick = onNavigateToStartCall,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = { onNavigateToDialer("") },
                            modifier = Modifier.height(RakshakSpacing.buttonHeight),
                            shape = RoundedCornerShape(RakshakRadius.md)
                        ) {
                            Icon(Icons.Default.Dialpad, contentDescription = null)
                            Spacer(Modifier.width(RakshakSpacing.xxs))
                            Text("Dialer")
                        }
                    }
                }

                // Prompt to activate Default Phone role when still using OEM/Google Phone
                if (!isDefaultDialer) {
                    item {
                        PermissionCard(
                            title = "Use CallRakshak as Your Phone App",
                            description = "Handle SIM calls directly on CallRakshak's custom incoming and active call screens.",
                            isGranted = false,
                            icon = Icons.Default.PhoneAndroid,
                            actionLabel = "Set Default",
                            onActionClick = {
                                val intent = onRequestDefaultDialerIntent()
                                if (intent != null) {
                                    runCatching { defaultDialerLauncher.launch(intent) }.onFailure {
                                        onOpenDefaultAppsSettings()?.let { fallback ->
                                            runCatching { context.startActivity(fallback) }
                                        }
                                    }
                                } else {
                                    onOpenDefaultAppsSettings()?.let { fallback ->
                                        runCatching { context.startActivity(fallback) }
                                    }
                                }
                            }
                        )
                    }
                }

                // Recent Protection Alerts Summary (real data only)
                item {
                    if (latestAlertModel != null && (latestThreatLevel ?: latestAlertModel.riskLevel) >= ThreatLevel.MEDIUM) {
                        WarningBanner(
                            title = "Recent Alert: ${latestAlertModel.scamCategory}",
                            reason = latestAlertModel.reason,
                            tone = if (latestAlertModel.riskLevel >= ThreatLevel.HIGH) {
                                BannerTone.HIGH_RISK
                            } else {
                                BannerTone.WARNING
                            },
                            actionLabel = "Inspect Scam Alert",
                            onActionClick = onNavigateToScamAlert
                        )
                    } else {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onNavigateToProtection),
                            shape = RoundedCornerShape(RakshakRadius.md),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surface
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RakshakSpacing.md, vertical = RakshakSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Recent Protection Alerts",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = if (detectionCount == 0) {
                                            "No alerts detected yet"
                                        } else {
                                            "$detectionCount historical alert(s) in Protection Hub"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                RiskBadge(level = latestThreatLevel ?: ThreatLevel.LOW)
                            }
                        }
                    }
                }

                // Recent Calls Header with Missed Indicator
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = RakshakSpacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                        ) {
                            Text(
                                text = "Recent Calls",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            if (missedCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(RakshakRadius.pill),
                                    color = MaterialTheme.colorScheme.errorContainer
                                ) {
                                    Text(
                                        text = "$missedCount missed",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        TextButton(onClick = onNavigateToCalls) {
                            Text("View All")
                        }
                    }
                }

                if (!hasCallLogPermission) {
                    item {
                        WarningBanner(
                            title = "Call History Not Enabled",
                            reason = "Open Calls tab to allow Call Log access and show your real recent SIM calls here.",
                            tone = BannerTone.INFO,
                            actionLabel = "Open Calls Tab",
                            onActionClick = onNavigateToCalls
                        )
                    }
                } else if (recentCalls.isEmpty()) {
                    item {
                        EmptyState(
                            icon = Icons.Default.History,
                            title = "No Recent Calls",
                            subtitle = "Your recent incoming, outgoing, and missed phone calls will show up here.",
                            actionLabel = "Open Dial Pad",
                            onActionClick = { onNavigateToDialer("") }
                        )
                    }
                } else {
                    items(recentCalls.take(5), key = { "home_recent_${it.id}" }) { entry ->
                        val risk = matchLocalRiskForNumber(entry.phoneNumber, localDetections)
                            ?: if (entry.type == CallHistoryType.BLOCKED) ThreatLevel.HIGH else null
                        val label = when {
                            !entry.cachedName.isNullOrBlank() && entry.phoneNumber.isNotBlank() -> entry.phoneNumber
                            risk != null && risk >= ThreatLevel.MEDIUM -> "Locally Flagged"
                            entry.type == CallHistoryType.MISSED -> "Missed Call"
                            else -> "Phone Call"
                        }
                        RecentCallItem(
                            callerTitle = entry.displayTitle(),
                            phoneNumber = entry.phoneNumber,
                            callType = entry.type,
                            metadataText = "${CallLogMapper.formatDurationLabel(entry.durationSeconds, entry.type)} • ${dateFormat.format(Date(entry.timestampMs))}",
                            photoUri = entry.photoUri,
                            callerLabel = label,
                            riskLevel = risk,
                            onRowClick = onNavigateToCalls,
                            onCallClick = {
                                if (entry.phoneNumber.isNotBlank()) {
                                    onCallNumber(entry.phoneNumber)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
