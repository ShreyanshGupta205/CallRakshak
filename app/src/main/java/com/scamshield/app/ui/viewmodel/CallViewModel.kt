package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.calling.LiveKitCallManager
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.LiveTranscriptSegment
import com.scamshield.app.speech.SpeechEngineStatus
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callManager: LiveKitCallManager,
    private val speechCoordinator: DualSpeechRecognitionCoordinator
) : ViewModel() {

    val sessionState: StateFlow<CallSessionState> = callManager.sessionState
    val liveTranscripts: StateFlow<List<LiveTranscriptSegment>> = speechCoordinator.transcripts
    val speechStatus: StateFlow<SpeechEngineStatus> = speechCoordinator.status

    fun joinCall(
        serverUrl: String,
        tokenServerUrl: String,
        roomName: String,
        participantName: String,
        manualToken: String? = null,
        e2eePassphrase: String? = null
    ) {
        viewModelScope.launch {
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

    fun endCall() {
        speechCoordinator.stopAndClear()
        callManager.disconnect()
    }
}
