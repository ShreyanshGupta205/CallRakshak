package com.scamshield.app.permission

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages app permissions for Scam Shield.
 *
 * Required permissions and their purposes:
 * - READ_PHONE_STATE: Detect when calls start/end
 * - RECORD_AUDIO: Capture call audio for analysis
 * - READ_CONTACTS: Skip monitoring for trusted callers
 * - POST_NOTIFICATIONS: Show service notification and alerts
 * - SYSTEM_ALERT_WINDOW: Display overlay warnings during calls
 *
 * Permission handling follows Android best practices:
 * - Check before requesting
 * - Explain why needed
 * - Handle denial gracefully
 * - Provide settings fallback
 */
@Singleton
class PermissionManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val _permissionState = MutableStateFlow(calculatePermissionState())
    val permissionState: StateFlow<PermissionState> = _permissionState.asStateFlow()

    /**
     * Refresh permission state after requesting permissions.
     */
    fun refreshPermissionState() {
        _permissionState.value = calculatePermissionState()
    }

    /**
     * Check if all required permissions are granted.
     */
    fun hasAllRequiredPermissions(): Boolean {
        return hasPhoneStatePermission() &&
                hasRecordAudioPermission() &&
                hasNotificationPermission()
    }

    /**
     * Check if all permissions (including optional) are granted.
     */
    fun hasAllPermissions(): Boolean {
        return hasAllRequiredPermissions() &&
                hasContactsPermission() &&
                hasOverlayPermission()
    }

    /**
     * Check if app can function (minimum required permissions).
     */
    fun canAppFunction(): Boolean {
        return hasPhoneStatePermission() && hasRecordAudioPermission()
    }

    // Individual permission checks

    fun hasPhoneStatePermission(): Boolean {
        return checkPermission(Manifest.permission.READ_PHONE_STATE)
    }

    fun hasRecordAudioPermission(): Boolean {
        return checkPermission(Manifest.permission.RECORD_AUDIO)
    }

    fun hasContactsPermission(): Boolean {
        return checkPermission(Manifest.permission.READ_CONTACTS)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            checkPermission(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            true // Not required on older Android versions
        }
    }

    fun hasOverlayPermission(): Boolean {
        return Settings.canDrawOverlays(context)
    }

    /**
     * Get list of permissions that need to be requested.
     */
    fun getMissingPermissions(): List<String> {
        val missing = mutableListOf<String>()

        if (!hasPhoneStatePermission()) {
            missing.add(Manifest.permission.READ_PHONE_STATE)
        }
        if (!hasRecordAudioPermission()) {
            missing.add(Manifest.permission.RECORD_AUDIO)
        }
        if (!hasContactsPermission()) {
            missing.add(Manifest.permission.READ_CONTACTS)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission()) {
            missing.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        return missing
    }

    /**
     * Get list of required permissions only.
     */
    fun getRequiredPermissions(): List<String> {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        return permissions
    }

    /**
     * Get list of optional permissions.
     */
    fun getOptionalPermissions(): List<String> {
        return listOf(Manifest.permission.READ_CONTACTS)
    }

    /**
     * Check if app has permission to answer/end calls.
     */
    fun hasAnswerPhoneCallsPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            checkPermission(Manifest.permission.ANSWER_PHONE_CALLS)
        } else {
            true // Not available on older versions
        }
    }

    /**
     * Get all runtime permissions to request.
     */
    fun getAllRuntimePermissions(): Array<String> {
        val permissions = mutableListOf(
            Manifest.permission.READ_PHONE_STATE,
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_CONTACTS
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            permissions.add(Manifest.permission.ANSWER_PHONE_CALLS)
        }

        return permissions.toTypedArray()
    }

    /**
     * Get intent to open overlay permission settings.
     */
    fun getOverlaySettingsIntent(): Intent {
        return Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}")
        )
    }

    /**
     * Get intent to open app settings.
     */
    fun getAppSettingsIntent(): Intent {
        return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
    }

    /**
     * Get human-readable explanation for a permission.
     */
    fun getPermissionExplanation(permission: String): PermissionExplanation {
        return when (permission) {
            Manifest.permission.READ_PHONE_STATE -> PermissionExplanation(
                title = "Phone Access",
                shortDescription = "Know when calls happen",
                longDescription = "We need to know when you receive or make a phone call so we can start listening for scam patterns.",
                icon = PermissionIcon.PHONE,
                isRequired = true
            )
            Manifest.permission.RECORD_AUDIO -> PermissionExplanation(
                title = "Microphone",
                shortDescription = "Listen for scam patterns",
                longDescription = "We listen to your calls to detect scam patterns. Your voice is never recorded or stored - it's only analyzed in real-time.",
                icon = PermissionIcon.MICROPHONE,
                isRequired = true
            )
            Manifest.permission.READ_CONTACTS -> PermissionExplanation(
                title = "Contacts",
                shortDescription = "Skip your trusted people",
                longDescription = "If someone in your contacts list calls you, we can skip the scam check since they're someone you trust.",
                icon = PermissionIcon.CONTACTS,
                isRequired = false
            )
            Manifest.permission.POST_NOTIFICATIONS -> PermissionExplanation(
                title = "Notifications",
                shortDescription = "Show protection status",
                longDescription = "We show a small notification when protection is active, and alert you immediately if we detect a scam.",
                icon = PermissionIcon.NOTIFICATION,
                isRequired = true
            )
            else -> PermissionExplanation(
                title = "Unknown Permission",
                shortDescription = "Required for app functionality",
                longDescription = "This permission is needed for the app to work properly.",
                icon = PermissionIcon.UNKNOWN,
                isRequired = false
            )
        }
    }

    /**
     * Get overlay permission explanation.
     */
    fun getOverlayExplanation(): PermissionExplanation {
        return PermissionExplanation(
            title = "Display Over Apps",
            shortDescription = "Warn you during calls",
            longDescription = "When we detect a scam, we show a big warning on your screen even while you're on the call. This helps you see the warning immediately.",
            icon = PermissionIcon.OVERLAY,
            isRequired = false
        )
    }

    private fun checkPermission(permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
    }

    private fun calculatePermissionState(): PermissionState {
        return PermissionState(
            hasPhoneState = hasPhoneStatePermission(),
            hasRecordAudio = hasRecordAudioPermission(),
            hasContacts = hasContactsPermission(),
            hasNotifications = hasNotificationPermission(),
            hasOverlay = hasOverlayPermission()
        )
    }
}

/**
 * Current state of all permissions.
 */
data class PermissionState(
    val hasPhoneState: Boolean,
    val hasRecordAudio: Boolean,
    val hasContacts: Boolean,
    val hasNotifications: Boolean,
    val hasOverlay: Boolean
) {
    val allRequired: Boolean
        get() = hasPhoneState && hasRecordAudio && hasNotifications

    val allGranted: Boolean
        get() = hasPhoneState && hasRecordAudio && hasContacts && hasNotifications && hasOverlay

    val canFunction: Boolean
        get() = hasPhoneState && hasRecordAudio
}

/**
 * Explanation for a permission request.
 */
data class PermissionExplanation(
    val title: String,
    val shortDescription: String,
    val longDescription: String,
    val icon: PermissionIcon,
    val isRequired: Boolean
)

/**
 * Icons for permission types.
 */
enum class PermissionIcon {
    PHONE,
    MICROPHONE,
    CONTACTS,
    NOTIFICATION,
    OVERLAY,
    UNKNOWN
}
