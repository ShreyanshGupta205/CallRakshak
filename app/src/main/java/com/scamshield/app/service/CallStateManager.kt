package com.scamshield.app.service

import android.Manifest
import android.content.ContentResolver
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages call state tracking and contact lookup.
 *
 * Call State Machine (from Layer 2 spec):
 * IDLE -> RINGING (incoming) -> ACTIVE -> MONITORING -> ENDED -> CLEANUP -> IDLE
 * IDLE -> DIALING (outgoing) -> ACTIVE -> MONITORING -> ENDED -> CLEANUP -> IDLE
 *
 * Provides:
 * - Call state tracking
 * - Known contact detection (to skip trusted callers)
 * - Call duration tracking
 * - Phone number management
 */
@Singleton
class CallStateManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _callState = MutableStateFlow(CallState.IDLE)
    val callState: StateFlow<CallState> = _callState.asStateFlow()

    private val _currentCall = MutableStateFlow<CallInfo?>(null)
    val currentCall: StateFlow<CallInfo?> = _currentCall.asStateFlow()

    private var callStartTime: Long = 0

    /**
     * Handle phone state change from TelephonyManager.
     */
    fun onPhoneStateChanged(state: Int, phoneNumber: String?) {
        Log.d(TAG, "Phone state changed: ${getStateName(state)}, number: ${maskNumber(phoneNumber)}")

        when (state) {
            TelephonyManager.CALL_STATE_RINGING -> {
                handleIncomingCall(phoneNumber)
            }
            TelephonyManager.CALL_STATE_OFFHOOK -> {
                handleCallActive(phoneNumber)
            }
            TelephonyManager.CALL_STATE_IDLE -> {
                handleCallEnded()
            }
        }
    }

    /**
     * Check if the phone number belongs to a known contact.
     */
    fun isKnownContact(phoneNumber: String?): Boolean {
        if (phoneNumber.isNullOrBlank()) return false

        if (!hasContactsPermission()) {
            Log.w(TAG, "READ_CONTACTS permission not granted, treating as unknown")
            return false
        }

        return try {
            lookupContact(phoneNumber) != null
        } catch (e: Exception) {
            Log.e(TAG, "Error looking up contact", e)
            false
        }
    }

    /**
     * Get contact name for phone number if available.
     */
    fun getContactName(phoneNumber: String?): String? {
        if (phoneNumber.isNullOrBlank()) return null
        if (!hasContactsPermission()) return null

        return try {
            lookupContact(phoneNumber)
        } catch (e: Exception) {
            Log.e(TAG, "Error getting contact name", e)
            null
        }
    }

    /**
     * Get current call duration in seconds.
     */
    fun getCallDurationSeconds(): Int {
        return if (callStartTime > 0) {
            ((System.currentTimeMillis() - callStartTime) / 1000).toInt()
        } else {
            0
        }
    }

    /**
     * Check if monitoring should be skipped for current call.
     * Returns true if caller is a known/trusted contact and user
     * has enabled skipping trusted contacts.
     */
    fun shouldSkipMonitoring(skipTrustedContacts: Boolean): Boolean {
        val call = _currentCall.value ?: return false
        return skipTrustedContacts && call.isKnownContact
    }

    /**
     * Reset state after call cleanup.
     */
    fun reset() {
        _callState.value = CallState.IDLE
        _currentCall.value = null
        callStartTime = 0
    }

    private fun handleIncomingCall(phoneNumber: String?) {
        val isKnown = isKnownContact(phoneNumber)
        val contactName = if (isKnown) getContactName(phoneNumber) else null

        _currentCall.value = CallInfo(
            phoneNumber = phoneNumber,
            isIncoming = true,
            isKnownContact = isKnown,
            contactName = contactName,
            startTime = System.currentTimeMillis()
        )
        _callState.value = CallState.RINGING

        Log.i(TAG, "Incoming call from ${if (isKnown) "known contact: $contactName" else "unknown number"}")
    }

    private fun handleCallActive(phoneNumber: String?) {
        // If we don't have call info yet (outgoing call), create it
        if (_currentCall.value == null) {
            val isKnown = isKnownContact(phoneNumber)
            val contactName = if (isKnown) getContactName(phoneNumber) else null

            _currentCall.value = CallInfo(
                phoneNumber = phoneNumber,
                isIncoming = false,
                isKnownContact = isKnown,
                contactName = contactName,
                startTime = System.currentTimeMillis()
            )
        }

        callStartTime = System.currentTimeMillis()
        _callState.value = CallState.ACTIVE

        Log.i(TAG, "Call now active")
    }

    private fun handleCallEnded() {
        val duration = getCallDurationSeconds()

        _currentCall.value = _currentCall.value?.copy(
            endTime = System.currentTimeMillis(),
            durationSeconds = duration
        )
        _callState.value = CallState.ENDED

        Log.i(TAG, "Call ended after $duration seconds")
    }

    private fun hasContactsPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_CONTACTS
        ) == PackageManager.PERMISSION_GRANTED
    }

    private fun lookupContact(phoneNumber: String): String? {
        val uri = ContactsContract.PhoneLookup.CONTENT_FILTER_URI
            .buildUpon()
            .appendPath(phoneNumber)
            .build()

        val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)

        context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIndex = cursor.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                if (nameIndex >= 0) {
                    return cursor.getString(nameIndex)
                }
            }
        }
        return null
    }

    private fun getStateName(state: Int): String = when (state) {
        TelephonyManager.CALL_STATE_IDLE -> "IDLE"
        TelephonyManager.CALL_STATE_RINGING -> "RINGING"
        TelephonyManager.CALL_STATE_OFFHOOK -> "OFFHOOK"
        else -> "UNKNOWN($state)"
    }

    private fun maskNumber(phoneNumber: String?): String {
        return phoneNumber?.let { number ->
            if (number.length >= 4) "***${number.takeLast(4)}" else "***"
        } ?: "null"
    }

    companion object {
        private const val TAG = "CallStateManager"
    }
}

/**
 * Current call state.
 */
enum class CallState {
    IDLE,       // No active call
    RINGING,    // Incoming call ringing
    DIALING,    // Outgoing call dialing
    ACTIVE,     // Call in progress
    MONITORING, // Actively monitoring for scams
    ANALYZING,  // Threat detected, analyzing
    ALERTING,   // Showing scam alert
    ENDED,      // Call ended, cleanup pending
    CLEANUP     // Cleaning up resources
}

/**
 * Information about the current call.
 */
data class CallInfo(
    val phoneNumber: String?,
    val isIncoming: Boolean,
    val isKnownContact: Boolean,
    val contactName: String? = null,
    val startTime: Long = 0,
    val endTime: Long = 0,
    val durationSeconds: Int = 0
)
