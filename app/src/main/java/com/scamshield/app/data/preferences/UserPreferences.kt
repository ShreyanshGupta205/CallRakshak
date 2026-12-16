package com.scamshield.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.scamshield.app.ui.theme.ThemePreference
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DataStore-based preferences for user settings.
 * All preferences stored locally on-device.
 */
val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "scamshield_prefs")

/**
 * User preferences data class.
 */
data class UserPreferencesData(
    val isProtectionEnabled: Boolean = true,
    val sensitivityLevel: SensitivityLevel = SensitivityLevel.BALANCED,
    val showOverlayAlerts: Boolean = true,
    val vibrateOnAlert: Boolean = true,
    val soundOnAlert: Boolean = true,
    val autoDeleteDays: Int = 30,
    val hasCompletedOnboarding: Boolean = false,
    val hasAcceptedPrivacyPromise: Boolean = false,
    val fontSize: FontSize = FontSize.LARGE,
    val highContrastMode: Boolean = true,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    // Two-party consent: Play beep tone every 30 seconds during calls
    // Required in: CA, CT, FL, IL, MD, MA, MI, MT, NH, PA, WA
    val twoPartyConsentBeep: Boolean = false,
    val displayName: String = "User",
    val liveKitServerUrl: String = "ws://10.0.2.2:7880",
    val tokenServerUrl: String = "http://10.0.2.2:8080"
)

/**
 * Sensitivity levels for scam detection.
 */
enum class SensitivityLevel(
    val displayName: String,
    val description: String,
    val thresholdMultiplier: Float
) {
    LOW(
        displayName = "Low",
        description = "Fewer alerts, only obvious scams",
        thresholdMultiplier = 1.3f
    ),
    BALANCED(
        displayName = "Balanced",
        description = "Good balance of protection and convenience",
        thresholdMultiplier = 1.0f
    ),
    HIGH(
        displayName = "High",
        description = "More alerts, catches more scams",
        thresholdMultiplier = 0.7f
    ),
    MAXIMUM(
        displayName = "Maximum",
        description = "Alert on anything suspicious",
        thresholdMultiplier = 0.5f
    )
}

/**
 * Font size options for accessibility.
 */
enum class FontSize(
    val displayName: String,
    val scaleMultiplier: Float
) {
    NORMAL(
        displayName = "Normal",
        scaleMultiplier = 1.0f
    ),
    LARGE(
        displayName = "Large",
        scaleMultiplier = 1.25f
    ),
    EXTRA_LARGE(
        displayName = "Extra Large",
        scaleMultiplier = 1.5f
    )
}

/**
 * Repository for managing user preferences.
 */
