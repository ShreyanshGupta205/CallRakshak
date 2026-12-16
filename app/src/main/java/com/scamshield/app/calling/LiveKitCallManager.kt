package com.scamshield.app.calling

import android.content.Context
import android.media.AudioManager
import android.util.Log
import com.scamshield.app.BuildConfig
import com.scamshield.app.audio.DualAudioPipeline
import com.scamshield.app.privacy.PrivacySecurityAuditor
import dagger.hilt.android.qualifiers.ApplicationContext
import io.livekit.android.AudioOptions
import io.livekit.android.ConnectOptions
import io.livekit.android.LiveKit
import io.livekit.android.LiveKitOverrides
import io.livekit.android.RoomOptions
import io.livekit.android.audio.AudioProcessorOptions
import io.livekit.android.e2ee.BaseKeyProvider
import io.livekit.android.e2ee.E2EEOptions
import io.livekit.android.events.RoomEvent
import io.livekit.android.events.collect
import io.livekit.android.room.Room
import io.livekit.android.room.track.LocalAudioTrack
import io.livekit.android.room.track.RemoteAudioTrack
import io.livekit.android.room.track.Track
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages two-person LiveKit audio calls (connect, publish mic, subscribe remote audio,
 * mute/unmute, speakerphone, reconnect, and disconnect).
 *
 * Exposes optional audio processor / track attachment hooks for Phase 3 dual-stream PCM capture.
 */
