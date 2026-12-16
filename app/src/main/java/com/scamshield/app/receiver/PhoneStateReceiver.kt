package com.scamshield.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.telephony.TelephonyManager
import android.util.Log
import com.scamshield.app.service.CallMonitorService
import com.scamshield.app.service.CallStateManager
import com.scamshield.app.telecom.DefaultDialerRoleManager
import com.scamshield.app.telecom.TelecomCallRepository
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Broadcast receiver to detect incoming and outgoing phone calls.
 *
 * Receives PHONE_STATE broadcasts and coordinates with CallMonitorService
 * to start/stop audio capture based on call state.
 *
 * Call Flow:
 * 1. RINGING - Incoming call detected, prepare for capture
 * 2. OFFHOOK - Call answered, start monitoring
 * 3. IDLE - Call ended, stop monitoring and cleanup
 */
@AndroidEntryPoint
class PhoneStateReceiver : BroadcastReceiver() {

    @Inject
    lateinit var callStateManager: CallStateManager

    @Inject
    lateinit var defaultDialerRoleManager: DefaultDialerRoleManager

    @Inject
    lateinit var telecomCallRepository: TelecomCallRepository

    private var lastState = TelephonyManager.CALL_STATE_IDLE
    private var lastPhoneNumber: String? = null

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) {
            return
        }

        val stateString = intent.getStringExtra(TelephonyManager.EXTRA_STATE)
        val phoneNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        // Store phone number when available (RINGING provides it)
        if (!phoneNumber.isNullOrBlank()) {
            lastPhoneNumber = phoneNumber
        }

        val state = when (stateString) {
            TelephonyManager.EXTRA_STATE_RINGING -> TelephonyManager.CALL_STATE_RINGING
            TelephonyManager.EXTRA_STATE_OFFHOOK -> TelephonyManager.CALL_STATE_OFFHOOK
            TelephonyManager.EXTRA_STATE_IDLE -> TelephonyManager.CALL_STATE_IDLE
            else -> return
        }

        Log.d(TAG, "Phone state changed: $stateString, number: ${maskNumber(lastPhoneNumber)}")

        // Avoid duplicate processing
        if (state == lastState) {
            return
        }

        onCallStateChanged(context, state, lastPhoneNumber)
        lastState = state
    }

    private fun onCallStateChanged(context: Context, state: Int, phoneNumber: String?) {
        // Update call state manager
        try {
            callStateManager.onPhoneStateChanged(state, phoneNumber)
        } catch (e: UninitializedPropertyAccessException) {
            // Hilt may not have injected yet if receiver was created by system
            Log.w(TAG, "CallStateManager not yet injected")
        }

        val isTelecomManaged = try {
            defaultDialerRoleManager.refreshStatus().isDefaultDialer || telecomCallRepository.hasCalls()
        } catch (_: UninitializedPropertyAccessException) {
            false
        }

        if (isTelecomManaged) {
            Log.d(TAG, "Telecom InCallService active; skipping legacy CallMonitorService capture on cellular call")
            if (state == TelephonyManager.CALL_STATE_IDLE) {
                lastPhoneNumber = null
            }
            return
        }

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                handleIncomingCall(context, phoneNumber)
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                handleCallActive(context, phoneNumber)
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                handleCallEnded(context)
            }
        }
    }

    private fun handleIncomingCall(context: Context, phoneNumber: String?) {
        Log.i(TAG, "Incoming call detected from ${maskNumber(phoneNumber)}")

        // Ensure service is running
        CallMonitorService.start(context)
    }

    private fun handleCallActive(context: Context, phoneNumber: String?) {
        Log.i(TAG, "Call now active with ${maskNumber(phoneNumber)}")

        // Ensure service is running and start monitoring
        CallMonitorService.start(context)
        CallMonitorService.startMonitoring(context, phoneNumber ?: lastPhoneNumber)
    }

    private fun handleCallEnded(context: Context) {
        Log.i(TAG, "Call ended")

        // Stop monitoring (this also clears audio buffer)
        CallMonitorService.stopMonitoring(context)

        // Clear stored phone number
        lastPhoneNumber = null
    }

    private fun maskNumber(phoneNumber: String?): String {
        return phoneNumber?.let { number ->
            if (number.length >= 4) "***${number.takeLast(4)}" else "***"
        } ?: "unknown"
    }

    companion object {
        private const val TAG = "PhoneStateReceiver"
    }
}
