package com.scamshield.app.ui.screens

import android.Manifest
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import com.scamshield.app.telecom.DialIntentParser
import com.scamshield.app.telecom.OutgoingCallResult
import com.scamshield.app.telecom.SimPhoneAccountOption

/**
 * Phase 22 Full Numeric Phone Dialer screen backed by Android TelecomManager.placeCall,
 * multi-SIM PhoneAccount selection, emergency-call platform handoff, Contact/Call-History
 * shortcuts, and Default Phone App role controls.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DialerScreen(
    initialNumber: String = "",
    openedFromDialIntent: Boolean = false,
    roleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    availableAccounts: List<SimPhoneAccountOption> = emptyList(),
    onFormatNumber: (String) -> String = { it },
    onPlaceCall: (String, SimPhoneAccountOption?) -> OutgoingCallResult = { _, _ ->
        OutgoingCallResult.Failure("Telecom service unavailable in preview")
    },
    onRequestRoleIntent: () -> Intent? = { null },
    onRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> Intent? = { null },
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

    fun triggerPlaceCall() {
        val selectedAccount = availableAccounts.getOrNull(selectedAccountIndex)
        when (val result = onPlaceCall(phoneNumber, selectedAccount)) {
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
                        "and cellular calls through CallRakshak.\n\n" +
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
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Default Phone App compact status card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (roleState.isDefaultDialer) {
                        Color(0xFFE8F5E9)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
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
                            tint = if (roleState.isDefaultDialer) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Default Phone App Status",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = roleState.statusMessage,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }

                    if (!roleState.isDefaultDialer && roleState.isRoleSupported) {
                        TextButton(onClick = { showRoleRationale = true }) {
                            Text("Set as Default Phone App", fontSize = 12.sp)
                        }
                    }
                }
            }

            if (openedFromDialIntent) {
                Text(
                    text = "Pre-populated from external ACTION_DIAL / tel: link",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            // Formatted Phone Number input display
            OutlinedTextField(
                value = phoneNumber,
                onValueChange = { phoneNumber = DialIntentParser.sanitizeDialString(it) },
                label = { Text("Enter phone number") },
                placeholder = { Text("+91 98765 43210") },
                singleLine = true,
                textStyle = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                ),
                trailingIcon = {
                    if (phoneNumber.isNotEmpty()) {
                        IconButton(
                            onClick = { phoneNumber = "" }
                        ) {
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

            // Country code quick helper when field empty or lacks '+'
            if (phoneNumber.isEmpty() || !phoneNumber.startsWith("+")) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    listOf("+91", "+1", "+44").forEach { code ->
                        FilterChip(
                            selected = false,
                            onClick = { phoneNumber = code + phoneNumber },
                            label = { Text(code) }
                        )
                    }
                }
            }

            // Multi-SIM selector when >1 calling accounts exist
            if (availableAccounts.size > 1) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    availableAccounts.forEachIndexed { idx, option ->
                        FilterChip(
                            selected = idx == selectedAccountIndex,
                            onClick = { selectedAccountIndex = idx },
                            label = { Text(option.label) }
                        )
                    }
                }
            }

            statusFeedback?.let { feedback ->
                Text(
                    text = feedback,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    textAlign = TextAlign.Center
                )
            }

            // 12-key Numeric Keypad
            val keypadRows = listOf(
                listOf("1" to "", "2" to "ABC", "3" to "DEF"),
                listOf("4" to "GHI", "5" to "JKL", "6" to "MNO"),
                listOf("7" to "PQRS", "8" to "TUV", "9" to "WXYZ"),
                listOf("*" to "", "0" to "+", "#" to "")
            )

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                keypadRows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        row.forEach { (digit, subLabel) ->
                            Box(
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .combinedClickable(
                                        onClick = {
                                            phoneNumber = DialIntentParser.sanitizeDialString(phoneNumber + digit)
                                        },
                                        onLongClick = {
                                            if (digit == "0") {
                                                phoneNumber = DialIntentParser.sanitizeDialString(phoneNumber + "+")
                                            }
                                        }
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = digit,
                                        fontSize = 24.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (subLabel.isNotEmpty()) {
                                        Text(
                                            text = subLabel,
                                            fontSize = 10.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Place Call & Backspace Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onOpenContacts, modifier = Modifier.size(52.dp)) {
                    Icon(Icons.Default.Contacts, contentDescription = "Pick from Contacts")
                }

                FloatingActionButton(
                    onClick = { triggerPlaceCall() },
                    containerColor = Color(0xFF2E7D32),
                    contentColor = Color.White,
                    shape = CircleShape,
                    modifier = Modifier.size(68.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Call,
                        contentDescription = "Place Cellular Call",
                        modifier = Modifier.size(30.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(52.dp)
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

            // Cellular protection boundary + LiveKit VoIP shortcut
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start LiveKit Protected VoIP Call")
            }
        }
    }
}
