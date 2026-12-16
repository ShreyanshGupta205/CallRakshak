package com.scamshield.app.telecom

import android.app.NotificationManager
import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager
import androidx.core.content.getSystemService
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Snapshot of CallRakshak's default Phone / Dialer role eligibility and assignment.
 */
data class DefaultDialerRoleState(
    val isRoleSupported: Boolean = false,
    val isDefaultDialer: Boolean = false,
    val canUseFullScreenIntent: Boolean = true,
    val isCallScreeningSupported: Boolean = false,
    val isCallScreeningHeld: Boolean = false,
    val currentDefaultDialerPackage: String? = null,
    val statusMessage: String = "Checking default phone app status...",
    val lastResultNote: String? = null
)

/**
 * Manages checking and requesting the Android Default Phone/Dialer role
 * (`RoleManager.ROLE_DIALER` on Android 10+ and `TelecomManager` on Android 8–9),
 * along with a system settings fallback when needed.
 */
@Singleton
class DefaultDialerRoleManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _roleState = MutableStateFlow(readCurrentState())
    val roleState: StateFlow<DefaultDialerRoleState> = _roleState.asStateFlow()

    fun refreshStatus(): DefaultDialerRoleState {
        val previousNote = _roleState.value.lastResultNote
        val updated = readCurrentState().copy(lastResultNote = previousNote)
        _roleState.value = updated
        return updated
    }

    fun onRoleRequestResult(granted: Boolean): DefaultDialerRoleState {
        val current = readCurrentState()
        val note = when {
            current.isDefaultDialer -> "CallRakshak is now set as your default Phone app."
            granted -> "Role dialog closed; verify default Phone app in System Settings."
            else -> "Default Phone app request was declined. Existing VoIP features remain active."
        }
        val updated = current.copy(lastResultNote = note)
        _roleState.value = updated
        return updated
    }

    fun onCallScreeningRoleResult(granted: Boolean): DefaultDialerRoleState {
        val current = readCurrentState()
        val note = when {
            current.isCallScreeningHeld ->
                "Caller ID & Spam Screening is now active for incoming SIM calls."
            granted ->
                "Caller ID & Spam Screening dialog closed; verify in Default Apps settings."
            else ->
                "Caller ID & Spam Screening request was declined."
        }
        val updated = current.copy(lastResultNote = note)
        _roleState.value = updated
        return updated
    }

    /**
     * Returns an Intent to request Android's Caller ID & Spam App role (`ROLE_CALL_SCREENING`)
     * so `CallRakshakCallScreeningService` runs automatically on incoming SIM calls.
     */
    fun createRequestCallScreeningRoleIntent(): Intent? {
        val current = refreshStatus()
        if (!current.isCallScreeningSupported || current.isCallScreeningHeld) {
            return null
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService<RoleManager>()
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_CALL_SCREENING)
            }
        }
        return null
    }

    /**
     * Returns an Intent to launch the system Default Phone App picker, or null if
     * already the default dialer or the dialer role is unsupported on this device.
     */
    fun createRequestRoleIntent(): Intent? {
        val current = refreshStatus()
        if (!current.isRoleSupported || current.isDefaultDialer) {
            return null
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService<RoleManager>()
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                return roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER)
            }
        }

        @Suppress("DEPRECATION")
        return Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER).apply {
            putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, context.packageName)
        }
    }

    /**
     * Returns an Intent for Android Default Apps settings with an App Info fallback.
     */
    fun createDefaultAppsSettingsIntent(): Intent {
        val defaultAppsIntent = Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val packageManager = context.packageManager
        if (defaultAppsIntent.resolveActivity(packageManager) != null) {
            return defaultAppsIntent
        }

        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    /**
     * Returns an Intent to manage Android 14+ USE_FULL_SCREEN_INTENT permission for lockscreen calls.
     */
    fun createFullScreenIntentSettingsIntent(): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val fsiIntent = Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (fsiIntent.resolveActivity(context.packageManager) != null) {
                return fsiIntent
            }
        }
        return createDefaultAppsSettingsIntent()
    }

    private fun readFullScreenIntentAllowed(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) return true
        return runCatching {
            val nm = context.getSystemService<NotificationManager>()
            nm?.canUseFullScreenIntent() != false
        }.getOrDefault(true)
    }

    private fun readCurrentState(): DefaultDialerRoleState {
        val telecomManager = context.getSystemService<TelecomManager>()
        val currentDefaultPkg = runCatching { telecomManager?.defaultDialerPackage }.getOrNull()
        val fsiAllowed = readFullScreenIntentAllowed()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val roleManager = context.getSystemService<RoleManager>()
            val available = roleManager?.isRoleAvailable(RoleManager.ROLE_DIALER) == true
            val heldByRoleManager = available && roleManager?.isRoleHeld(RoleManager.ROLE_DIALER) == true
            val heldByTelecom = currentDefaultPkg == context.packageName
            val isDefault = heldByRoleManager || heldByTelecom
            val screeningAvailable = roleManager?.isRoleAvailable(RoleManager.ROLE_CALL_SCREENING) == true
            val screeningHeld = screeningAvailable && roleManager?.isRoleHeld(RoleManager.ROLE_CALL_SCREENING) == true

            val status = when {
                !available -> "Default Phone role unavailable on this device"
                isDefault && !fsiAllowed -> "Default Phone active • Allow full-screen call alerts"
                isDefault && screeningHeld -> "Default Phone & Caller ID Spam Screening active"
                isDefault -> "Default Phone active • Enable Caller ID & Spam Screening"
                else -> "Not set as Default Phone app"
            }
            return DefaultDialerRoleState(
                isRoleSupported = available,
                isDefaultDialer = isDefault,
                canUseFullScreenIntent = fsiAllowed,
                isCallScreeningSupported = screeningAvailable,
                isCallScreeningHeld = screeningHeld,
                currentDefaultDialerPackage = currentDefaultPkg,
                statusMessage = status
            )
        }

        val supported = telecomManager != null
        val isDefault = currentDefaultPkg == context.packageName
        val status = when {
            !supported -> "Telecom service unavailable on this device"
            isDefault -> "CallRakshak is the active Default Phone app"
            else -> "Not set as Default Phone app"
        }
        return DefaultDialerRoleState(
            isRoleSupported = supported,
            isDefaultDialer = isDefault,
            canUseFullScreenIntent = fsiAllowed,
            currentDefaultDialerPackage = currentDefaultPkg,
            statusMessage = status
        )
    }
}
