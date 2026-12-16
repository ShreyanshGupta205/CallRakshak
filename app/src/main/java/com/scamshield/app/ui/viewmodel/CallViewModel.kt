package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.calling.CallSessionState
import com.scamshield.app.calling.LiveKitCallManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class CallViewModel @Inject constructor(
    private val callManager: LiveKitCallManager
) : ViewModel() {

    val sessionState: StateFlow<CallSessionState> = callManager.sessionState

    fun joinCall(
        serverUrl: String,
        tokenServerUrl: String,
        roomName: String,
        participantName: String,
        manualToken: String? = null,
        e2eePassphrase: String? = null
    ) {
        viewModelScope.launch {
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
        callManager.disconnect()
    }
}
