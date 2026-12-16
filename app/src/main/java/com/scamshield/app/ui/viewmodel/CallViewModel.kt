package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.calling.LiveKitCallManager
import com.scamshield.app.detection.CallRakshakRiskAssessment
import com.scamshield.app.detection.RealTimeProtectionCoordinator
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.LiveTranscriptSegment
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.screens.ScamAlertUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callManager: LiveKitCallManager,
    private val speechCoordinator: DualSpeechRecognitionCoordinator,
    private val protectionCoordinator: RealTimeProtectionCoordinator
) : ViewModel() {

    val sessionState: StateFlow<CallSessionState> = callManager.sessionState
    val liveTranscripts: StateFlow<List<LiveTranscriptSegment>> = speechCoordinator.transcripts
    val speechStatus: StateFlow<SpeechEngineStatus> = speechCoordinator.status
    val latestRiskAssessment: StateFlow<CallRakshakRiskAssessment?> = protectionCoordinator.latestAssessment
    val activeAlert: StateFlow<ScamAlertUiModel?> = protectionCoordinator.activeAlert

    fun joinCall(
        serverUrl: String,
        tokenServerUrl: String,
        roomName: String,
        participantName: String,
        manualToken: String? = null,
        e2eePassphrase: String? = null
    ) {
        viewModelScope.launch {
            protectionCoordinator.startMonitoring(roomName = roomName)
            speechCoordinator.start()
            callManager.joinCall(
                serverUrl = serverUrl,
                tokenServerUrl = tokenServerUrl,
                roomName = roomName,
                participantName = participantName,
                manualToken = manualToken,
                e2eePassphrase = e2eePassphrase
            )
        }
    }

    fun toggleMute() {
        viewModelScope.launch {
            callManager.toggleMute()
        }
    }

    fun toggleSpeakerphone() {
        callManager.toggleSpeakerphone()
    }

    fun dismissAlert() {
        protectionCoordinator.dismissActiveAlert()
    }

    fun markCallSafe() {
        protectionCoordinator.markCurrentCallSafe()
    }

    fun endCall() {
        protectionCoordinator.stopMonitoring()
        speechCoordinator.stopAndClear()
        callManager.disconnect()
    }
}