@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val dataStore = context.dataStore

    private object PrefsKeys {
        val PROTECTION_ENABLED = booleanPreferencesKey("protection_enabled")
        val SENSITIVITY_LEVEL = stringPreferencesKey("sensitivity_level")
        val SHOW_OVERLAY_ALERTS = booleanPreferencesKey("show_overlay_alerts")
        val VIBRATE_ON_ALERT = booleanPreferencesKey("vibrate_on_alert")
        val SOUND_ON_ALERT = booleanPreferencesKey("sound_on_alert")
        val AUTO_DELETE_DAYS = intPreferencesKey("auto_delete_days")
        val HAS_COMPLETED_ONBOARDING = booleanPreferencesKey("has_completed_onboarding")
        val HAS_ACCEPTED_PRIVACY_PROMISE = booleanPreferencesKey("has_accepted_privacy_promise")
        val FONT_SIZE = stringPreferencesKey("font_size")
        val HIGH_CONTRAST_MODE = booleanPreferencesKey("high_contrast_mode")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val TWO_PARTY_CONSENT_BEEP = booleanPreferencesKey("two_party_consent_beep")
        val DISPLAY_NAME = stringPreferencesKey("display_name")
        val LIVEKIT_SERVER_URL = stringPreferencesKey("livekit_server_url")
        val TOKEN_SERVER_URL = stringPreferencesKey("token_server_url")
    }

    /**
     * Flow of current user preferences.
     */
    val userPreferences: Flow<UserPreferencesData> = dataStore.data.map { prefs ->
        UserPreferencesData(
            isProtectionEnabled = prefs[PrefsKeys.PROTECTION_ENABLED] ?: true,
            sensitivityLevel = prefs[PrefsKeys.SENSITIVITY_LEVEL]?.let {
                SensitivityLevel.valueOf(it)
            } ?: SensitivityLevel.BALANCED,
            showOverlayAlerts = prefs[PrefsKeys.SHOW_OVERLAY_ALERTS] ?: true,
            vibrateOnAlert = prefs[PrefsKeys.VIBRATE_ON_ALERT] ?: true,
            soundOnAlert = prefs[PrefsKeys.SOUND_ON_ALERT] ?: true,
            autoDeleteDays = prefs[PrefsKeys.AUTO_DELETE_DAYS] ?: 30,
            hasCompletedOnboarding = prefs[PrefsKeys.HAS_COMPLETED_ONBOARDING] ?: false,
            hasAcceptedPrivacyPromise = prefs[PrefsKeys.HAS_ACCEPTED_PRIVACY_PROMISE] ?: false,
            fontSize = prefs[PrefsKeys.FONT_SIZE]?.let {
                FontSize.valueOf(it)
            } ?: FontSize.LARGE,
            highContrastMode = prefs[PrefsKeys.HIGH_CONTRAST_MODE] ?: true,
            themePreference = prefs[PrefsKeys.THEME_PREFERENCE]?.let { raw ->
                runCatching { ThemePreference.valueOf(raw) }.getOrNull()
            } ?: ThemePreference.SYSTEM,
            twoPartyConsentBeep = prefs[PrefsKeys.TWO_PARTY_CONSENT_BEEP] ?: false,
            displayName = prefs[PrefsKeys.DISPLAY_NAME]?.takeIf { it.isNotBlank() } ?: "User",
            liveKitServerUrl = prefs[PrefsKeys.LIVEKIT_SERVER_URL]?.takeIf { it.isNotBlank() } ?: "ws://10.0.2.2:7880",
            tokenServerUrl = prefs[PrefsKeys.TOKEN_SERVER_URL]?.takeIf { it.isNotBlank() } ?: "http://10.0.2.2:8080"
        )
    }

    suspend fun setProtectionEnabled(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.PROTECTION_ENABLED] = enabled
        }
    }

    suspend fun setSensitivityLevel(level: SensitivityLevel) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.SENSITIVITY_LEVEL] = level.name
        }
    }

    suspend fun setShowOverlayAlerts(show: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.SHOW_OVERLAY_ALERTS] = show
        }
    }

    suspend fun setVibrateOnAlert(vibrate: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.VIBRATE_ON_ALERT] = vibrate
        }
    }

    suspend fun setAutoDeleteDays(days: Int) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.AUTO_DELETE_DAYS] = days
        }
    }

    suspend fun setOnboardingCompleted(completed: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.HAS_COMPLETED_ONBOARDING] = completed
        }
    }

    suspend fun setFontSize(size: FontSize) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.FONT_SIZE] = size.name
        }
    }

    suspend fun setHighContrastMode(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.HIGH_CONTRAST_MODE] = enabled
        }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.THEME_PREFERENCE] = theme.name
        }
    }

    suspend fun setSoundOnAlert(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.SOUND_ON_ALERT] = enabled
        }
    }

    suspend fun setPrivacyPromiseAccepted(accepted: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.HAS_ACCEPTED_PRIVACY_PROMISE] = accepted
        }
    }

    /**
     * Enable two-party consent beep.
     * When enabled, plays a beep tone every 30 seconds during calls.
     * Required in states: CA, CT, FL, IL, MD, MA, MI, MT, NH, PA, WA
     */
    suspend fun setTwoPartyConsentBeep(enabled: Boolean) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.TWO_PARTY_CONSENT_BEEP] = enabled
        }
    }

    suspend fun setDisplayName(name: String) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.DISPLAY_NAME] = name.trim().ifBlank { "User" }
        }
    }

    suspend fun setLiveKitServerUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.LIVEKIT_SERVER_URL] = url.trim().ifBlank { "ws://10.0.2.2:7880" }
        }
    }

    suspend fun setTokenServerUrl(url: String) {
        dataStore.edit { prefs ->
            prefs[PrefsKeys.TOKEN_SERVER_URL] = url.trim().ifBlank { "http://10.0.2.2:8080" }
        }
    }

    /**
     * Clear all preferences (for nuclear delete).
     */
    suspend fun clearAll() {
        dataStore.edit { prefs ->
            prefs.clear()
        }
    }
}