@Singleton
class LiveKitCallManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val tokenClient: LiveKitTokenClient,
    private val dualAudioPipeline: DualAudioPipeline
) {
    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val callMutex = Mutex()

    private val _sessionState = MutableStateFlow(CallSessionState())
    val sessionState: StateFlow<CallSessionState> = _sessionState.asStateFlow()

    private var room: Room? = null
    private var eventJob: Job? = null
    @Volatile
    private var activeJoinJob: Job? = null
    private var audioProcessorOptions: AudioProcessorOptions? = dualAudioPipeline.audioProcessorOptions
    private var onRemoteAudioTrackChanged: ((RemoteAudioTrack?) -> Unit)? = null
    private var onLocalAudioTrackChanged: ((LocalAudioTrack?) -> Unit)? = null

    fun configureAudioHooks(
        processorOptions: AudioProcessorOptions? = null,
        onLocalTrack: ((LocalAudioTrack?) -> Unit)? = null,
        onRemoteTrack: ((RemoteAudioTrack?) -> Unit)? = null
    ) {
        this.audioProcessorOptions = processorOptions
        this.onLocalAudioTrackChanged = onLocalTrack
        this.onRemoteAudioTrackChanged = onRemoteTrack
    }

    suspend fun joinCall(
        serverUrl: String,
        tokenServerUrl: String,
        roomName: String,
        participantName: String,
        manualToken: String? = null,
        e2eePassphrase: String? = null
    ) {
        activeJoinJob?.cancel()
        val currentJob = currentCoroutineContext()[Job]
        activeJoinJob = currentJob
        callMutex.withLock {
            joinCallLocked(
                serverUrl = serverUrl,
                tokenServerUrl = tokenServerUrl,
                roomName = roomName,
                participantName = participantName,
                manualToken = manualToken,
                e2eePassphrase = e2eePassphrase
            )
        }
    }

    private suspend fun joinCallLocked(
        serverUrl: String,
        tokenServerUrl: String,
        roomName: String,
        participantName: String,
        manualToken: String? = null,
        e2eePassphrase: String? = null
    ) {
        disconnectLocked()

        val cleanRoom = roomName.trim()
        val cleanName = participantName.trim()
        val cleanWsUrl = serverUrl.trim()

        if (cleanRoom.isBlank() || cleanName.isBlank()) {
            _sessionState.update {
                it.copy(
                    connectionState = CallConnectionState.ERROR,
                    errorMessage = "Room name and participant name are required.",
                    statusDetail = "Invalid room parameters"
                )
            }
            return
        }

        val resolvedToken: String
        val resolvedWsUrl: String
        if (!manualToken.isNullOrBlank()) {
            resolvedToken = manualToken.trim()
            resolvedWsUrl = cleanWsUrl
        } else {
            _sessionState.value = CallSessionState(
                roomName = cleanRoom,
                participantName = cleanName,
                serverUrl = cleanWsUrl,
                tokenServerUrl = tokenServerUrl.trim(),
                connectionState = CallConnectionState.FETCHING_TOKEN,
                statusDetail = "Requesting token from local token service..."
            )

            val uniqueIdentity = "${cleanName.replace(Regex("[^A-Za-z0-9_-]"), "").take(20).ifBlank { "user" }}-${getOrCreateDeviceTag()}"
            Log.i(TAG, "[Step 1/5] Requesting LiveKit token room=$cleanRoom name=$cleanName identity=$uniqueIdentity tokenUrl=$tokenServerUrl")
            val tokenResult = tokenClient.fetchToken(
                tokenServerBaseUrl = tokenServerUrl,
                roomName = cleanRoom,
                participantName = cleanName,
                participantIdentity = uniqueIdentity
            )
            if (tokenResult.isFailure) {
                val msg = tokenResult.exceptionOrNull()?.message ?: "Failed to fetch token"
                Log.e(TAG, "[Step 1/5 FAIL] Token fetch failed for $tokenServerUrl: $msg")
                _sessionState.update {
                    it.copy(
                        connectionState = CallConnectionState.ERROR,
                        errorMessage = "Token server unreachable ($tokenServerUrl): $msg",
                        statusDetail = "Token fetch failed"
                    )
                }
                return
            }
            val resp = tokenResult.getOrThrow()
            resolvedToken = resp.token
            val suggestedWs = resp.wsUrl?.takeIf { it.isNotBlank() }
            resolvedWsUrl = when {
                cleanWsUrl.isBlank() -> suggestedWs ?: CallSessionState.DEFAULT_LIVEKIT_URL
                cleanWsUrl == CallSessionState.DEFAULT_LIVEKIT_URL &&
                    suggestedWs != null &&
                    suggestedWs != CallSessionState.DEFAULT_LIVEKIT_URL -> suggestedWs
                else -> cleanWsUrl
            }
            Log.i(TAG, "[Step 2/5] Token issued for identity=$uniqueIdentity, resolvedWsUrl=$resolvedWsUrl")
        }

        if (resolvedWsUrl.isBlank()) {
            _sessionState.update {
                it.copy(
                    connectionState = CallConnectionState.ERROR,
                    errorMessage = "LiveKit WebSocket URL is required.",
                    statusDetail = "Missing server URL"
                )
            }
            return
        }

        if (!BuildConfig.DEBUG && !PrivacySecurityAuditor.isSecureTransportOrLocalDev(resolvedWsUrl)) {
            _sessionState.update {
                it.copy(
                    connectionState = CallConnectionState.ERROR,
                    errorMessage = "Insecure ws:// URL blocked in release builds. Use wss://.",
                    statusDetail = "Insecure transport blocked"
                )
            }
            return
        }

        _sessionState.update {
            it.copy(
                roomName = cleanRoom,
                participantName = cleanName,
                serverUrl = resolvedWsUrl,
                tokenServerUrl = tokenServerUrl.trim(),
                connectionState = CallConnectionState.CONNECTING,
                isE2eeEnabled = !e2eePassphrase.isNullOrBlank(),
                statusDetail = "Connecting to $resolvedWsUrl...",
                errorMessage = null
            )
        }

        try {
            val e2eeOptions = e2eePassphrase?.takeIf { it.isNotBlank() }?.let { secret ->
                E2EEOptions(
                    keyProvider = BaseKeyProvider(enableSharedKey = true).apply {
                        setSharedKey(secret)
                    }
                )
            }

            val roomOptions = RoomOptions(
                adaptiveStream = true,
                dynacast = true,
                e2eeOptions = e2eeOptions
            )

            val overrides = audioProcessorOptions?.let { procOpts ->
                LiveKitOverrides(
                    audioOptions = AudioOptions(
                        audioProcessorOptions = procOpts
                    )
                )
            } ?: LiveKitOverrides()

            val newRoom = LiveKit.create(
                appContext = context,
                options = roomOptions,
                overrides = overrides
            )
            room = newRoom
            observeRoomEvents(newRoom)

            Log.i(TAG, "[Step 3/5] Connecting WebRTC to $resolvedWsUrl (room=$cleanRoom)...")
            newRoom.connect(
                url = resolvedWsUrl,
                token = resolvedToken,
                options = ConnectOptions(
                    autoSubscribe = true,
                    audio = true,
                    video = false
                )
            )

            Log.i(TAG, "[Step 4/5] Publishing local microphone audio...")
            val micPublished = newRoom.localParticipant.setMicrophoneEnabled(true)
            val localTrack = newRoom.localParticipant
                .getTrackPublication(Track.Source.MICROPHONE)
                ?.track as? LocalAudioTrack
            onLocalAudioTrackChanged?.invoke(localTrack)

            val remoteNames = extractRemoteDisplayNames(newRoom)
            val existingRemoteTrack = findSubscribedRemoteAudioTrack(newRoom)
            if (existingRemoteTrack != null) {
                Log.i(TAG, "[Step 5/5] Existing remote audio track subscribed at join: ${existingRemoteTrack.name}")
                onRemoteAudioTrackChanged?.invoke(existingRemoteTrack)
            }
            Log.i(TAG, "[Step 5/5] Connected to room=$cleanRoom micPublished=$micPublished remoteCount=${remoteNames.size}")

            _sessionState.update {
                it.copy(
                    connectionState = CallConnectionState.CONNECTED,
                    isMicrophonePublished = micPublished,
                    isMuted = !micPublished,
                    remoteParticipants = remoteNames,
                    hasRemoteAudioTrack = existingRemoteTrack != null,
                    statusDetail = if (remoteNames.isEmpty()) {
                        "Connected to $cleanRoom — waiting for other participant"
                    } else {
                        "In call with ${remoteNames.joinToString(", ")}"
                    },
                    errorMessage = null
                )
            }
        } catch (e: CancellationException) {
            Log.d(TAG, "LiveKit joinCall cancelled")
            cleanupRoomOnly()
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "LiveKit connect failed", e)
            cleanupRoomOnly()
            _sessionState.update {
                it.copy(
                    connectionState = CallConnectionState.ERROR,
                    errorMessage = e.message ?: "Connection failed",
                    statusDetail = "Connection failed"
                )
            }
        }
    }

    private fun observeRoomEvents(targetRoom: Room) {
        eventJob?.cancel()
        eventJob = scope.launch {
            targetRoom.events.collect { event ->
                when (event) {
                    is RoomEvent.Connected -> {
                        _sessionState.update {
                            it.copy(
                                connectionState = CallConnectionState.CONNECTED,
                                statusDetail = "Connected",
                                errorMessage = null
                            )
                        }
                    }

                    is RoomEvent.Reconnecting -> {
                        _sessionState.update {
                            it.copy(
                                connectionState = CallConnectionState.RECONNECTING,
                                statusDetail = "Connection lost — reconnecting..."
                            )
                        }
                    }

                    is RoomEvent.Reconnected -> {
                        _sessionState.update {
                            it.copy(
                                connectionState = CallConnectionState.CONNECTED,
                                statusDetail = "Reconnected",
                                errorMessage = null
                            )
                        }
                    }

                    is RoomEvent.Disconnected -> {
                        onRemoteAudioTrackChanged?.invoke(null)
                        onLocalAudioTrackChanged?.invoke(null)
                        val reasonText = event.error?.message ?: event.reason?.name
                        _sessionState.update {
                            it.copy(
                                connectionState = CallConnectionState.DISCONNECTED,
                                isMicrophonePublished = false,
                                hasRemoteAudioTrack = false,
                                remoteParticipants = emptyList(),
                                statusDetail = reasonText?.let { r -> "Disconnected ($r)" } ?: "Disconnected"
                            )
                        }
                    }

                    is RoomEvent.FailedToConnect -> {
                        _sessionState.update {
                            it.copy(
                                connectionState = CallConnectionState.ERROR,
                                errorMessage = event.error.message ?: "Failed to connect",
                                statusDetail = "Failed to connect"
                            )
                        }
                    }

                    is RoomEvent.ParticipantConnected -> {
                        val list = extractRemoteDisplayNames(targetRoom)
                        val joinedName = event.participant.name?.takeIf { it.isNotBlank() }
                            ?: event.participant.identity?.value
                            ?: "Caller"
                        Log.i(TAG, "Remote participant connected: $joinedName (total=${list.size})")
                        _sessionState.update {
                            it.copy(
                                remoteParticipants = list,
                                statusDetail = "$joinedName joined"
                            )
                        }
                    }

                    is RoomEvent.ParticipantDisconnected -> {
                        val list = extractRemoteDisplayNames(targetRoom)
                        val leftName = event.participant.name?.takeIf { it.isNotBlank() }
                            ?: event.participant.identity?.value
                            ?: "Caller"
                        Log.i(TAG, "Remote participant disconnected: $leftName (remaining=${list.size})")
                        _sessionState.update {
                            it.copy(
                                remoteParticipants = list,
                                hasRemoteAudioTrack = list.isNotEmpty() && it.hasRemoteAudioTrack,
                                statusDetail = "$leftName left"
                            )
                        }
                    }

                    is RoomEvent.TrackSubscribed -> {
                        val track = event.track
                        if (track is RemoteAudioTrack) {
                            Log.i(TAG, "Subscribed to RemoteAudioTrack: sid=${track.sid} from=${event.participant.identity?.value}")
                            onRemoteAudioTrackChanged?.invoke(track)
                            _sessionState.update {
                                it.copy(
                                    remoteParticipants = extractRemoteDisplayNames(targetRoom),
                                    hasRemoteAudioTrack = true,
                                    statusDetail = "Two-way audio active"
                                )
                            }
                        }
                    }

                    is RoomEvent.TrackUnsubscribed -> {
                        if (event.track is RemoteAudioTrack) {
                            onRemoteAudioTrackChanged?.invoke(null)
                            _sessionState.update {
                                it.copy(hasRemoteAudioTrack = false)
                            }
                        }
                    }

                    else -> Unit
                }
            }
        }
    }

    suspend fun toggleMute(): Boolean {
        val currentMuted = _sessionState.value.isMuted
        val newMuted = !currentMuted
        val activeRoom = room
        if (activeRoom != null) {
            try {
                activeRoom.localParticipant.setMicrophoneEnabled(!newMuted)
            } catch (e: Exception) {
                Log.e(TAG, "Failed to toggle mic", e)
            }
        }
        _sessionState.update {
            it.copy(
                isMuted = newMuted,
                isMicrophonePublished = !newMuted
            )
        }
        return newMuted
    }

    fun toggleSpeakerphone(): Boolean {
        val newSpeaker = !_sessionState.value.isSpeakerOn
        try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            @Suppress("DEPRECATION")
            audioManager?.isSpeakerphoneOn = newSpeaker
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle speakerphone", e)
        }
        _sessionState.update { it.copy(isSpeakerOn = newSpeaker) }
        return newSpeaker
    }

    fun disconnect() {
        activeJoinJob?.cancel()
        activeJoinJob = null
        scope.launch {
            callMutex.withLock {
                disconnectLocked()
            }
        }
    }

    private fun disconnectLocked() {
        onRemoteAudioTrackChanged?.invoke(null)
        onLocalAudioTrackChanged?.invoke(null)
        cleanupRoomOnly()
        _sessionState.update {
            CallSessionState(
                serverUrl = it.serverUrl,
                tokenServerUrl = it.tokenServerUrl,
                connectionState = CallConnectionState.DISCONNECTED,
                statusDetail = "Call ended"
            )
        }
    }

    private fun cleanupRoomOnly() {
        eventJob?.cancel()
        eventJob = null
        try {
            room?.disconnect()
            room?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing LiveKit room", e)
        }
        room = null
        dualAudioPipeline.reset()
    }

    private fun extractRemoteDisplayNames(targetRoom: Room): List<String> {
        return targetRoom.remoteParticipants.values.map { p ->
            p.name?.takeIf { it.isNotBlank() } ?: p.identity?.value ?: "Participant"
        }
    }

    private fun findSubscribedRemoteAudioTrack(targetRoom: Room): RemoteAudioTrack? {
        return targetRoom.remoteParticipants.values
            .asSequence()
            .flatMap { it.audioTrackPublications.asSequence() }
            .mapNotNull { (_, track) -> track as? RemoteAudioTrack }
            .firstOrNull()
    }

    private fun getOrCreateDeviceTag(): String {
        val prefs = context.getSharedPreferences(PREFS_IDENTITY, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_DEVICE_TAG, null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString().replace("-", "").take(6)
        prefs.edit().putString(KEY_DEVICE_TAG, created).apply()
        return created
    }

    companion object {
        private const val TAG = "LiveKitCallManager"
        private const val PREFS_IDENTITY = "callrakshak_device_identity"
        private const val KEY_DEVICE_TAG = "device_tag"
    }
}
