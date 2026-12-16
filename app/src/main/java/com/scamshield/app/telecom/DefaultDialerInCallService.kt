package com.scamshield.app.telecom

import android.content.Intent
import android.os.IBinder
import android.telecom.Call
import android.telecom.InCallService
import android.util.Log
import com.scamshield.app.ui.incall.InCallActivity
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Android Telecom InCallService for CallRakshak Default Phone app integration.
 *
 * Bridges system Telecom Call objects into the singleton TelecomCallRepository,
 * synchronizes CallStyle notifications, and brings up InCallActivity for incoming
 * and ongoing cellular calls.
 */
@AndroidEntryPoint
class DefaultDialerInCallService : InCallService() {

    @Inject
    lateinit var telecomCallRepository: TelecomCallRepository

    @Inject
    lateinit var telecomNotificationManager: TelecomNotificationManager

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var notificationSyncJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        Log.i(TAG, "DefaultDialerInCallService created")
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

        if (model.state == TelecomCallState.RINGING || model.state == TelecomCallState.DIALING || model.state == TelecomCallState.CONNECTING) {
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

    override fun onDestroy() {
        notificationSyncJob?.cancel()
        telecomNotificationManager.cancelAll()
        telecomCallRepository.clearAll()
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

    companion object {
        private const val TAG = "DefaultDialerInCall"
    }
}
