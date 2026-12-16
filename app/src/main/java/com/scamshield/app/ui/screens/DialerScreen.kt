package com.scamshield.app.ui.screens

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SimCard
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.telecom.DialIntentParser
import com.scamshield.app.telecom.OutgoingCallResult
import com.scamshield.app.telecom.SimPhoneAccountOption
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.CallerAvatar
import com.scamshield.app.ui.components.NumberKeypad
import com.scamshield.app.ui.components.PermissionCard
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.EmeraldTrustContainer
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.TabularNumberStyle

/**
 * Phase UI-3 / Phase 22 Numeric Phone Dialer screen styled with CallRakshak's
 * Material 3 Expressive design system and backed by Android TelecomManager.placeCall,
 * multi-SIM PhoneAccount selection, real contact lookup, emergency-call platform handoff,
 * and Default Phone App role + Android 14+ full-screen call alert checks.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(
    initialNumber: String = "",
    openedFromDialIntent: Boolean = false,
    roleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    availableAccounts: List<SimPhoneAccountOption> = emptyList(),
    contacts: List<DeviceContact> = emptyList(),
    onFormatNumber: (String) -> String = { it },
    onPlaceCall: (String, SimPhoneAccountOption?) -> OutgoingCallResult = { _, _ ->
        OutgoingCallResult.Failure("Telecom service unavailable in preview")
    },
    onRequestRoleIntent: () -> Intent? = { null },
    onRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
    onOpenFullScreenIntentSettings: () -> Intent? = { null },
    onOpenContacts: () -> Unit = {},
    onOpenCallHistory: () -> Unit = {},
    onNavigateToStartVoipCall: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var phoneNumber by rememberSaveable(initialNumber) { mutableStateOf(initialNumber) }
    var selectedAccountIndex by rememberSaveable { mutableIntStateOf(0) }
    var showRoleRationale by remember { mutableStateOf(false) }
    var statusFeedback by remember { mutableStateOf<String?>(null) }

    val matchingContacts = remember(phoneNumber, contacts) {
        val clean = phoneNumber.filter(Char::isDigit)
        if (clean.length < 2 || contacts.isEmpty()) {
            emptyList()
        } else {
            contacts.filter { contact ->
                contact.allNumbers.any { num ->
                    num.filter(Char::isDigit).contains(clean)
                }
            }.take(3)
        }
    }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onRoleResult(result.resultCode == android.app.Activity.RESULT_OK)
    }

    val callPhonePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val selectedAccount = availableAccounts.getOrNull(selectedAccountIndex)
            when (val res = onPlaceCall(phoneNumber, selectedAccount)) {
                is OutgoingCallResult.Placed -> {
                    statusFeedback = "Placing call to ${onFormatNumber(res.number)}..."
                }
                is OutgoingCallResult.EmergencyHandoff -> {
                    statusFeedback = res.message
                    res.intent?.let { intent -> runCatching { context.startActivity(intent) } }
                }
                is OutgoingCallResult.Failure -> {
                    statusFeedback = res.reason
                }
                OutgoingCallResult.PermissionRequired -> {
                    statusFeedback = "CALL_PHONE permission is required to place cellular calls."
                }
            }
        } else {
            statusFeedback = "Phone permission denied. Grant CALL_PHONE to place SIM calls."
        }
    }

    fun triggerPlaceCall(targetNumber: String = phoneNumber) {
        val selectedAccount = availableAccounts.getOrNull(selectedAccountIndex)
        when (val result = onPlaceCall(targetNumber, selectedAccount)) {
            is OutgoingCallResult.Placed -> {
                statusFeedback = "Placing call to ${onFormatNumber(result.number)}..."
            }
            is OutgoingCallResult.PermissionRequired -> {
                callPhonePermissionLauncher.launch(Manifest.permission.CALL_PHONE)
            }
            is OutgoingCallResult.EmergencyHandoff -> {
                statusFeedback = result.message
                if (result.intent != null) {
                    runCatching { context.startActivity(result.intent) }.onFailure {
                        Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                    }
                } else {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
            }
            is OutgoingCallResult.Failure -> {
                statusFeedback = result.reason
            }
        }
    }

    if (showRoleRationale) {
        AlertDialog(
            onDismissRequest = { showRoleRationale = false },
            title = { Text("Set CallRakshak as Default Phone App") },
            text = {
                Text(
                    "Setting CallRakshak as your Default Phone app routes system dial requests " +
                        "and cellular calls through CallRakshak's incoming and ongoing call screens.\n\n" +
                        "Privacy & Android Limitation: Being the default Phone app does NOT allow " +
                        "capturing cellular conversation audio. On-device live speech AI remains " +
                        "exclusive to CallRakshak VoIP calls."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRoleRationale = false
                        val intent = onRequestRoleIntent()
                        if (intent != null) {
                            runCatching { roleLauncher.launch(intent) }.onFailure {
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
                ) {
                    Text("Continue")
                }
            },
            dismissButton = {
                TextButton(onClick = { showRoleRationale = false }) {
                    Text("Not Now")
                }
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Phone Dialer", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onOpenCallHistory) {
                        Icon(Icons.Default.History, contentDescription = "Call History")
                    }
                    IconButton(onClick = onOpenContacts) {
                        Icon(Icons.Default.Contacts, contentDescription = "Contacts")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = RakshakSpacing.md, vertical = RakshakSpacing.xs),
            verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Default Phone App Status Card
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RakshakRadius.lg),
                color = if (roleState.isDefaultDialer) {
                    EmeraldTrustContainer
                } else {
                    MaterialTheme.colorScheme.surfaceVariant
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (roleState.isDefaultDialer) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.PhoneAndroid
                            },
                            contentDescription = null,
                            tint = if (roleState.isDefaultDialer) EmeraldTrust else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(RakshakSpacing.xs))
                        Column {
                            Text(
                                text = "Default Phone App Status",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = if (roleState.isDefaultDialer) Color(0xFF166534) else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = roleState.statusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = if (roleState.isDefaultDialer) Color(0xFF166534) else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (!roleState.isDefaultDialer && roleState.isRoleSupported) {
                        TextButton(onClick = { showRoleRationale = true }) {
                            Text("Set as Default Phone App", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            if (roleState.isDefaultDialer && !roleState.canUseFullScreenIntent) {
                PermissionCard(
                    title = "Enable Lockscreen Incoming Call UI",
                    description = "Allow full-screen call notifications so incoming SIM calls wake the screen automatically.",
                    isGranted = false,
                    icon = Icons.Default.NotificationsActive,
                    actionLabel = "Allow",
                    onActionClick = {
                        onOpenFullScreenIntentSettings()?.let { intent ->
                            runCatching { context.startActivity(intent) }
                        }
                    }
                )
            }

            if (openedFromDialIntent) {
                Surface(
                    shape = RoundedCornerShape(RakshakRadius.pill),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "Pre-populated from external ACTION_DIAL / tel: link",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                    )
                }
            }

            // Tabular Phone Number Display
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = DialIntentParser.sanitizeDialString(it) },
                label = { Text("Enter phone number") },
                placeholder = { Text("+91 98765 43210") },
                singleLine = true,
                textStyle = TabularNumberStyle.copy(
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                ),
                shape = RoundedCornerShape(RakshakRadius.xl),
                trailingIcon = {
                    if (phoneNumber.isNotEmpty()) {
                        IconButton(onClick = { phoneNumber = "" }) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Clear number")
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )

            val formattedPreview = onFormatNumber(phoneNumber)
            if (formattedPreview.isNotBlank() && formattedPreview != phoneNumber) {
                Text(
                    text = formattedPreview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Live Contact Lookup Results (real ContactsContract matches only)
            if (matchingContacts.isNotEmpty()) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xxs)
                ) {
                    matchingContacts.forEach { contact ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    phoneNumber = contact.primaryNumber
                                },
                            shape = RoundedCornerShape(RakshakRadius.md),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = RakshakSpacing.sm, vertical = RakshakSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                            ) {
                                CallerAvatar(
                                    displayNameOrNumber = contact.displayName,
                                    photoUri = contact.photoUri,
                                    size = 36.dp
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.displayName,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = contact.primaryNumber,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        phoneNumber = contact.primaryNumber
                                        triggerPlaceCall(contact.primaryNumber)
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Call,
                                        contentDescription = "Call ${contact.displayName}",
                                        tint = EmeraldTrust
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Country code + Multi-SIM chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (phoneNumber.isEmpty() || !phoneNumber.startsWith("+")) {
                    listOf("+91", "+1", "+44").forEach { code ->
                        FilterChip(
                            selected = false,
                            onClick = { phoneNumber = code + phoneNumber },
                            label = { Text(code) }
                        )
                    }
                }
                if (availableAccounts.size > 1) {
                    availableAccounts.forEachIndexed { idx, option ->
                        FilterChip(
                            selected = idx == selectedAccountIndex,
                            onClick = { selectedAccountIndex = idx },
                            leadingIcon = {
                                Icon(Icons.Default.SimCard, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            statusFeedback?.let { feedback ->
                WarningBanner(
                    title = "Dialer Status",
                    reason = feedback,
                    tone = if (feedback.startsWith("Placing call")) BannerTone.INFO else BannerTone.WARNING
                )
            }

            // Material 3 Expressive 12-key Numeric Keypad from CallRakshakDesignSystem
            NumberKeypad(
                onDigitClick = { digit ->
                    phoneNumber = DialIntentParser.sanitizeDialString(phoneNumber + digit)
                },
                onZeroLongPress = {
                    phoneNumber = DialIntentParser.sanitizeDialString(phoneNumber + "+")
                },
                keySize = 72.dp
            )

            // Primary Dial Action Row: Contacts | Large Green Place Call | Backspace (tap/long-press)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = RakshakSpacing.xxs),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenContacts, modifier = Modifier.size(56.dp)) {
                    Icon(Icons.Default.Contacts, contentDescription = "Pick from Contacts")
                }

                FloatingActionButton(
                    onClick = { triggerPlaceCall() },
                    containerColor = EmeraldTrust,
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(72.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Place Cellular Call",
                        modifier = Modifier.size(32.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .combinedClickable(
                            onClick = {
                                if (phoneNumber.isNotEmpty()) {
                                    phoneNumber = phoneNumber.dropLast(1)
                                }
                            },
                            onLongClick = { phoneNumber = "" }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
            ) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "SIM calls use standard cellular audio (no AI speech monitoring).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedButton(
                onClick = onNavigateToStartVoipCall,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(RakshakRadius.md)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(RakshakSpacing.xs))
                Text("Start LiveKit Protected VoIP Call")
            }
        }
    }
}
