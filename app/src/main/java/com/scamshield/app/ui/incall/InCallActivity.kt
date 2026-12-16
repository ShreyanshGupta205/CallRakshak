package com.scamshield.app.ui.incall

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import com.scamshield.app.MainActivity
import com.scamshield.app.telecom.IncomingCallerRiskEvaluator
import com.scamshield.app.telecom.TelecomCallRepository
import com.scamshield.app.telecom.TelecomNotificationManager
import com.scamshield.app.ui.theme.CallRakshakTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Dedicated full-screen Telecom In-Call UI Activity for incoming and ongoing SIM calls.
 * Survives lockscreen and screen-off states independently of MainActivity.
 */
@AndroidEntryPoint
class InCallActivity : ComponentActivity() {

    @Inject
    lateinit var telecomCallRepository: TelecomCallRepository

    @Inject
    lateinit var telecomNotificationManager: TelecomNotificationManager

    @Inject
    lateinit var incomingCallerRiskEvaluator: IncomingCallerRiskEvaluator

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()

        setContent {
            val calls by telecomCallRepository.calls.collectAsState()
            val primaryCall by telecomCallRepository.primaryCall.collectAsState()
            val ringingCall by telecomCallRepository.ringingCall.collectAsState()
            val heldCall by telecomCallRepository.heldCall.collectAsState()
            val audioState by telecomCallRepository.audioState.collectAsState()
            val dtmfDigits by telecomCallRepository.dtmfDigits.collectAsState()
            val activityScope = rememberCoroutineScope()
            var hasSeenCall by remember { mutableStateOf(calls.isNotEmpty()) }

            LaunchedEffect(calls) {
                telecomNotificationManager.syncNotification(calls)
                if (calls.isNotEmpty()) {
                    hasSeenCall = true
                } else if (hasSeenCall) {
                    finishAndRemoveTaskSafely()
                }
            }

            CallRakshakTheme {
                TelecomInCallScreen(
                    ringingCall = ringingCall,
                    primaryCall = primaryCall,
                    heldCall = heldCall,
                    totalCallCount = calls.size,
                    audioState = audioState,
                    dtmfDigits = dtmfDigits,
                    onAcceptCall = { callId -> telecomCallRepository.answerCall(callId) },
                    onRejectCall = { callId -> telecomCallRepository.rejectCall(callId) },
                    onDisconnectCall = { callId -> telecomCallRepository.disconnectCall(callId) },
                    onToggleMute = { telecomCallRepository.toggleMute() },
                    onToggleSpeakerOrAudio = { telecomCallRepository.toggleSpeakerOrCycleAudio() },
                    onSelectAudioEndpoint = { endpointId -> telecomCallRepository.selectAudioEndpoint(endpointId) },
                    onToggleHold = { callId -> telecomCallRepository.toggleHold(callId) },
                    onSwapCalls = { telecomCallRepository.swapCalls() },
                    onMergeCalls = { callId -> telecomCallRepository.mergeCalls(callId) },
                    onPlayDtmf = { callId, digit -> telecomCallRepository.playDtmfDigit(callId, digit) },
                    onAddCall = {
                        val dialIntent = Intent(this, MainActivity::class.java).apply {
                            action = Intent.ACTION_DIAL
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                        }
                        runCatching { startActivity(dialIntent) }
                    },
                    onReportSpamAndDisconnect = { callId, phoneNumber, reason ->
                        telecomCallRepository.disconnectCall(callId)
                        if (phoneNumber.isNotBlank()) {
                            activityScope.launch {
                                incomingCallerRiskEvaluator.reportNumberAsSpam(phoneNumber, reason)
                            }
                        }
                    },
                    onCloseUi = { finishAndRemoveTaskSafely() }
                )
            }
        }
    }

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                    WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun finishAndRemoveTaskSafely() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            finishAndRemoveTask()
        } else {
            finish()
        }
    }

    companion object {
        fun createLaunchIntent(context: Context): Intent {
            return Intent(context, InCallActivity::class.java).apply {
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP or
                        Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                )
            }
        }
    }
}
