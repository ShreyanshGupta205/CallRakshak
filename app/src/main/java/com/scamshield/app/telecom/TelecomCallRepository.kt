package com.scamshield.app.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.TelecomManager
import android.telecom.VideoProfile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Service-backed source of truth for active system Android Telecom calls.
 * Survives Activity recreation cleanly because state lives in a Singleton updated by
 * DefaultDialerInCallService and Call.Callback listeners.
 */
@Singleton
class TelecomCallRepository @Inject constructor(
    private val callerLookupHelper: CallerLookupHelper
) {
    private data class TrackedCall(
        val id: String,
        val call: Call,
        val callback: Call.Callback,
        var contactInfo: CallerContactInfo = CallerContactInfo(),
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
        publishSnapshot()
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
        if (number.isBlank()) return
        repoScope.launch {
            val contact = callerLookupHelper.lookupByNumber(number)
            val entry = trackedCalls[call] ?: return@launch
            if (entry.contactInfo != contact) {
                entry.contactInfo = contact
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
        _primaryCall.value = models.firstOrNull { !it.state.isTerminal } ?: models.firstOrNull()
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
            disconnectReason = details?.disconnectCause?.label?.toString()?.takeIf { it.isNotBlank() },
            actionInProgress = inFlight
        )
    }

    private fun statePriority(state: TelecomCallState): Int {
        return when (state) {
            TelecomCallState.RINGING -> 0
            TelecomCallState.ACTIVE -> 1
            TelecomCallState.CONNECTING -> 2
            TelecomCallState.DIALING -> 3
            TelecomCallState.HOLDING -> 4
            TelecomCallState.DISCONNECTING -> 5
            TelecomCallState.DISCONNECTED -> 6
            TelecomCallState.NEW -> 7
            TelecomCallState.UNKNOWN -> 8
        }
    }

    companion object {
        private const val TAG = "TelecomCallRepository"
        private const val ACTION_DEBOUNCE_MS = 600L
    }
}
