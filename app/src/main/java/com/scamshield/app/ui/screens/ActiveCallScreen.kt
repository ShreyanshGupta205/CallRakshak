package com.scamshield.app.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.scamshield.app.calling.CallConnectionState
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.theme.DangerRed
import com.scamshield.app.ui.theme.RakshakIndigo
import com.scamshield.app.ui.theme.RakshakTeal
import com.scamshield.app.ui.theme.SafeGreen
import com.scamshield.app.ui.theme.WarningOrange
import kotlinx.coroutines.delay

data class CallTranscriptLine(
    val speaker: String,
    val text: String,
    val timestampLabel: String,
    val isCaller: Boolean
)

/**
 * Active Call screen wired to LiveKit CallSessionState (with fallback defaults for UI tests).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ActiveCallScreen(
    roomId: String,
    participantName: String,
    sessionState: CallSessionState = CallSessionState(
        roomName = roomId,
        participantName = participantName,
        connectionState = CallConnectionState.CONNECTED,
        statusDetail = "Connected to $roomId"
    ),
    transcriptLines: List<CallTranscriptLine> = emptyList(),
    speechStatus: SpeechEngineStatus = SpeechEngineStatus(),
    currentThreatLevel: ThreatLevel = ThreatLevel.SAFE,
    liveAlertBanner: ScamAlertUiModel? = null,
    onToggleMute: () -> Unit = {},
    onToggleSpeaker: () -> Unit = {},
    onRetryConnect: () -> Unit = {},
    onOpenDiagnostics: () -> Unit = {},
    onEndCall: () -> Unit,
    onInspectAlert: () -> Unit
) {
    var elapsedSeconds by remember { mutableIntStateOf(0) }

    LaunchedEffect(sessionState.connectionState) {
        if (sessionState.connectionState == CallConnectionState.CONNECTED) {
            while (true) {
                delay(1000L)
                elapsedSeconds++
            }
        }
    }

    val minutes = elapsedSeconds / 60
    val seconds = elapsedSeconds % 60
    val timerText = "%02d:%02d".format(minutes, seconds)

    val riskColor = when (currentThreatLevel) {
        ThreatLevel.CRITICAL, ThreatLevel.HIGH -> DangerRed
        ThreatLevel.MEDIUM -> WarningOrange
        else -> SafeGreen
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = "Room: $roomId",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${sessionState.connectionState.name} • $timerText",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = riskColor.copy(alpha = 0.15f),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Shield,
                                contentDescription = null,
                                tint = riskColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = currentThreatLevel.displayName.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = riskColor
                            )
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
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (sessionState.connectionState == CallConnectionState.ERROR) {
                        DangerRed
                    } else {
                        RakshakIndigo
                    }
                )
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(if (sessionState.isMuted) Color.Gray else Color(0xFF4CAF50))
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (sessionState.isMuted) "Mic Muted" else "Mic Indicator Active",
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (sessionState.isE2eeEnabled) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    Icons.Default.Lock,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "E2EE",
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = sessionState.errorMessage ?: sessionState.statusDetail,
                        color = Color.White.copy(alpha = 0.92f),
                        style = MaterialTheme.typography.bodySmall
                    )
                    if (sessionState.remoteParticipants.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Remote: ${sessionState.remoteParticipants.joinToString(", ")}",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                    if (sessionState.connectionState == CallConnectionState.ERROR) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = onRetryConnect,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry Connection")
                        }
                    }
                }
            }

            Column {
                Text(
                    text = "Live Conversation Transcript",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = speechStatus.activeModelName,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            speechStatus.errorMessage?.let { err ->
                Text(
                    text = "ASR Error: $err",
                    style = MaterialTheme.typography.bodySmall,
                    color = DangerRed,
                    fontWeight = FontWeight.Medium
                )
            }

            liveAlertBanner?.let { banner ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = DangerRed),
                    onClick = onInspectAlert
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "LIVE ALERT: ${banner.headline}",
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = banner.reason,
                            color = Color.White,
                            style = MaterialTheme.typography.bodySmall
                        )
                        banner.detectionLatencyMs?.let { ms ->
                            Text(
                                text = "Measured latency: ${ms} ms • Tap for full warning",
                                color = Color.White.copy(alpha = 0.9f),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            if (transcriptLines.isEmpty()) {
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (sessionState.hasRemoteAudioTrack) {
                                "Listening on dual audio streams..."
                            } else {
                                "Listening on local microphone • Waiting for remote caller in $roomId"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Real speech recognized by Silero VAD + Whisper Tiny INT8 will appear here with speaker attribution.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(transcriptLines) { line ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = if (line.isCaller) {
                                    MaterialTheme.colorScheme.surfaceVariant
                                } else {
                                    RakshakTeal.copy(alpha = 0.12f)
                                }
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = line.speaker,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (line.isCaller) RakshakIndigo else RakshakTeal
                                    )
                                    Text(
                                        text = line.timestampLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = line.text,
                                    style = MaterialTheme.typography.bodyMedium
                                )
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onInspectAlert,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Default.Warning, contentDescription = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (liveAlertBanner != null) "Inspect Live Alert" else "Risk Status")
                }

                OutlinedButton(
                    onClick = onOpenDiagnostics,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Audio Streams")
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.toggleable(
                        value = sessionState.isMuted,
                        role = Role.Switch,
                        onValueChange = { onToggleMute() }
                    )
                ) {
                    FilledTonalIconToggleButton(
                        checked = sessionState.isMuted,
                        onCheckedChange = { onToggleMute() },
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = if (sessionState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                            contentDescription = if (sessionState.isMuted) "Unmute mic" else "Mute mic"
                        )
                    }
                    Text(
                        text = if (sessionState.isMuted) "Unmute" else "Mute",
                        style = MaterialTheme.typography.labelSmall
                    )
                }

                Button(
                    onClick = onEndCall,
                    modifier = Modifier
                        .height(60.dp)
                        .width(150.dp),
                    shape = RoundedCornerShape(30.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Icon(Icons.Default.CallEnd, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("End Call", fontWeight = FontWeight.Bold)
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.toggleable(
                        value = sessionState.isSpeakerOn,
                        role = Role.Switch,
                        onValueChange = { onToggleSpeaker() }
                    )
                ) {
                    FilledTonalIconToggleButton(
                        checked = sessionState.isSpeakerOn,
                        onCheckedChange = { onToggleSpeaker() },
                        modifier = Modifier.size(56.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = "Toggle speaker"
                        )
                    }
                    Text(
                        text = "Speaker",
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
