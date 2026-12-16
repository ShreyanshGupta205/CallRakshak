package com.scamshield.app.ui.incall

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.telecom.TelecomCallState
import com.scamshield.app.telecom.TelecomCallUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Full-screen incoming & Phase 21 active SIM call interface driven exclusively by
 * real Android Telecom `Call` state in `TelecomCallRepository`.
 */
@Composable
fun TelecomInCallScreen(
    ringingCall: TelecomCallUiModel?,
    primaryCall: TelecomCallUiModel?,
    totalCallCount: Int,
    onAcceptCall: (String) -> Unit,
    onRejectCall: (String) -> Unit,
    onDisconnectCall: (String) -> Unit,
    onCloseUi: () -> Unit
) {
    val activeModel = ringingCall ?: primaryCall

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF0B1622)
    ) {
        if (activeModel == null) {
            EmptyTelecomCallState(onCloseUi = onCloseUi)
            return@Surface
        }

        val elapsedSeconds = rememberElapsedSeconds(
            connectTimeMillis = activeModel.connectTimeMillis,
            isActive = activeModel.state == TelecomCallState.ACTIVE
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0D2137), Color(0xFF09121C))
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 24.dp, vertical = 28.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header status & call count
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = if (activeModel.state == TelecomCallState.RINGING) {
                            "INCOMING PHONE CALL"
                        } else {
                            activeModel.state.label.uppercase()
                        },
                        style = MaterialTheme.typography.labelLarge,
                        letterSpacing = 1.4.sp,
                        color = if (activeModel.state == TelecomCallState.RINGING) {
                            Color(0xFF80CBC4)
                        } else {
                            Color(0xFFA5D6A7)
                        }
                    )

                    if (activeModel.state == TelecomCallState.ACTIVE) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatDuration(elapsedSeconds),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    if (totalCallCount > 1) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "$totalCallCount active Telecom calls",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFCC80)
                        )
                    }
                }

                // Caller identity (Photo / Contact Name / Phone Number)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CallerAvatar(
                        displayTitle = activeModel.primaryTitle(),
                        photoUri = activeModel.contactPhotoUri
                    )

                    Text(
                        text = activeModel.primaryTitle(),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )

                    Text(
                        text = activeModel.secondarySubtitle(),
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFB0BEC5),
                        textAlign = TextAlign.Center
                    )

                    CellularProtectionDisclaimerCard(
                        isCellularCall = !activeModel.isVoipAudioMode
                    )
                }

                // Bottom Telecom call controls
                if (activeModel.state == TelecomCallState.RINGING) {
                    IncomingCallActionsRow(
                        enabled = !activeModel.actionInProgress,
                        onReject = { onRejectCall(activeModel.callId) },
                        onAccept = { onAcceptCall(activeModel.callId) }
                    )
                } else {
                    ActiveCallDisconnectRow(
                        isTerminal = activeModel.state.isTerminal,
                        enabled = !activeModel.actionInProgress,
                        onDisconnect = { onDisconnectCall(activeModel.callId) },
                        onCloseUi = onCloseUi
                    )
                }
            }
        }
    }
}

@Composable
private fun CallerAvatar(
    displayTitle: String,
    photoUri: String?
) {
    val context = LocalContext.current
    val contactBitmap by produceState<ImageBitmap?>(initialValue = null, key1 = photoUri) {
        value = if (photoUri.isNullOrBlank()) {
            null
        } else {
            withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(photoUri))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()
            }
        }
    }

    Box(
        modifier = Modifier
            .size(116.dp)
            .clip(CircleShape)
            .background(Color(0xFF1E3A5F)),
        contentAlignment = Alignment.Center
    ) {
        val bitmap = contactBitmap
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "Caller picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            val initial = displayTitle.trim().firstOrNull()?.takeIf { it.isLetter() }?.uppercaseChar()
            if (initial != null) {
                Text(
                    text = initial.toString(),
                    fontSize = 44.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Caller",
                    tint = Color.White,
                    modifier = Modifier.size(56.dp)
                )
            }
        }
    }
}

@Composable
private fun CellularProtectionDisclaimerCard(isCellularCall: Boolean) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF15293E))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = Icons.Default.Info,
                contentDescription = null,
                tint = Color(0xFFFFCC80),
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = if (isCellularCall) "CELLULAR CALL ACTIVE" else "TELECOM CALL ACTIVE",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFFCC80)
                )
                Text(
                    text = "LIVE CONVERSATION ANALYSIS UNAVAILABLE",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White
                )
                Text(
                    text = "NUMBER-BASED OR OTHER SUPPORTED PROTECTION ONLY. Use CallRakshak VoIP for live speech AI.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFB0BEC5)
                )
            }
        }
    }
}

@Composable
private fun IncomingCallActionsRow(
    enabled: Boolean,
    onReject: () -> Unit,
    onAccept: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FloatingActionButton(
                onClick = { if (enabled) onReject() },
                containerColor = Color(0xFFD32F2F),
                contentColor = Color.White,
                modifier = Modifier.size(72.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Decline",
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Decline",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            FloatingActionButton(
                onClick = { if (enabled) onAccept() },
                containerColor = Color(0xFF2E7D32),
                contentColor = Color.White,
                modifier = Modifier.size(72.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Accept",
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Accept",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun ActiveCallDisconnectRow(
    isTerminal: Boolean,
    enabled: Boolean,
    onDisconnect: () -> Unit,
    onCloseUi: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isTerminal) {
            Button(
                onClick = onCloseUi,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64))
            ) {
                Text("Close")
            }
        } else {
            FloatingActionButton(
                onClick = { if (enabled) onDisconnect() },
                containerColor = Color(0xFFD32F2F),
                contentColor = Color.White,
                modifier = Modifier.size(72.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "End Call",
                    modifier = Modifier.size(32.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "End Call",
                color = Color.White,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun EmptyTelecomCallState(onCloseUi: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Call Ended",
            style = MaterialTheme.typography.headlineSmall,
            color = Color.White
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onCloseUi) {
            Text("Close")
        }
    }
}

@Composable
private fun rememberElapsedSeconds(connectTimeMillis: Long, isActive: Boolean): Long {
    var elapsed by remember(connectTimeMillis, isActive) { mutableLongStateOf(0L) }
    LaunchedEffect(connectTimeMillis, isActive) {
        if (!isActive || connectTimeMillis <= 0L) {
            elapsed = 0L
            return@LaunchedEffect
        }
        while (true) {
            val diffSec = ((System.currentTimeMillis() - connectTimeMillis) / 1000L).coerceAtLeast(0L)
            elapsed = diffSec
            delay(1_000L)
        }
    }
    return elapsed
}

internal fun formatDuration(totalSeconds: Long): String {
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        "%02d:%02d:%02d".format(hours, minutes, seconds)
    } else {
        "%02d:%02d".format(minutes, seconds)
    }
}
