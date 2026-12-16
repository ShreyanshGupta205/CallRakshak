package com.scamshield.app.ui.incall

import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMerge
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BluetoothAudio
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.Headset
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhoneInTalk
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SwapCalls
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.detection.CallRakshakRiskAssessment
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.TelecomAudioEndpoint
import com.scamshield.app.telecom.TelecomAudioEndpointType
import com.scamshield.app.telecom.TelecomAudioState
import com.scamshield.app.telecom.TelecomCallState
import com.scamshield.app.telecom.TelecomCallUiModel
import com.scamshield.app.ui.components.BannerTone
import com.scamshield.app.ui.components.WarningBanner
import com.scamshield.app.ui.theme.CrimsonAlert
import com.scamshield.app.ui.theme.BackgroundDark
import com.scamshield.app.ui.theme.SurfaceDark
import com.scamshield.app.ui.theme.EmeraldTrust
import com.scamshield.app.ui.theme.RakshakRadius
import com.scamshield.app.ui.theme.RakshakSpacing
import com.scamshield.app.ui.theme.TabularNumberStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Phase UI-3 Material 3 Expressive incoming, outgoing, and ongoing Android Telecom SIM call UI.
 * Handles incoming Answer/Decline, outgoing Dialing/Connecting, live duration, Mute,
 * Speaker/Bluetooth/Wired audio endpoint routing, Hold/Resume, DTMF keypad, Call Waiting,
 * Swap, and Merge against real Telecom Call objects.
 */
