package com.scamshield.app.telecom

import android.os.Build
import android.telecom.Call
import android.telecom.TelecomManager
import com.scamshield.app.model.ThreatLevel

/**
 * Lifecycle states mapped from Android Telecom `Call.STATE_*`.
 */
enum class TelecomCallState(val label: String) {
    NEW("Initializing"),
    DIALING("Dialing"),
    RINGING("Incoming Call"),
    HOLDING("On Hold"),
    ACTIVE("Connected"),
    DISCONNECTED("Call Ended"),
    CONNECTING("Connecting"),
    SELECT_PHONE_ACCOUNT("Choose SIM"),
    DISCONNECTING("Ending Call"),
    UNKNOWN("Call");

    val isTerminal: Boolean
        get() = this == DISCONNECTED
}

/**
 * Contact lookup metadata resolved locally from ContactsContract (never uploaded).
 */
data class CallerContactInfo(
    val displayName: String? = null,
    val photoUri: String? = null,
    val isSavedContact: Boolean = false
)

/**
 * Normalized Telecom audio output route types spanning Android 8–13 CallAudioState
 * and Android 14+ CallEndpoint APIs.
 */
enum class TelecomAudioEndpointType(val label: String) {
    EARPIECE("Phone Earpiece"),
    SPEAKER("Speaker"),
    BLUETOOTH("Bluetooth"),
    WIRED_HEADSET("Wired Headset"),
    STREAMING("Streaming"),
    UNKNOWN("Audio")
}

data class TelecomAudioEndpoint(
    val id: String,
    val name: String,
    val type: TelecomAudioEndpointType
)

data class TelecomAudioState(
    val isMuted: Boolean = false,
    val activeEndpoint: TelecomAudioEndpoint? = null,
    val availableEndpoints: List<TelecomAudioEndpoint> = emptyList()
)

/**
 * Immutable UI representation of a system Telecom call managed by DefaultDialerInCallService.
 */
data class TelecomCallUiModel(
    val callId: String,
    val phoneNumber: String = "",
    val presentationLabel: String = "Unknown Caller",
    val contactName: String? = null,
    val contactPhotoUri: String? = null,
    val isSavedContact: Boolean = false,
    val state: TelecomCallState = TelecomCallState.UNKNOWN,
    val directionIncoming: Boolean = false,
    val connectTimeMillis: Long = 0L,
    val isVoipAudioMode: Boolean = false,
    val canHold: Boolean = false,
    val canMergeConference: Boolean = false,
    val isConference: Boolean = false,
    val disconnectReason: String? = null,
    val actionInProgress: Boolean = false,
    val spamRiskLevel: ThreatLevel? = null,
    val spamReason: String? = null,
    val isVerifiedCallerId: Boolean = false
) {
    fun primaryTitle(): String {
        return when {
            !contactName.isNullOrBlank() -> contactName
            phoneNumber.isNotBlank() -> phoneNumber
            else -> presentationLabel
        }
    }

    fun secondarySubtitle(): String {
        return when {
            !contactName.isNullOrBlank() && phoneNumber.isNotBlank() -> phoneNumber
            !isSavedContact && phoneNumber.isNotBlank() -> "Unsaved number • ${state.label}"
            else -> state.label
        }
    }
}

object TelecomCallMapper {

    fun mapState(platformState: Int): TelecomCallState {
        return when (platformState) {
            Call.STATE_NEW -> TelecomCallState.NEW
            Call.STATE_DIALING -> TelecomCallState.DIALING
            Call.STATE_RINGING -> TelecomCallState.RINGING
            Call.STATE_HOLDING -> TelecomCallState.HOLDING
            Call.STATE_ACTIVE -> TelecomCallState.ACTIVE
            Call.STATE_DISCONNECTED -> TelecomCallState.DISCONNECTED
            Call.STATE_CONNECTING -> TelecomCallState.CONNECTING
            Call.STATE_SELECT_PHONE_ACCOUNT -> TelecomCallState.SELECT_PHONE_ACCOUNT
            Call.STATE_DISCONNECTING -> TelecomCallState.DISCONNECTING
            else -> TelecomCallState.UNKNOWN
        }
    }

    fun readPlatformState(call: Call): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            call.details.state
        } else {
            @Suppress("DEPRECATION")
            call.state
        }
    }

    fun extractPhoneNumber(call: Call): String {
        val handle = call.details?.handle ?: return ""
        return if (handle.scheme.equals("tel", ignoreCase = true)) {
            handle.schemeSpecificPart.orEmpty()
        } else {
            handle.schemeSpecificPart.orEmpty().ifBlank { handle.toString() }
        }
    }

    fun presentationLabel(presentation: Int, number: String): String {
        if (number.isNotBlank() && presentation == TelecomManager.PRESENTATION_ALLOWED) {
            return number
        }
        return when (presentation) {
            TelecomManager.PRESENTATION_RESTRICTED -> "Private Number"
            TelecomManager.PRESENTATION_PAYPHONE -> "Payphone"
            TelecomManager.PRESENTATION_UNKNOWN -> "Unknown Caller"
            else -> if (number.isNotBlank()) number else "Unknown Caller"
        }
    }
}
