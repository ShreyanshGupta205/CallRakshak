package com.scamshield.app.telecom

import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.os.OutcomeReceiver
import android.telecom.Call
import android.telecom.CallAudioState
import android.telecom.CallEndpoint
import android.telecom.CallEndpointException
import android.telecom.InCallService
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.core.content.ContextCompat
import com.scamshield.app.ui.incall.InCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject

/**
 * Android Telecom InCallService for CallRakshak Default Phone app integration.
 *
 * Bridges system Telecom Call objects and audio endpoint state (both Android 14+
 * CallEndpoint APIs and Android 8–13 CallAudioState compatibility APIs) into the
 * singleton TelecomCallRepository, keeping Notifications and InCallActivity in sync.
 */
@AndroidEntryPoint
class DefaultDialerInCallService : InCallService(), TelecomAudioControlDelegate {

    @Inject
    lateinit var telecomCallRepository: TelecomCallRepository

    @Inject
    lateinit var telecomNotificationManager: TelecomNotificationManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notificationSyncJob: Job? = null
    private val endpointObjects = ConcurrentHashMap<String, CallEndpoint>()

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "DefaultDialerInCallService created")
        telecomCallRepository.attachAudioDelegate(this)
        startNotificationSync()
    }

    override fun onBind(intent: Intent?): IBinder? {
        Log.d(TAG, "onBind action=${intent?.action}")
        return super.onBind(intent)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        val model = telecomCallRepository.onCallAdded(call)
        Log.i(TAG, "onCallAdded id=${model.callId} state=${model.state}")
        telecomNotificationManager.syncNotification(telecomCallRepository.calls.value)

        if (
            model.state == TelecomCallState.RINGING ||
            model.state == TelecomCallState.DIALING ||
            model.state == TelecomCallState.CONNECTING ||
            model.state == TelecomCallState.SELECT_PHONE_ACCOUNT
        ) {
            launchInCallUi()
        }
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        telecomCallRepository.onCallRemoved(call)
        val remaining = telecomCallRepository.calls.value
        Log.i(TAG, "onCallRemoved remaining=${remaining.size}")
        telecomNotificationManager.syncNotification(remaining)
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        super.onBringToForeground(showDialpad)
        Log.d(TAG, "onBringToForeground showDialpad=$showDialpad")
        launchInCallUi()
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onCallEndpointChanged(callEndpoint: CallEndpoint) {
        super.onCallEndpointChanged(callEndpoint)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        val mapped = toDomainEndpoint(callEndpoint)
        endpointObjects[mapped.id] = callEndpoint
        telecomCallRepository.updateActiveEndpoint(mapped)
        Log.d(TAG, "onCallEndpointChanged -> ${mapped.name} (${mapped.type})")
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    override fun onAvailableCallEndpointsChanged(availableEndpoints: List<CallEndpoint>) {
        super.onAvailableCallEndpointsChanged(availableEndpoints)
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return
        endpointObjects.clear()
        val mapped = availableEndpoints.map { endpoint ->
            toDomainEndpoint(endpoint).also { endpointObjects[it.id] = endpoint }
        }
        telecomCallRepository.updateAvailableEndpoints(mapped)
        Log.d(TAG, "onAvailableCallEndpointsChanged count=${mapped.size}")
    }

    override fun onMuteStateChanged(isMuted: Boolean) {
        super.onMuteStateChanged(isMuted)
        telecomCallRepository.updateMuteOnly(isMuted)
        Log.d(TAG, "onMuteStateChanged muted=$isMuted")
    }

    @Deprecated("Deprecated in Java")
    override fun onCallAudioStateChanged(audioState: CallAudioState?) {
        @Suppress("DEPRECATION")
        super.onCallAudioStateChanged(audioState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE || audioState == null) {
            return
        }
        val available = buildLegacyEndpoints(audioState)
        val activeId = routeToId(audioState.route)
        val active = available.firstOrNull { it.id == activeId } ?: available.firstOrNull()
        telecomCallRepository.updateAudioState(
            isMuted = audioState.isMuted,
            activeEndpoint = active,
            availableEndpoints = available
        )
    }

    override fun applyMuted(muted: Boolean) {
        runCatching {
            this@DefaultDialerInCallService.setMuted(muted)
            telecomCallRepository.updateMuteOnly(muted)
        }.onFailure { err ->
            Log.e(TAG, "setMuted($muted) failed: ${err.message}")
        }
    }

    override fun selectAudioEndpoint(endpointId: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val target = endpointObjects[endpointId]
            if (target != null) {
                requestCallEndpointChange(
                    target,
                    ContextCompat.getMainExecutor(this),
                    object : OutcomeReceiver<Void, CallEndpointException> {
                        override fun onResult(result: Void?) {
                            Log.i(TAG, "CallEndpoint switched to ${target.endpointName}")
                        }

                        override fun onError(error: CallEndpointException) {
                            Log.w(TAG, "CallEndpoint switch rejected: ${error.message}")
                        }
                    }
                )
                return
            }
        }
        val legacyRoute = idToRoute(endpointId)
        if (legacyRoute != null) {
            @Suppress("DEPRECATION")
            setAudioRoute(legacyRoute)
        }
    }

    override fun onDestroy() {
        telecomCallRepository.attachAudioDelegate(null)
        notificationSyncJob?.cancel()
        telecomNotificationManager.cancelAll()
        telecomCallRepository.clearAll()
        endpointObjects.clear()
        serviceScope.cancel()
        super.onDestroy()
        Log.i(TAG, "DefaultDialerInCallService destroyed")
    }

    private fun startNotificationSync() {
        notificationSyncJob?.cancel()
        notificationSyncJob = serviceScope.launch {
            telecomCallRepository.calls.collect { currentCalls ->
                telecomNotificationManager.syncNotification(currentCalls)
            }
        }
    }

    private fun launchInCallUi() {
        runCatching {
            startActivity(InCallActivity.createLaunchIntent(this))
        }.onFailure { err ->
            Log.w(TAG, "Direct InCallActivity launch deferred to notification: ${err.message}")
        }
    }

    @RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
    private fun toDomainEndpoint(endpoint: CallEndpoint): TelecomAudioEndpoint {
        val type = when (endpoint.endpointType) {
            CallEndpoint.TYPE_EARPIECE -> TelecomAudioEndpointType.EARPIECE
            CallEndpoint.TYPE_SPEAKER -> TelecomAudioEndpointType.SPEAKER
            CallEndpoint.TYPE_BLUETOOTH -> TelecomAudioEndpointType.BLUETOOTH
            CallEndpoint.TYPE_WIRED_HEADSET -> TelecomAudioEndpointType.WIRED_HEADSET
            CallEndpoint.TYPE_STREAMING -> TelecomAudioEndpointType.STREAMING
            else -> TelecomAudioEndpointType.UNKNOWN
        }
        val name = endpoint.endpointName.toString().ifBlank { type.label }
        return TelecomAudioEndpoint(
            id = endpoint.identifier.toString(),
            name = name,
            type = type
        )
    }

    private fun buildLegacyEndpoints(audioState: CallAudioState): List<TelecomAudioEndpoint> {
        val mask = audioState.supportedRouteMask
        val list = mutableListOf<TelecomAudioEndpoint>()
        if ((mask and CallAudioState.ROUTE_EARPIECE) != 0) {
            list += TelecomAudioEndpoint(routeToId(CallAudioState.ROUTE_EARPIECE), "Phone Earpiece", TelecomAudioEndpointType.EARPIECE)
        }
        if ((mask and CallAudioState.ROUTE_WIRED_HEADSET) != 0) {
            list += TelecomAudioEndpoint(routeToId(CallAudioState.ROUTE_WIRED_HEADSET), "Wired Headset", TelecomAudioEndpointType.WIRED_HEADSET)
        }
        if ((mask and CallAudioState.ROUTE_BLUETOOTH) != 0) {
            val btName = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                audioState.activeBluetoothDevice?.name ?: "Bluetooth"
            } else {
                "Bluetooth"
            }
            list += TelecomAudioEndpoint(routeToId(CallAudioState.ROUTE_BLUETOOTH), btName, TelecomAudioEndpointType.BLUETOOTH)
        }
        if ((mask and CallAudioState.ROUTE_SPEAKER) != 0) {
            list += TelecomAudioEndpoint(routeToId(CallAudioState.ROUTE_SPEAKER), "Speaker", TelecomAudioEndpointType.SPEAKER)
        }
        return list
    }

    private fun routeToId(route: Int): String = "legacy_route_$route"

    private fun idToRoute(id: String): Int? = id.removePrefix("legacy_route_").toIntOrNull()

    companion object {
        private const val TAG = "DefaultDialerInCall"
    }
}
