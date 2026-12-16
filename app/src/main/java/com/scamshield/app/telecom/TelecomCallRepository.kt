package com.scamshield.app.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service-level audio routing delegate implemented by DefaultDialerInCallService.
 */
interface TelecomAudioControlDelegate {
    fun applyMuted(muted: Boolean)
    fun selectAudioEndpoint(endpointId: String)
}

/**
 * Service-backed source of truth for active system Android Telecom calls.
 * Survives Activity recreation cleanly because state lives in a Singleton updated by
 * DefaultDialerInCallService and Call.Callback listeners.
 */
@Singleton
class TelecomCallRepository @Inject constructor(
    private val callerLookupHelper: CallerLookupHelper,
    private val callerRiskEvaluator: IncomingCallerRiskEvaluator
) {
    private data class TrackedCall(
        val id: String,
        val call: Call,
        val callback: Call.Callback,
        var contactInfo: CallerContactInfo = CallerContactInfo(),
        var riskVerdict: CallerRiskVerdict = CallerRiskVerdict(),
        var lastActionMillis: Long = 0L
    )

    private val repoScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val idCounter = AtomicLong(0L)
    private val trackedCalls = ConcurrentHashMap<Call, TrackedCall>()

    private val _calls = MutableStateFlow<List<TelecomCallUiModel>>(emptyList())
    val calls: StateFlow<List<TelecomCallUiModel>> = _calls.asStateFlow()

    private val _ringingCall = MutableStateFlow<TelecomCallUiModel?>(null)
    val ringingCall: StateFlow<TelecomCallUiModel?> = _ringingCall.asStateFlow()

    private val _primaryCall = MutableStateFlow<TelecomCallUiModel?>(null)
    val primaryCall: StateFlow<TelecomCallUiModel?> = _primaryCall.asStateFlow()

    private val _heldCall = MutableStateFlow<TelecomCallUiModel?>(null)
    val heldCall: StateFlow<TelecomCallUiModel?> = _heldCall.asStateFlow()

    private val _audioState = MutableStateFlow(TelecomAudioState())
    val audioState: StateFlow<TelecomAudioState> = _audioState.asStateFlow()

    private val _dtmfDigits = MutableStateFlow("")
    val dtmfDigits: StateFlow<String> = _dtmfDigits.asStateFlow()

    @Volatile
    private var audioDelegate: TelecomAudioControlDelegate? = null

    fun attachAudioDelegate(delegate: TelecomAudioControlDelegate?) {
        audioDelegate = delegate
    }

    fun updateAudioState(
        isMuted: Boolean,
        activeEndpoint: TelecomAudioEndpoint?,
        availableEndpoints: List<TelecomAudioEndpoint>
    ) {
        _audioState.value = TelecomAudioState(
            isMuted = isMuted,
            activeEndpoint = activeEndpoint,
            availableEndpoints = availableEndpoints
        )
    }

    fun updateMuteOnly(isMuted: Boolean) {
        _audioState.value = _audioState.value.copy(isMuted = isMuted)
    }

    fun updateActiveEndpoint(activeEndpoint: TelecomAudioEndpoint?) {
        _audioState.value = _audioState.value.copy(activeEndpoint = activeEndpoint)
    }

    fun updateAvailableEndpoints(endpoints: List<TelecomAudioEndpoint>) {
        _audioState.value = _audioState.value.copy(availableEndpoints = endpoints)
    }

    fun hasCalls(): Boolean = trackedCalls.isNotEmpty()

    fun onCallAdded(call: Call): TelecomCallUiModel {
        trackedCalls[call]?.let { existing ->
            publishSnapshot()
            return toUiModel(existing)
        }

        val callId = "tc-${idCounter.incrementAndGet()}"
        val callback = object : Call.Callback() {
            override fun onStateChanged(call: Call, state: Int) {
                Log.i(TAG, "Call $callId state changed -> ${TelecomCallMapper.mapState(state)}")
                if (state == Call.STATE_RINGING || state == Call.STATE_ACTIVE) {
                    trackedCalls[call]?.lastActionMillis = 0L
                }
                publishSnapshot()
            }

            override fun onDetailsChanged(call: Call, details: Call.Details) {
                Log.d(TAG, "Call $callId details updated")
                refreshContactInfoAsync(call)
                publishSnapshot()
            }

            override fun onConferenceableCallsChanged(call: Call, conferenceableCalls: List<Call>) {
                Log.d(TAG, "Call $callId conferenceable=${conferenceableCalls.size}")
                publishSnapshot()
            }

            override fun onCallDestroyed(call: Call) {
                Log.i(TAG, "Call $callId destroyed")
                onCallRemoved(call)
            }
        }

        val entry = TrackedCall(id = callId, call = call, callback = callback)
        trackedCalls[call] = entry
        call.registerCallback(callback)
        refreshContactInfoAsync(call)
        publishSnapshot()
        return toUiModel(entry)
    }

    fun onCallRemoved(call: Call) {
        val removed = trackedCalls.remove(call)
        if (removed != null) {
            runCatching { call.unregisterCallback(removed.callback) }
            Log.i(TAG, "Removed call ${removed.id}")
        }
        publishSnapshot()
    }

    fun clearAll() {
        trackedCalls.keys.toList().forEach { call ->
            val removed = trackedCalls.remove(call)
            if (removed != null) {
                runCatching { call.unregisterCallback(removed.callback) }
            }
        }
        _dtmfDigits.value = ""
        publishSnapshot()
    }

    fun toggleMute() {
        val targetMuted = !_audioState.value.isMuted
        audioDelegate?.applyMuted(targetMuted)
    }

    fun selectAudioEndpoint(endpointId: String) {
        audioDelegate?.selectAudioEndpoint(endpointId)
    }

    fun toggleSpeakerOrCycleAudio() {
        val current = _audioState.value
        val activeType = current.activeEndpoint?.type
        val speaker = current.availableEndpoints.firstOrNull { it.type == TelecomAudioEndpointType.SPEAKER }
        val nonSpeaker = current.availableEndpoints.firstOrNull { it.type == TelecomAudioEndpointType.BLUETOOTH }
            ?: current.availableEndpoints.firstOrNull { it.type == TelecomAudioEndpointType.WIRED_HEADSET }
            ?: current.availableEndpoints.firstOrNull { it.type == TelecomAudioEndpointType.EARPIECE }

        val target = if (activeType == TelecomAudioEndpointType.SPEAKER) nonSpeaker else speaker
        if (target != null) {
            audioDelegate?.selectAudioEndpoint(target.id)
        }
    }

    fun toggleHold(callId: String): Boolean {
        val entry = findById(callId) ?: return false
        val state = TelecomCallMapper.mapState(TelecomCallMapper.readPlatformState(entry.call))
        if (!tryAcquireActionLock(entry)) return false
        return when (state) {
            TelecomCallState.ACTIVE -> {
                Log.i(TAG, "Holding Telecom call $callId")
                entry.call.hold()
                true
            }
            TelecomCallState.HOLDING -> {
                Log.i(TAG, "Resuming held Telecom call $callId")
                entry.call.unhold()
                true
            }
            else -> false
        }
    }

    fun swapCalls(): Boolean {
        val held = _heldCall.value ?: return false
        val entry = findById(held.callId) ?: return false
        if (!tryAcquireActionLock(entry)) return false
        Log.i(TAG, "Swapping calls by unholding ${held.callId}")
        entry.call.unhold()
        return true
    }

    fun mergeCalls(callId: String): Boolean {
        val entry = findById(callId) ?: return false
        val call = entry.call
        if (!tryAcquireActionLock(entry)) return false
        val conferenceable = call.conferenceableCalls.firstOrNull()
        if (conferenceable != null) {
            Log.i(TAG, "Merging Telecom call $callId with conferenceable call")
            call.conference(conferenceable)
            return true
        }
        val caps = call.details?.callCapabilities ?: 0
        if ((caps and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0) {
            Log.i(TAG, "Calling mergeConference on $callId")
            call.mergeConference()
            return true
        }
        return false
    }

    fun playDtmfDigit(callId: String, digit: Char) {
        val entry = findById(callId) ?: return
        _dtmfDigits.value = (_dtmfDigits.value + digit).takeLast(24)
        runCatching {
            entry.call.playDtmfTone(digit)
            repoScope.launch {
                delay(180L)
                runCatching { entry.call.stopDtmfTone() }
            }
        }
    }

    fun answerCall(callId: String): Boolean {
        val entry = findById(callId) ?: return false
        val state = TelecomCallMapper.mapState(TelecomCallMapper.readPlatformState(entry.call))
        if (state != TelecomCallState.RINGING) {
            Log.w(TAG, "Ignoring answerCall($callId): state=$state")
            return false
        }
        if (!tryAcquireActionLock(entry)) return false
        Log.i(TAG, "Answering incoming Telecom call $callId")
        entry.call.answer(VideoProfile.STATE_AUDIO_ONLY)
        publishSnapshot()
        return true
    }

    fun rejectCall(callId: String, rejectWithMessage: Boolean = false, textMessage: String? = null): Boolean {
        val entry = findById(callId) ?: return false
        val state = TelecomCallMapper.mapState(TelecomCallMapper.readPlatformState(entry.call))
        if (state != TelecomCallState.RINGING) {
            Log.w(TAG, "Ignoring rejectCall($callId): state=$state")
            return false
        }
        if (!tryAcquireActionLock(entry)) return false
        Log.i(TAG, "Rejecting incoming Telecom call $callId")
        entry.call.reject(rejectWithMessage, textMessage)
        publishSnapshot()
        return true
    }

    fun disconnectCall(callId: String): Boolean {
        val entry = findById(callId) ?: return false
        val state = TelecomCallMapper.mapState(TelecomCallMapper.readPlatformState(entry.call))
        if (state == TelecomCallState.DISCONNECTED || state == TelecomCallState.DISCONNECTING) {
            return false
        }
        if (!tryAcquireActionLock(entry)) return false
        if (state == TelecomCallState.RINGING) {
            Log.i(TAG, "Disconnecting ringing call $callId via reject")
            entry.call.reject(false, null)
        } else {
            Log.i(TAG, "Disconnecting Telecom call $callId")
            entry.call.disconnect()
        }
        publishSnapshot()
        return true
    }

    fun answerPrimaryRingingCall(): Boolean {
        val ringing = _ringingCall.value ?: return false
        return answerCall(ringing.callId)
    }

    fun rejectPrimaryRingingCall(): Boolean {
        val ringing = _ringingCall.value ?: return false
        return rejectCall(ringing.callId)
    }

    fun disconnectPrimaryCall(): Boolean {
        val target = _primaryCall.value ?: _ringingCall.value ?: return false
        return disconnectCall(target.callId)
    }

    private fun refreshContactInfoAsync(call: Call) {
        val number = TelecomCallMapper.extractPhoneNumber(call)
        val details = call.details
        val presentation = details?.handlePresentation ?: TelecomManager.PRESENTATION_UNKNOWN
        val verificationStatus = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            details?.callerNumberVerificationStatus
        } else {
            null
        }
        val isIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            details?.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            TelecomCallMapper.mapState(TelecomCallMapper.readPlatformState(call)) == TelecomCallState.RINGING
        }
        repoScope.launch {
            val contact = if (number.isNotBlank()) callerLookupHelper.lookupByNumber(number) else CallerContactInfo()
            val verdict = if (isIncoming || number.isNotBlank()) {
                callerRiskEvaluator.evaluateIncomingCall(
                    rawNumber = number,
                    verificationStatus = verificationStatus,
                    isSavedContact = contact.isSavedContact,
                    presentation = presentation
                )
            } else {
                CallerRiskVerdict()
            }
            val entry = trackedCalls[call] ?: return@launch
            if (entry.contactInfo != contact || entry.riskVerdict != verdict) {
                entry.contactInfo = contact
                entry.riskVerdict = verdict
                publishSnapshot()
            }
        }
    }

    private fun findById(callId: String): TrackedCall? {
        return trackedCalls.values.firstOrNull { it.id == callId }
    }

    private fun tryAcquireActionLock(entry: TrackedCall): Boolean {
        val now = System.currentTimeMillis()
        if (now - entry.lastActionMillis < ACTION_DEBOUNCE_MS) {
            Log.d(TAG, "Debounced duplicate tap for ${entry.id}")
            return false
        }
        entry.lastActionMillis = now
        return true
    }

    private fun publishSnapshot() {
        val models = trackedCalls.values
            .map { toUiModel(it) }
            .sortedWith(
                compareBy<TelecomCallUiModel> { statePriority(it.state) }
                    .thenBy { it.callId }
            )
        _calls.value = models
        _ringingCall.value = models.firstOrNull { it.state == TelecomCallState.RINGING }
        _primaryCall.value = models.firstOrNull {
            it.state == TelecomCallState.ACTIVE ||
                it.state == TelecomCallState.CONNECTING ||
                it.state == TelecomCallState.DIALING
        } ?: models.firstOrNull { !it.state.isTerminal } ?: models.firstOrNull()
        _heldCall.value = models.firstOrNull { it.state == TelecomCallState.HOLDING }
        if (models.none { !it.state.isTerminal }) {
            _dtmfDigits.value = ""
        }
    }

    private fun toUiModel(entry: TrackedCall): TelecomCallUiModel {
        val call = entry.call
        val details = call.details
        val platformState = TelecomCallMapper.readPlatformState(call)
        val state = TelecomCallMapper.mapState(platformState)
        val rawNumber = TelecomCallMapper.extractPhoneNumber(call)
        val presentation = details?.handlePresentation ?: TelecomManager.PRESENTATION_UNKNOWN
        val telecomContactName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            details?.contactDisplayName?.takeIf { it.isNotBlank() }
        } else {
            null
        }
        val callerDisplayName = details?.callerDisplayName?.takeIf { it.isNotBlank() }
        val resolvedName = entry.contactInfo.displayName ?: telecomContactName ?: callerDisplayName
        val directionIncoming = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            details?.callDirection == Call.Details.DIRECTION_INCOMING
        } else {
            state == TelecomCallState.RINGING
        }
        val isVoip = details?.hasProperty(Call.Details.PROPERTY_VOIP_AUDIO_MODE) == true
        val capabilities = details?.callCapabilities ?: 0
        val canHold = (capabilities and (Call.Details.CAPABILITY_HOLD or Call.Details.CAPABILITY_SUPPORT_HOLD)) != 0
        val canMerge = call.conferenceableCalls.isNotEmpty() ||
            ((capabilities and Call.Details.CAPABILITY_MERGE_CONFERENCE) != 0)
        val isConference = details?.hasProperty(Call.Details.PROPERTY_CONFERENCE) == true
        val inFlight = (System.currentTimeMillis() - entry.lastActionMillis) < ACTION_DEBOUNCE_MS

        return TelecomCallUiModel(
            callId = entry.id,
            phoneNumber = rawNumber,
            presentationLabel = TelecomCallMapper.presentationLabel(presentation, rawNumber),
            contactName = resolvedName,
            contactPhotoUri = entry.contactInfo.photoUri,
            isSavedContact = entry.contactInfo.isSavedContact,
            state = state,
            directionIncoming = directionIncoming,
            connectTimeMillis = details?.connectTimeMillis ?: 0L,
            isVoipAudioMode = isVoip,
            canHold = canHold,
            canMergeConference = canMerge,
            isConference = isConference,
            disconnectReason = details?.disconnectCause?.label?.toString()?.takeIf { it.isNotBlank() },
            actionInProgress = inFlight,
            spamRiskLevel = entry.riskVerdict.riskLevel,
            spamReason = entry.riskVerdict.reason,
            isVerifiedCallerId = entry.riskVerdict.isVerifiedCallerId
        )
    }

    private fun statePriority(state: TelecomCallState): Int {
        return when (state) {
            TelecomCallState.RINGING -> 0
            TelecomCallState.ACTIVE -> 1
            TelecomCallState.CONNECTING -> 2
            TelecomCallState.SELECT_PHONE_ACCOUNT -> 3
            TelecomCallState.DIALING -> 4
            TelecomCallState.HOLDING -> 5
            TelecomCallState.DISCONNECTING -> 6
            TelecomCallState.DISCONNECTED -> 7
            TelecomCallState.NEW -> 8
            TelecomCallState.UNKNOWN -> 9
        }
    }

    companion object {
        private const val TAG = "TelecomCallRepository"
        private const val ACTION_DEBOUNCE_MS = 600L
    }
}
