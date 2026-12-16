package com.scamshield.app.ui.screens

import android.Manifest
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.CallHistoryType
import com.scamshield.app.telecom.CallLogMapper
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.EmptyState
import com.scamshield.app.ui.components.PermissionCard
import com.scamshield.app.ui.components.PrimaryButton
import com.scamshield.app.ui.components.RecentCallItem
import com.scamshield.app.ui.components.RiskBadge
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class CallFilterTab(val label: String) {
    ALL("All"),
    MISSED("Missed"),
    INCOMING("Incoming"),
    OUTGOING("Outgoing"),
    FLAGGED("Spam / Blocked")
}

/**
 * Matches a real phone number against local Room detections without matching VoIP room names.
 */
fun matchLocalRiskForNumber(
    phoneNumber: String,
    detections: List<DetectionEntity>
): ThreatLevel? {
    val targetDigits = phoneNumber.filter(Char::isDigit).takeLast(10)
    if (targetDigits.length < 7) return null

    return detections
        .asSequence()
        .filter { !it.userMarkedSafe }
        .filter { entity ->
            val storedDigits = entity.phoneNumber.orEmpty().filter(Char::isDigit).takeLast(10)
            storedDigits.length >= 7 && storedDigits == targetDigits
        }
        .mapNotNull { runCatching { ThreatLevel.valueOf(it.threatLevel) }.getOrNull() }
        .filter { it >= ThreatLevel.MEDIUM }
        .maxByOrNull { it.ordinal }
}