@Composable
fun TelecomInCallScreen(
    ringingCall: TelecomCallUiModel?,
    primaryCall: TelecomCallUiModel?,
    heldCall: TelecomCallUiModel? = null,
    totalCallCount: Int,
    audioState: TelecomAudioState = TelecomAudioState(),
    dtmfDigits: String = "",
    onAcceptCall: (String) -> Unit,
    onRejectCall: (String) -> Unit,
    onDisconnectCall: (String) -> Unit,
    onToggleMute: () -> Unit = {},
    onToggleSpeakerOrAudio: () -> Unit = {},
    onSelectAudioEndpoint: (String) -> Unit = {},
    onToggleHold: (String) -> Unit = {},
    onSwapCalls: () -> Unit = {},
    onMergeCalls: (String) -> Unit = {},
    onPlayDtmf: (String, Char) -> Unit = { _, _ -> },
    onAddCall: () -> Unit = {},
    onReportSpamAndDisconnect: (callId: String, phoneNumber: String, reason: String) -> Unit = { callId, _, _ ->
        onDisconnectCall(callId)
    },
    onCloseUi: () -> Unit
) {
    val isCallWaiting = ringingCall != null &&
        primaryCall != null &&
        primaryCall.callId != ringingCall.callId

    val mainModel = if (isCallWaiting) primaryCall else (ringingCall ?: primaryCall)
    var showDtmfKeypad by remember { mutableStateOf(false) }
    var showAudioRouteSheet by remember { mutableStateOf(false) }
    var showScamAssistDialog by remember { mutableStateOf(false) }
    val riskEngine = remember { CallRakshakRiskEngine(HinglishNormalizer()) }
    var assistQuery by remember(mainModel?.callId) { mutableStateOf("") }
    var assistAssessment by remember(mainModel?.callId) { mutableStateOf<CallRakshakRiskAssessment?>(null) }

    if (showAudioRouteSheet && audioState.availableEndpoints.isNotEmpty()) {
        AudioEndpointSelectorDialog(
            audioState = audioState,
            onSelect = { endpoint ->
                onSelectAudioEndpoint(endpoint.id)
                showAudioRouteSheet = false
            },
            onDismiss = { showAudioRouteSheet = false }
        )
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BackgroundDark
    ) {
        if (mainModel == null) {
            EmptyTelecomCallState(onCloseUi = onCloseUi)
            return@Surface
        }

        val elapsedSeconds = rememberElapsedSeconds(
            connectTimeMillis = mainModel.connectTimeMillis,
            isActive = mainModel.state == TelecomCallState.ACTIVE || mainModel.state == TelecomCallState.HOLDING
        )
        val isRingingOrConnecting = mainModel.state == TelecomCallState.RINGING ||
            mainModel.state == TelecomCallState.DIALING ||
            mainModel.state == TelecomCallState.CONNECTING

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0E243C), Color(0xFF0A1624), BackgroundDark)
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = RakshakSpacing.lg, vertical = RakshakSpacing.md)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header: Call Waiting, Held call banner, State pill & Tabular Timer
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(RakshakSpacing.xs)
                ) {
                    if (isCallWaiting) {
                        val waiting = ringingCall
                        CallWaitingBanner(
                            waitingCall = waiting,
                            onAnswerWaiting = { onAcceptCall(waiting.callId) },
                            onRejectWaiting = { onRejectCall(waiting.callId) }
                        )
                    }

                    if (heldCall != null && heldCall.callId != mainModel.callId) {
                        HeldCallBanner(
                            heldCall = heldCall,
                            canMerge = mainModel.canMergeConference,
                            onSwap = onSwapCalls,
                            onMerge = { onMergeCalls(mainModel.callId) }
                        )
                    }

                    val statusBadgeColor = when (mainModel.state) {
                        TelecomCallState.RINGING -> Color(0xFF1E4E5A)
                        TelecomCallState.ACTIVE -> Color(0xFF14452F)
                        TelecomCallState.HOLDING -> Color(0xFF4A3516)
                        else -> SurfaceDark
                    }
                    Surface(
                        shape = RoundedCornerShape(RakshakRadius.pill),
                        color = statusBadgeColor
                    ) {
                        Text(
                            text = when {
                                mainModel.state == TelecomCallState.RINGING -> "INCOMING PHONE CALL"
                                mainModel.isConference -> "CONFERENCE CALL"
                                else -> mainModel.state.label.uppercase()
                            },
                            style = MaterialTheme.typography.labelLarge,
                            letterSpacing = 1.4.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (mainModel.state == TelecomCallState.RINGING) {
                                Color(0xFF80CBC4)
                            } else {
                                Color(0xFFA5D6A7)
                            },
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    if (mainModel.state == TelecomCallState.ACTIVE || mainModel.state == TelecomCallState.HOLDING) {
                        Text(
                            text = formatDuration(elapsedSeconds),
                            style = TabularNumberStyle.copy(fontSize = 24.sp, fontWeight = FontWeight.SemiBold),
                            color = Color.White
                        )
                    }

                    if (totalCallCount > 1 && !isCallWaiting) {
                        Text(
                            text = "$totalCallCount active Telecom calls",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFFFFCC80)
                        )
                    }
                }

                // Middle: Expressive Caller Identity Card OR In-Call DTMF Keypad
                if (showDtmfKeypad && mainModel.state != TelecomCallState.RINGING) {
                    DtmfKeypadCard(
                        dtmfDigits = dtmfDigits,
                        onDigit = { ch -> onPlayDtmf(mainModel.callId, ch) },
                        onClose = { showDtmfKeypad = false }
                    )
                } else {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.sm)
                    ) {
                        ExpressiveCallerAvatar(
                            displayTitle = mainModel.primaryTitle(),
                            photoUri = mainModel.contactPhotoUri,
                            pulseRing = isRingingOrConnecting
                        )

                        Text(
                            text = mainModel.primaryTitle(),
                            style = MaterialTheme.typography.headlineLarge,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )

                        Text(
                            text = mainModel.secondarySubtitle(),
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFCBD5E1),
                            textAlign = TextAlign.Center
                        )

                        if (mainModel.isSavedContact) {
                            Surface(
                                shape = RoundedCornerShape(RakshakRadius.pill),
                                color = Color(0xFF1A3A2B)
                            ) {
                                Text(
                                    text = "Saved Contact",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF86EFAC),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        } else if (mainModel.isVerifiedCallerId && mainModel.spamRiskLevel == null) {
                            Surface(
                                shape = RoundedCornerShape(RakshakRadius.pill),
                                color = Color(0xFF143D33)
                            ) {
                                Text(
                                    text = "Carrier Verified Caller ID",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF6EE7B7),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (mainModel.spamRiskLevel != null && mainModel.spamRiskLevel >= ThreatLevel.MEDIUM) {
                            WarningBanner(
                                title = "SUSPECTED SPAM / SCAM CALLER",
                                reason = mainModel.spamReason ?: "Caller matched local spam or verification risk indicators.",
                                tone = if (mainModel.spamRiskLevel >= ThreatLevel.HIGH) {
                                    BannerTone.HIGH_RISK
                                } else {
                                    BannerTone.WARNING
                                }
                            )
                        }

                        val currentAssist = assistAssessment
                        if (currentAssist != null && currentAssist.shouldAlert) {
                            WarningBanner(
                                title = currentAssist.headline.ifBlank { "MID-CALL SCAM RISK" },
                                reason = "${currentAssist.reason} • Say: \"${currentAssist.safeResponse}\"",
                                tone = if (currentAssist.threatLevel >= ThreatLevel.HIGH) {
                                    BannerTone.HIGH_RISK
                                } else {
                                    BannerTone.WARNING
                                }
                            )
                        }

                        CellularProtectionDisclaimerCard(
                            isCellularCall = !mainModel.isVoipAudioMode,
                            onOpenScamAssist = { showScamAssistDialog = true }
                        )
                    }
                }

                // Bottom: Incoming Accept/Decline OR Expressive Ongoing Control Surface + End Call
                if (mainModel.state == TelecomCallState.RINGING) {
                    IncomingCallActionsRow(
                        enabled = !mainModel.actionInProgress,
                        onReject = { onRejectCall(mainModel.callId) },
                        onAccept = { onAcceptCall(mainModel.callId) }
                    )
                } else {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(RakshakSpacing.md)
                    ) {
                        if (!mainModel.state.isTerminal) {
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(RakshakRadius.xl),
                                color = Color(0xFF132539)
                            ) {
                                Box(modifier = Modifier.padding(RakshakSpacing.sm)) {
                                    OngoingControlsGrid(
                                        call = mainModel,
                                        hasHeldCall = heldCall != null && heldCall.callId != mainModel.callId,
                                        audioState = audioState,
                                        isKeypadOpen = showDtmfKeypad,
                                        onToggleMute = onToggleMute,
                                        onToggleKeypad = { showDtmfKeypad = !showDtmfKeypad },
                                        onAudioClick = {
                                            if (audioState.availableEndpoints.size > 2) {
                                                showAudioRouteSheet = true
                                            } else {
                                                onToggleSpeakerOrAudio()
                                            }
                                        },
                                        onToggleHold = { onToggleHold(mainModel.callId) },
                                        onAddCall = onAddCall,
                                        onSwapOrMerge = {
                                            if (mainModel.canMergeConference) {
                                                onMergeCalls(mainModel.callId)
                                            } else {
                                                onSwapCalls()
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        ActiveCallDisconnectRow(
                            isTerminal = mainModel.state.isTerminal,
                            enabled = !mainModel.actionInProgress,
                            onDisconnect = { onDisconnectCall(mainModel.callId) },
                            onCloseUi = onCloseUi
                        )
                    }
                }
            }

            if (showScamAssistDialog) {
                InCallScamAssistDialog(
                    callerLabel = mainModel.primaryTitle(),
                    queryText = assistQuery,
                    assessment = assistAssessment,
                    onQueryChange = { assistQuery = it },
                    onEvaluatePhrase = { phrase ->
                        assistQuery = phrase
                        assistAssessment = riskEngine.evaluateSingleTurnStateless(
                            text = phrase,
                            speaker = SpeakerIdentity.REMOTE_CALLER
                        )
                    },
                    onEndAndReportSpam = { reason ->
                        showScamAssistDialog = false
                        onReportSpamAndDisconnect(mainModel.callId, mainModel.phoneNumber, reason)
                    },
                    onDismiss = { showScamAssistDialog = false }
                )
            }
        }
    }
}

@Composable
private fun ExpressiveCallerAvatar(
    displayTitle: String,
    photoUri: String?,
    pulseRing: Boolean
) {
    val transition = rememberInfiniteTransition(label = "call_pulse")
    val ringScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    Box(contentAlignment = Alignment.Center) {
        if (pulseRing) {
            Box(
                modifier = Modifier
                    .size(124.dp)
                    .scale(ringScale)
                    .clip(CircleShape)
                    .border(2.dp, EmeraldTrust.copy(alpha = 0.45f), CircleShape)
                    .background(EmeraldTrust.copy(alpha = 0.08f))
            )
        }
        CallerAvatar(
            displayTitle = displayTitle,
            photoUri = photoUri
        )
    }
}

@Composable
private fun CallWaitingBanner(
    waitingCall: TelecomCallUiModel,
    onAnswerWaiting: () -> Unit,
    onRejectWaiting: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RakshakRadius.lg),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1B3A4B))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "CALL WAITING • ${waitingCall.primaryTitle()}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = Color(0xFF80CBC4)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onRejectWaiting,
                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                    shape = RoundedCornerShape(RakshakRadius.pill),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text("Decline", fontSize = 13.sp)
                }
                Button(
                    onClick = onAnswerWaiting,
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldTrust),
                    shape = RoundedCornerShape(RakshakRadius.pill),
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(vertical = 8.dp)
                ) {
                    Text("Hold & Answer", fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun HeldCallBanner(
    heldCall: TelecomCallUiModel,
    canMerge: Boolean,
    onSwap: () -> Unit,
    onMerge: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RakshakRadius.md),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "ON HOLD",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFFFCC80)
                )
                Text(
                    text = heldCall.primaryTitle(),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilledTonalButton(onClick = onSwap) {
                    Icon(Icons.Default.SwapCalls, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Swap")
                }
                if (canMerge) {
                    FilledTonalButton(onClick = onMerge) {
                        Icon(Icons.AutoMirrored.Filled.CallMerge, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Merge")
                    }
                }
            }
        }
    }
}

