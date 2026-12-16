package com.scamshield.app.ui.screens

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.telecom.DialIntentParser

/**
 * Phase 20 Phone Dialer & Default Dialer Role screen.
 * Handles incoming ACTION_DIAL / tel: URI pre-population and Default Phone App role requests.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DialerScreen(
    initialNumber: String = "",
    openedFromDialIntent: Boolean = false,
    roleState: DefaultDialerRoleState = DefaultDialerRoleState(),
    onRequestRoleIntent: () -> android.content.Intent? = { null },
    onRoleResult: (Boolean) -> Unit = {},
    onOpenDefaultAppsSettings: () -> android.content.Intent? = { null },
    onNavigateToStartVoipCall: () -> Unit = {},
    onNavigateBack: () -> Unit = {}
) {
    val context = LocalContext.current
    var phoneNumber by rememberSaveable(initialNumber) { mutableStateOf(initialNumber) }
    var showRoleRationale by remember { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        onRoleResult(result.resultCode == android.app.Activity.RESULT_OK)
    }

    if (showRoleRationale) {
        AlertDialog(
            onDismissRequest = { showRoleRationale = false },
            title = { Text("Set CallRakshak as Default Phone App") },
            text = {
                Text(
                    "Setting CallRakshak as your Default Phone app lets Android route dial requests " +
                        "(ACTION_DIAL / tel: links) and system Telecom calls to CallRakshak.\n\n" +
                        "Privacy & Android Limitation: Being the default Phone app does NOT allow " +
                        "capturing cellular conversation audio. On-device live AI speech protection " +
                        "remains active for CallRakshak VoIP calls."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRoleRationale = false
                        val intent = onRequestRoleIntent()
                        if (intent != null) {
                            runCatching { roleLauncher.launch(intent) }.onFailure {
                                Toast.makeText(
                                    context,
                                    "Opening Default Apps Settings instead",
                                    Toast.LENGTH_SHORT
                                ).show()
                                onOpenDefaultAppsSettings()?.let { settingsIntent ->
                                    runCatching { context.startActivity(settingsIntent) }
                                }
                            }
                        } else {
                            onOpenDefaultAppsSettings()?.let { settingsIntent ->
                                runCatching { context.startActivity(settingsIntent) }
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
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Default Phone App status card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (roleState.isDefaultDialer) {
                        Color(0xFFE8F5E9)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (roleState.isDefaultDialer) {
                                Icons.Default.CheckCircle
                            } else {
                                Icons.Default.PhoneAndroid
                            },
                            contentDescription = null,
                            tint = if (roleState.isDefaultDialer) Color(0xFF2E7D32) else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Default Phone App Status",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = roleState.statusMessage,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }

                    if (!roleState.currentDefaultDialerPackage.isNullOrBlank() && !roleState.isDefaultDialer) {
                        Text(
                            text = "Current system default: ${roleState.currentDefaultDialerPackage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    roleState.lastResultNote?.let { note ->
                        Text(
                            text = note,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (!roleState.isDefaultDialer && roleState.isRoleSupported) {
                        Button(
                            onClick = { showRoleRationale = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Set as Default Phone App")
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            onOpenDefaultAppsSettings()?.let { settingsIntent ->
                                runCatching { context.startActivity(settingsIntent) }.onFailure {
                                    Toast.makeText(
                                        context,
                                        "Unable to open System Default Apps Settings",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open System Default Apps Settings")
                    }
                }
            }

            // Dial Intent & Number Preview Card
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Dialpad,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "Dial Request & tel: URI Target",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (openedFromDialIntent) {
                                    "Opened from external ACTION_DIAL / tel: intent"
                                } else {
                                    "Ready to receive tel: links and ACTION_DIAL intents"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = { phoneNumber = DialIntentParser.sanitizeDialString(it) },
                        label = { Text("Phone Number") },
                        placeholder = { Text("e.g. +919876543210") },
                        singleLine = true,
                        trailingIcon = {
                            if (phoneNumber.isNotEmpty()) {
                                IconButton(onClick = { phoneNumber = "" }) {
                                    Icon(Icons.Default.Clear, contentDescription = "Clear number")
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "SIM outgoing calling (`TelecomManager.placeCall`) and full numeric keypad controls will be enabled after Phase 21/22.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Preserve existing LiveKit VoIP protected call shortcut
            OutlinedButton(
                onClick = onNavigateToStartVoipCall,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Default.Call, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Start LiveKit Protected VoIP Call")
            }
        }
    }
}