/**
 * Phase UI-2 Truecaller-inspired Calls & Call History screen backed strictly by
 * real Android CallLog records and local Room detection metadata.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallHistoryScreen(
    entries: List<CallHistoryEntry> = emptyList(),
    localDetections: List<DetectionEntity> = emptyList(),
    hasCallLogPermission: Boolean = false,
    isDefaultDialer: Boolean = false,
    showBackNavigation: Boolean = true,
    onRefreshCallHistory: () -> Unit = {},
    onCallBack: (String) -> Unit = {},
    onOpenInDialer: (String) -> Unit = {},
    onOpenContactDetails: (String) -> Unit = {},
    onReportSpam: (String) -> Unit = {},
    onMarkNumberSafe: (String) -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf(CallFilterTab.ALL) }
    var searchQuery by remember { mutableStateOf("") }
    var inspectedEntry by remember { mutableStateOf<CallHistoryEntry?>(null) }

    val callLogPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        onRefreshCallHistory()
        if (!granted) {
            Toast.makeText(
                context,
                "Call Log permission was denied. No call records were read.",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    val riskByEntryId = remember(entries, localDetections) {
        entries.associate { entry ->
            entry.id to (matchLocalRiskForNumber(entry.phoneNumber, localDetections)
                ?: if (entry.type == CallHistoryType.BLOCKED) ThreatLevel.HIGH else null)
        }
    }

    val filtered = remember(entries, selectedFilter, searchQuery, riskByEntryId) {
        entries.filter { entry ->
            val matchesFilter = when (selectedFilter) {
                CallFilterTab.ALL -> true
                CallFilterTab.MISSED -> entry.type == CallHistoryType.MISSED
                CallFilterTab.INCOMING -> entry.type == CallHistoryType.INCOMING
                CallFilterTab.OUTGOING -> entry.type == CallHistoryType.OUTGOING
                CallFilterTab.FLAGGED -> {
                    val localRisk = riskByEntryId[entry.id]
                    entry.type == CallHistoryType.BLOCKED ||
                        entry.type == CallHistoryType.REJECTED ||
                        (localRisk != null && localRisk >= ThreatLevel.MEDIUM)
                }
            }
            if (!matchesFilter) return@filter false
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) true
            else {
                entry.displayTitle().lowercase().contains(q) ||
                    entry.phoneNumber.lowercase().contains(q)
            }
        }
    }

    inspectedEntry?.let { detail ->
        val dateFormat = remember { SimpleDateFormat("EEE, dd MMM yyyy • hh:mm a", Locale.getDefault()) }
        val localRisk = riskByEntryId[detail.id]
        AlertDialog(
            onDismissRequest = { inspectedEntry = null },
            title = { Text(detail.displayTitle(), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)) {
                    if (detail.phoneNumber.isNotBlank() && detail.displayTitle() != detail.phoneNumber) {
                        Text(
                            text = detail.phoneNumber,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${detail.type.label} • ${CallLogMapper.formatDurationLabel(detail.durationSeconds, detail.type)}",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Text(
                        text = dateFormat.format(Date(detail.timestampMs)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (localRisk != null) {
                        RiskBadge(level = localRisk)
                    } else {
                        Text(
                            text = "No local scam warnings recorded for this number.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                Column(verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)) {
                    if (detail.phoneNumber.isNotBlank()) {
                        PrimaryButton(
                            text = "Call Back",
                            icon = Icons.Default.Call,
                            onClick = {
                                val target = detail.phoneNumber
                                inspectedEntry = null
                                onCallBack(target)
                            }
                        )
                        OutlinedButton(
                            onClick = {
                                val target = detail.phoneNumber
                                inspectedEntry = null
                                onOpenInDialer(target)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RakshakRadius.md)
                        ) {
                            Icon(Icons.Default.Dialpad, contentDescription = null)
                            Spacer(Modifier.width(RakshakSpacing.xs))
                            Text("Open in Dial Pad")
                        }
                        OutlinedButton(
                            onClick = {
                                val target = detail.phoneNumber
                                inspectedEntry = null
                                onOpenContactDetails(target)
                            },
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(RakshakRadius.md)
                        ) {
                            Icon(Icons.Default.Person, contentDescription = null)
                            Spacer(Modifier.width(RakshakSpacing.xs))
                            Text("Contact Details")
                        }
                        if (localRisk == null) {
                            OutlinedButton(
                                onClick = {
                                    val target = detail.phoneNumber
                                    inspectedEntry = null
                                    onReportSpam(target)
                                    Toast.makeText(
                                        context,
                                        "Flagged $target locally as Spam / Scam",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RakshakRadius.md)
                            ) {
                                Icon(Icons.Default.Report, contentDescription = null)
                                Spacer(Modifier.width(RakshakSpacing.xs))
                                Text("Report Spam / Scam")
                            }
                        } else {
                            OutlinedButton(
                                onClick = {
                                    val target = detail.phoneNumber
                                    inspectedEntry = null
                                    onMarkNumberSafe(target)
                                    Toast.makeText(
                                        context,
                                        "Marked $target safe locally",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RakshakRadius.md)
                            ) {
                                Icon(Icons.Default.VerifiedUser, contentDescription = null)
                                Spacer(Modifier.width(RakshakSpacing.xs))
                                Text("Mark Caller Safe")
                            }
                        }
                    }
                }
            },
            dismissButton = {
                TextButton(onClick = { inspectedEntry = null }) {
                    Text("Close")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Calls", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    if (showBackNavigation) {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = RakshakSpacing.md, vertical = RakshakSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
        ) {
            if (!isDefaultDialer) {
                WarningBanner(
                    title = "Not Set as Default Phone App",
                    reason = "Set CallRakshak as Default Phone App in Settings to handle SIM calls and view live call activity.",
                    tone = BannerTone.INFO
                )
            }

            if (!hasCallLogPermission) {
                PermissionCard(
                    title = "Allow Call History Access",
                    description = "CallRakshak reads Android Call Log locally on your device to display incoming, outgoing, and missed calls. Logs are never uploaded.",
                    isGranted = false,
                    icon = Icons.Default.History,
                    actionLabel = "Enable Call History",
                    onActionClick = { callLogPermissionLauncher.launch(Manifest.permission.READ_CALL_LOG) }
                )
            } else {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search call history by name or number") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Default.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(RakshakRadius.lg),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                ) {
                    CallFilterTab.entries.forEach { tab ->
                        val count = when (tab) {
                            CallFilterTab.ALL -> entries.size
                            CallFilterTab.MISSED -> entries.count { it.type == CallHistoryType.MISSED }
                            CallFilterTab.INCOMING -> entries.count { it.type == CallHistoryType.INCOMING }
                            CallFilterTab.OUTGOING -> entries.count { it.type == CallHistoryType.OUTGOING }
                            CallFilterTab.FLAGGED -> entries.count {
                                val r = riskByEntryId[it.id]
                                it.type == CallHistoryType.BLOCKED ||
                                    it.type == CallHistoryType.REJECTED ||
                                    (r != null && r >= ThreatLevel.MEDIUM)
                            }
                        }
                        FilterChip(
                            selected = selectedFilter == tab,
                            onClick = { selectedFilter = tab },
                            label = {
                                Text(
                                    if (tab == CallFilterTab.ALL) "${tab.label} ($count)" else tab.label
                                )
                            }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    EmptyState(
                        icon = Icons.Default.History,
                        title = if (searchQuery.isNotBlank()) "No Matching Calls" else "No Calls Yet",
                        subtitle = if (searchQuery.isNotBlank()) {
                            "No call log entries matched \"$searchQuery\"."
                        } else {
                            "Your recent incoming, outgoing, and missed SIM calls will appear here."
                        }
                    )
                } else {
                    val dateFormat = remember { SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()) }
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs),
                        contentPadding = PaddingValues(bottom = 88.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { entry ->
                            val risk = riskByEntryId[entry.id]
                            val callerLabel = when {
                                !entry.cachedName.isNullOrBlank() && entry.phoneNumber.isNotBlank() -> entry.phoneNumber
                                risk != null && risk >= ThreatLevel.MEDIUM -> "Locally Flagged"
                                entry.type == CallHistoryType.REJECTED -> "Declined Call"
                                else -> null
                            }
                            RecentCallItem(
                                callerTitle = entry.displayTitle(),
                                phoneNumber = entry.phoneNumber,
                                callType = entry.type,
                                metadataText = "${CallLogMapper.formatDurationLabel(entry.durationSeconds, entry.type)} • ${dateFormat.format(Date(entry.timestampMs))}",
                                photoUri = entry.photoUri,
                                callerLabel = callerLabel,
                                riskLevel = risk,
                                onRowClick = { inspectedEntry = entry },
                                onCallClick = {
                                    if (entry.phoneNumber.isNotBlank()) {
                                        onCallBack(entry.phoneNumber)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