@Composable
private fun OngoingControlsGrid(
    call: TelecomCallUiModel,
    hasHeldCall: Boolean,
    audioState: TelecomAudioState,
    isKeypadOpen: Boolean,
    onToggleMute: () -> Unit,
    onToggleKeypad: () -> Unit,
    onAudioClick: () -> Unit,
    onToggleHold: () -> Unit,
    onAddCall: () -> Unit,
    onSwapOrMerge: () -> Unit
) {
    val activeAudioType = audioState.activeEndpoint?.type ?: TelecomAudioEndpointType.EARPIECE
    val audioIcon = when (activeAudioType) {
        TelecomAudioEndpointType.SPEAKER -> Icons.AutoMirrored.Filled.VolumeUp
        TelecomAudioEndpointType.BLUETOOTH -> Icons.Default.BluetoothAudio
        TelecomAudioEndpointType.WIRED_HEADSET -> Icons.Default.Headset
        else -> Icons.Default.PhoneInTalk
    }
    val audioLabel = when {
        audioState.availableEndpoints.size > 2 -> audioState.activeEndpoint?.name ?: activeAudioType.label
        activeAudioType == TelecomAudioEndpointType.SPEAKER -> "Speaker On"
        else -> "Speaker"
    }

    val isHeld = call.state == TelecomCallState.HOLDING
    val canHoldOrResume = call.canHold || isHeld || call.state == TelecomCallState.ACTIVE

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CallControlTile(
                icon = if (audioState.isMuted) Icons.Default.MicOff else Icons.Default.Mic,
                label = if (audioState.isMuted) "Unmute" else "Mute",
                active = audioState.isMuted,
                enabled = true,
                onClick = onToggleMute
            )
            CallControlTile(
                icon = Icons.Default.Dialpad,
                label = "Keypad",
                active = isKeypadOpen,
                enabled = true,
                onClick = onToggleKeypad
            )
            CallControlTile(
                icon = audioIcon,
                label = audioLabel,
                active = activeAudioType != TelecomAudioEndpointType.EARPIECE,
                enabled = true,
                onClick = onAudioClick
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            CallControlTile(
                icon = if (isHeld) Icons.Default.PlayArrow else Icons.Default.Pause,
                label = if (isHeld) "Resume" else "Hold",
                active = isHeld,
                enabled = canHoldOrResume && call.state != TelecomCallState.DIALING && call.state != TelecomCallState.CONNECTING,
                onClick = onToggleHold
            )
            CallControlTile(
                icon = Icons.Default.Add,
                label = "Add Call",
                active = false,
                enabled = true,
                onClick = onAddCall
            )
            CallControlTile(
                icon = if (call.canMergeConference) Icons.AutoMirrored.Filled.CallMerge else Icons.Default.SwapCalls,
                label = if (call.canMergeConference) "Merge" else "Swap",
                active = false,
                enabled = hasHeldCall || call.canMergeConference,
                onClick = onSwapOrMerge
            )
        }
    }
}

