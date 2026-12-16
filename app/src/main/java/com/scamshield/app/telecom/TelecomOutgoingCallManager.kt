package com.scamshield.app.telecom

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.telecom.PhoneAccountHandle
import android.telecom.TelecomManager
import android.telephony.PhoneNumberUtils
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Available SIM / calling account registered with Android Telecom.
 */
data class SimPhoneAccountOption(
    val id: String,
    val label: String,
    val handle: PhoneAccountHandle
)

sealed interface OutgoingCallResult {
    data class Placed(val number: String) : OutgoingCallResult
    data object PermissionRequired : OutgoingCallResult
    data class EmergencyHandoff(val intent: Intent?, val message: String) : OutgoingCallResult
    data class Failure(val reason: String) : OutgoingCallResult
}

/**
 * Places outgoing SIM calls via Android TelecomManager, enumerates PhoneAccounts
 * for multi-SIM selection, checks Airplane Mode / permissions, and delegates
 * emergency numbers safely to Android's platform emergency handling.
 */
@Singleton
class TelecomOutgoingCallManager @Inject constructor(
    @ApplicationContext private val context: Context
) {

    fun hasCallPhonePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun isAirplaneModeEnabled(): Boolean {
        return runCatching {
            Settings.Global.getInt(context.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0
        }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun loadCallCapablePhoneAccounts(): List<SimPhoneAccountOption> {
        val telecomManager = context.getSystemService<TelecomManager>() ?: return emptyList()
        if (!hasPhoneStatePermission()) return emptyList()

        return runCatching {
            telecomManager.callCapablePhoneAccounts.mapIndexed { index, handle ->
                val account = runCatching { telecomManager.getPhoneAccount(handle) }.getOrNull()
                val label = account?.label?.toString()?.takeIf { it.isNotBlank() }
                    ?: "SIM ${index + 1}"
                SimPhoneAccountOption(
                    id = "${handle.componentName.flattenToShortString()}#${handle.id}",
                    label = label,
                    handle = handle
                )
            }
        }.getOrElse { emptyList() }
    }

    fun isEmergencyNumber(rawNumber: String): Boolean {
        val clean = DialIntentParser.sanitizeDialString(rawNumber)
        if (clean.isBlank()) return false
        val stripped = clean.trimStart('+')
        if (stripped in KNOWN_EMERGENCY_CODES) return true

        val telephony = context.getSystemService<TelephonyManager>()
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && telephony != null) {
                telephony.isEmergencyNumber(clean)
            } else {
                @Suppress("DEPRECATION")
                PhoneNumberUtils.isEmergencyNumber(clean)
            }
        }.getOrDefault(false)
    }

    fun formatDisplayNumber(rawNumber: String): String {
        if (rawNumber.isBlank()) return ""
        return runCatching {
            PhoneNumberUtils.formatNumber(rawNumber, Locale.getDefault().country) ?: rawNumber
        }.getOrDefault(rawNumber)
    }

    @SuppressLint("MissingPermission")
    fun placeOutgoingCall(
        rawNumber: String,
        selectedAccount: SimPhoneAccountOption? = null
    ): OutgoingCallResult {
        val sanitized = DialIntentParser.sanitizeDialString(rawNumber)
        if (sanitized.isBlank()) {
            return OutgoingCallResult.Failure("Enter a valid phone number before calling.")
        }

        // Emergency numbers must stay under Android's native platform emergency handling.
        if (isEmergencyNumber(sanitized)) {
            val emergencyIntent = createPlatformEmergencyDialerIntent(sanitized)
            return OutgoingCallResult.EmergencyHandoff(
                intent = emergencyIntent,
                message = "Emergency number detected ($sanitized). Handing off to Android Emergency Dialer."
            )
        }

        if (isAirplaneModeEnabled()) {
            return OutgoingCallResult.Failure("Airplane Mode is on. Turn off Airplane Mode to place a cellular call.")
        }

        if (!hasCallPhonePermission()) {
            return OutgoingCallResult.PermissionRequired
        }

        val telecomManager = context.getSystemService<TelecomManager>()
            ?: return OutgoingCallResult.Failure("Android Telecom service is unavailable on this device.")

        val accounts = loadCallCapablePhoneAccounts()
        if (hasPhoneStatePermission() && accounts.isEmpty()) {
            return OutgoingCallResult.Failure("No active SIM or calling account found on this device.")
        }

        val extras = Bundle().apply {
            if (selectedAccount != null) {
                putParcelable(TelecomManager.EXTRA_PHONE_ACCOUNT_HANDLE, selectedAccount.handle)
            }
        }

        return try {
            val telUri = Uri.fromParts("tel", sanitized, null)
            telecomManager.placeCall(telUri, extras)
            Log.i(TAG, "Placed outgoing Telecom call via ${selectedAccount?.label ?: "default account"}")
            OutgoingCallResult.Placed(sanitized)
        } catch (se: SecurityException) {
            Log.e(TAG, "CALL_PHONE permission error placing call: ${se.message}")
            OutgoingCallResult.PermissionRequired
        } catch (e: Exception) {
            Log.e(TAG, "TelecomManager.placeCall failed: ${e.message}", e)
            OutgoingCallResult.Failure("Unable to place call: ${e.localizedMessage ?: "Telecom error"}")
        }
    }

    fun createPlatformEmergencyDialerIntent(number: String): Intent? {
        val pm = context.packageManager
        val systemEmergencyIntent = Intent("com.android.phone.EmergencyDialer.DIAL").apply {
            data = Uri.fromParts("tel", number, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (systemEmergencyIntent.resolveActivity(pm) != null) {
            return systemEmergencyIntent
        }

        // Fallback: explicitly target a non-CallRakshak system dialer for ACTION_DIAL if present
        val dialIntent = Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null))
        val systemHandler = pm.queryIntentActivities(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
            .firstOrNull { it.activityInfo.packageName != context.packageName }
        if (systemHandler != null) {
            return Intent(Intent.ACTION_DIAL, Uri.fromParts("tel", number, null)).apply {
                setClassName(systemHandler.activityInfo.packageName, systemHandler.activityInfo.name)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        return null
    }

    companion object {
        private const val TAG = "TelecomOutgoing"
        private val KNOWN_EMERGENCY_CODES = setOf("112", "911", "100", "101", "102", "108", "999", "000")
    }
}
