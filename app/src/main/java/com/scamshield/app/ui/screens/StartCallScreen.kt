package com.scamshield.app.ui.screens

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Casino
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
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
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.ui.theme.RakshakIndigo
import com.scamshield.app.ui.theme.RakshakTeal
import kotlin.random.Random

data class StartCallParams(
    val roomId: String,
    val participantName: String,
    val isHost: Boolean,
    val serverUrl: String,
    val tokenServerUrl: String,
    val manualToken: String?,
    val e2eePassphrase: String?
)

/**
 * Start / Join Protected Call screen.
 * Configures room name, display name, local LiveKit & token server URLs, and optional E2EE passphrase.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StartCallScreen(
    initialParticipantName: String = "User",
    initialServerUrl: String = CallSessionState.DEFAULT_LIVEKIT_URL,
    initialTokenServerUrl: String = CallSessionState.DEFAULT_TOKEN_SERVER_URL,
    onNavigateBack: () -> Unit,
    onStartCall: (StartCallParams) -> Unit
) {
    val isEmulator = remember { isRunningOnEmulator() }
    var roomId by remember { mutableStateOf("rakshak-${Random.nextInt(1000, 9999)}") }
    var participantName by remember(initialParticipantName) { mutableStateOf(initialParticipantName) }
    var isHost by remember { mutableStateOf(true) }
    var consentChecked by remember { mutableStateOf(true) }
    var showServerOptions by remember {
        mutableStateOf(
            !isEmulator && (
                initialServerUrl.contains("10.0.2.2") ||
                    initialTokenServerUrl.contains("10.0.2.2")
                )
        )
    }
    val resolvedInitialWs = remember(isEmulator, initialServerUrl) {
        if (!isEmulator && initialServerUrl.contains("10.0.2.2")) {
            "ws://127.0.0.1:7880"
        } else {
            initialServerUrl
        }
    }
    val resolvedInitialToken = remember(isEmulator, initialTokenServerUrl) {
        if (!isEmulator && initialTokenServerUrl.contains("10.0.2.2")) {
            "http://127.0.0.1:8080"
        } else {
            initialTokenServerUrl
        }
    }
    var serverUrl by remember(resolvedInitialWs) { mutableStateOf(resolvedInitialWs) }
    var tokenServerUrl by remember(resolvedInitialToken) { mutableStateOf(resolvedInitialToken) }
    var manualToken by remember { mutableStateOf("") }
    var e2eePassphrase by remember { mutableStateOf("") }
    var isStarting by remember { mutableStateOf(false) }

    val canJoin = roomId.isNotBlank() && participantName.isNotBlank() && consentChecked && !isStarting

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Start Protected Call", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer
                )
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Shield,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "LiveKit Two-Way Encrypted Call",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                        Text(
                            text = "Both devices enter the same Room Code. AI speech & scam checks stay 100% on-device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = isHost,
                    onClick = { isHost = true },
                    label = { Text("Create Room") }
                )
                FilterChip(
                    selected = !isHost,
                    onClick = { isHost = false },
                    label = { Text("Join Room") }
                )
            }

            OutlinedTextField(
                value = roomId,
                onValueChange = { roomId = it.trim() },
                label = { Text("Room Name / Code") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                trailingIcon = {
                    IconButton(
                        onClick = { roomId = "rakshak-${Random.nextInt(1000, 9999)}" }
                    ) {
                        Icon(
                            imageVector = Icons.Default.Casino,
                            contentDescription = "Generate room code"
                        )
                    }
                }
            )

            OutlinedTextField(
                value = participantName,
                onValueChange = { participantName = it },
                label = { Text("Your Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            TextButton(
                onClick = { showServerOptions = !showServerOptions },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Self-Hosted Server & E2EE Options")
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                    imageVector = if (showServerOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null
                )
            }

            AnimatedVisibility(visible = showServerOptions) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isEmulator) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = tokenServerUrl.contains("127.0.0.1"),
                                onClick = {
                                    tokenServerUrl = "http://127.0.0.1:8080"
                                    serverUrl = "ws://127.0.0.1:7880"
                                },
                                label = { Text("USB (127.0.0.1)") }
                            )
                            FilterChip(
                                selected = tokenServerUrl.contains("192.168."),
                                onClick = {
                                    tokenServerUrl = "http://192.168.1.5:8080"
                                    serverUrl = "ws://192.168.1.5:7880"
                                },
                                label = { Text("Wi-Fi LAN (192.168.1.5)") }
                            )
                        }
                    }
                    if (!isEmulator && (serverUrl.contains("10.0.2.2") || tokenServerUrl.contains("10.0.2.2"))) {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.errorContainer
                            )
                        ) {
                            Text(
                                text = "Physical phone detected: replace 10.0.2.2 with your PC's Wi-Fi LAN IP (e.g. http://192.168.1.5:8080).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                    OutlinedTextField(
                        value = tokenServerUrl,
                        onValueChange = { updated ->
                            val clean = updated.trim()
                            val oldHost = extractHost(tokenServerUrl)
                            val newHost = extractHost(clean)
                            tokenServerUrl = clean
                            if (newHost != null && oldHost != null && serverUrl.contains(oldHost)) {
                                serverUrl = serverUrl.replace(oldHost, newHost)
                            }
                        },
                        label = { Text("Local Token Server URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = serverUrl,
                        onValueChange = { serverUrl = it.trim() },
                        label = { Text("LiveKit WebSocket URL") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = e2eePassphrase,
                        onValueChange = { e2eePassphrase = it },
                        label = { Text("Optional Shared E2EE Passphrase") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = manualToken,
                        onValueChange = { manualToken = it.trim() },
                        label = { Text("Optional Manual JWT Token (skip token server)") },
                        maxLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = consentChecked,
                        role = Role.Checkbox,
                        onValueChange = { consentChecked = it }
                    )
                    .padding(vertical = 2.dp)
            ) {
                Checkbox(
                    checked = consentChecked,
                    onCheckedChange = null
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "I acknowledge on-device call protection is active",
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Button(
                onClick = {
                    if (!isStarting) {
                        isStarting = true
                        onStartCall(
                            StartCallParams(
                                roomId = roomId.ifBlank { "rakshak-demo" },
                                participantName = participantName.ifBlank { "User" },
                                isHost = isHost,
                                serverUrl = serverUrl,
                                tokenServerUrl = tokenServerUrl,
                                manualToken = manualToken.takeIf { it.isNotBlank() },
                                e2eePassphrase = e2eePassphrase.takeIf { it.isNotBlank() }
                            )
                        )
                    }
                },
                enabled = canJoin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = RakshakIndigo)
            ) {
                Icon(Icons.Default.Call, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isHost) "Create & Enter Call" else "Join Protected Call",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            OutlinedButton(
                onClick = onNavigateBack,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Cancel")
            }
        }
    }
}

private fun extractHost(rawUrl: String): String? {
    val noScheme = rawUrl.substringAfter("://", "")
    if (noScheme.isBlank()) return null
    return noScheme.substringBefore('/').substringBefore(':').takeIf { it.isNotBlank() }
}

private fun isRunningOnEmulator(): Boolean {
    return Build.FINGERPRINT.startsWith("generic") ||
        Build.FINGERPRINT.contains("emulator", ignoreCase = true) ||
        Build.MODEL.contains("sdk_gphone", ignoreCase = true) ||
        Build.MODEL.contains("Emulator", ignoreCase = true) ||
        Build.HARDWARE.contains("ranchu", ignoreCase = true) ||
        Build.HARDWARE.contains("goldfish", ignoreCase = true)
}