@Composable
private fun CallControlTile(
    icon: ImageVector,
    label: String,
    active: Boolean,
    enabled: Boolean,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(RakshakRadius.md))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(width = 72.dp, height = 56.dp)
                .clip(if (active) RoundedCornerShape(RakshakRadius.pill) else CircleShape)
                .background(
                    when {
                        !enabled -> Color(0xFF15202B)
                        active -> Color.White
                        else -> Color(0xFF1F364D)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    !enabled -> Color(0xFF546E7A)
                    active -> BackgroundDark
                    else -> Color.White
                },
                modifier = Modifier.size(26.dp)
            )
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = label,
            color = if (enabled) Color.White else Color(0xFF607D8B),
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1
        )
    }
}

@Composable
private fun DtmfKeypadCard(
    dtmfDigits: String,
    onDigit: (Char) -> Unit,
    onClose: () -> Unit
) {
    val rows = listOf(
        listOf('1', '2', '3'),
        listOf('4', '5', '6'),
        listOf('7', '8', '9'),
        listOf('*', '0', '#')
    )
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(RakshakRadius.xl),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = dtmfDigits.ifBlank { "DTMF Keypad" },
                    style = TabularNumberStyle.copy(fontSize = 18.sp),
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                TextButton(onClick = onClose) {
                    Text("Hide", color = Color(0xFF80CBC4))
                }
            }

            rows.forEach { row ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    row.forEach { digit ->
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF1F3852))
                                .clickable { onDigit(digit) },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = digit.toString(),
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioEndpointSelectorDialog(
    audioState: TelecomAudioState,
    onSelect: (TelecomAudioEndpoint) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select Audio Output") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                audioState.availableEndpoints.forEach { endpoint ->
                    val isSelected = endpoint.id == audioState.activeEndpoint?.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelect(endpoint) }
                            .padding(horizontal = 10.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = endpoint.name,
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                        )
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = "Selected",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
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
            .size(104.dp)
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
                    fontSize = 40.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            } else {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = "Caller",
                    tint = Color.White,
                    modifier = Modifier.size(50.dp)
                )
            }
        }
    }
}

