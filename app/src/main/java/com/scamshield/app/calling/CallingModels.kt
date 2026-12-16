package com.scamshield.app.calling

enum class CallConnectionState {
    DISCONNECTED,
    FETCHING_TOKEN,
    CONNECTING,
    CONNECTED,
    RECONNECTING,
    ERROR
}

data class CallSessionState(
    val roomName: String = "",
    val participantName: String = "",
    val serverUrl: String = DEFAULT_LIVEKIT_URL,
    val tokenServerUrl: String = DEFAULT_TOKEN_SERVER_URL,
    val connectionState: CallConnectionState = CallConnectionState.DISCONNECTED,
    val isMicrophonePublished: Boolean = false,
    val isMuted: Boolean = false,
    val isSpeakerOn: Boolean = false,
    val remoteParticipants: List<String> = emptyList(),
    val hasRemoteAudioTrack: Boolean = false,
    val isE2eeEnabled: Boolean = false,
    val statusDetail: String = "Ready",
    val errorMessage: String? = null
) {
    val isInCall: Boolean
        get() = connectionState == CallConnectionState.CONNECTING ||
            connectionState == CallConnectionState.CONNECTED ||
            connectionState == CallConnectionState.RECONNECTING

    companion object {
        const val DEFAULT_LIVEKIT_URL = "ws://10.0.2.2:7880"
        const val DEFAULT_TOKEN_SERVER_URL = "http://10.0.2.2:8080"
    }
}

data class TokenResponse(
    val token: String,
    val wsUrl: String?
)
