package com.scamshield.app.telecom

import android.content.Intent
import android.os.Build
import android.os.IBinder
import android.telecom.Call
import android.telecom.InCallService
import android.util.Log

/**
 * Android Telecom InCallService for CallRakshak Default Phone app integration.
 *
 * Phase 20 registers the compliant InCallService binding and lifecycle hooks required
 * for Android RoleManager.ROLE_DIALER eligibility. Full incoming/ongoing SIM call UI
 * and Call.Callback state tracking will be wired here in Phase 21 and Phase 23.
 */
class DefaultDialerInCallService : InCallService() {

    override fun onBind(intent: Intent?): IBinder? {
        Log.d(TAG, "onBind action=${intent?.action}")
        return super.onBind(intent)
    }

    override fun onCallAdded(call: Call) {
        super.onCallAdded(call)
        Log.i(TAG, "onCallAdded state=${readCallState(call)}")
    }

    override fun onCallRemoved(call: Call) {
        super.onCallRemoved(call)
        Log.i(TAG, "onCallRemoved state=${readCallState(call)}")
    }

    override fun onBringToForeground(showDialpad: Boolean) {
        super.onBringToForeground(showDialpad)
        Log.d(TAG, "onBringToForeground showDialpad=$showDialpad")
    }

    private fun readCallState(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }

    companion object {
        private const val TAG = "DefaultDialerInCall"
    }
}