@Composable
private fun CellularProtectionDisclaimerCard(
    isCellularCall: Boolean,
    onOpenScamAssist: () -> Unit = {}
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = RoundedCornerShape(RakshakRadius.lg),
        colors = CardDefaults.cardColors(containerColor = SurfaceDark)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.Top) {
                Icon(
                    imageVector = Icons.Default.Info,
                    contentDescription = null,
                    tint = Color(0xFFFFCC80),
                    modifier = Modifier.size(18.dp)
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
                        text = "Android blocks SIM call audio. Tap below if caller asks for OTP, KYC, UPI, or apps.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFB0BEC5)
                    )
                }
            }
            FilledTonalButton(
                onClick = onOpenScamAssist,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = Color(0xFF1E3A5F),
                    contentColor = Color.White
                ),
                shape = RoundedCornerShape(RakshakRadius.pill)
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Check What Caller Asked",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
private fun InCallScamAssistDialog(
    callerLabel: String,
    queryText: String,
    assessment: CallRakshakRiskAssessment?,
    onQueryChange: (String) -> Unit,
    onEvaluatePhrase: (String) -> Unit,
    onEndAndReportSpam: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val quickTactics = remember {
        listOf(
            "OTP / PIN" to "Please share your OTP or ATM PIN immediately.",
            "KYC / Block" to "Your bank KYC expired and account will be blocked today. Verify immediately.",
            "Police / Arrest" to "This is CBI police officer. You are under digital arrest.",
            "AnyDesk / App" to "Install AnyDesk app and share your screen right now.",
            "UPI / Scan QR" to "Scan this QR code and enter your UPI PIN to receive money.",
            "Parcel / Fine" to "Customs seized your parcel. Pay urgent fine immediately."
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .clickable(onClick = onDismiss)
            .padding(16.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(RakshakRadius.xl),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Shield, contentDescription = null, tint = EmeraldTrust)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Mid-Call Scam Check",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Back to Call")
                    }
                }

                Text(
                    text = "Tap what $callerLabel is asking for, or type their request to check it locally:",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    quickTactics.chunked(2).forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            rowItems.forEach { (label, prompt) ->
                                FilterChip(
                                    selected = queryText == prompt,
                                    onClick = { onEvaluatePhrase(prompt) },
                                    label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = queryText,
                    onValueChange = onQueryChange,
                    label = { Text("Or type caller's request (Hindi/English)") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        if (queryText.isNotBlank()) onEvaluatePhrase(queryText)
                    },
                    enabled = queryText.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Run Local Scam Engine")
                }

                if (assessment != null) {
                    val isRisky = assessment.shouldAlert
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = if (isRisky) {
                                CrimsonAlert.copy(alpha = 0.14f)
                            } else {
                                EmeraldTrust.copy(alpha = 0.14f)
                            }
                        ),
                        shape = RoundedCornerShape(RakshakRadius.md)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${assessment.threatLevel.name}: ${assessment.headline}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (isRisky) CrimsonAlert else EmeraldTrust
                            )
                            Text(
                                text = assessment.reason,
                                style = MaterialTheme.typography.bodySmall
                            )
                            if (isRisky) {
                                Text(
                                    text = "Say back: \"${assessment.safeResponse}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Button(
                                    onClick = { onEndAndReportSpam(assessment.reason) },
                                    colors = ButtonDefaults.buttonColors(containerColor = CrimsonAlert),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(top = 6.dp)
                                ) {
                                    Icon(Icons.Default.CallEnd, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("End Call & Flag Spam")
                                }
                            }
                        }
                    }
                }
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
                containerColor = CrimsonAlert,
                contentColor = Color.White,
                modifier = Modifier.size(76.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "Decline",
                    modifier = Modifier.size(34.dp)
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
                containerColor = EmeraldTrust,
                contentColor = Color.White,
                modifier = Modifier.size(76.dp),
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Default.Call,
                    contentDescription = "Accept",
                    modifier = Modifier.size(34.dp)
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
            .padding(bottom = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (isTerminal) {
            Button(
                onClick = onCloseUi,
                shape = RoundedCornerShape(RakshakRadius.pill),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF455A64))
            ) {
                Text("Close")
            }
        } else {
            FloatingActionButton(
                onClick = { if (enabled) onDisconnect() },
                containerColor = CrimsonAlert,
                contentColor = Color.White,
                modifier = Modifier.size(width = 92.dp, height = 64.dp),
                shape = RoundedCornerShape(RakshakRadius.pill)
            ) {
                Icon(
                    imageVector = Icons.Default.CallEnd,
                    contentDescription = "End Call",
                    modifier = Modifier.size(30.dp)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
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
