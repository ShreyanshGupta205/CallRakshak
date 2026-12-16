package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.preferences.SensitivityLevel
import com.scamshield.app.data.preferences.UserPreferencesData
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.OfflineSpeechBackend
import android.content.Intent
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.telecom.DefaultDialerRoleManager
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.ui.theme.ThemePreference
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * ViewModel backing CallRakshak Settings with real DataStore persistence
 * and on-device sherpa-onnx Whisper/VAD readiness inspection.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val speechBackend: OfflineSpeechBackend,
    private val speechCoordinator: DualSpeechRecognitionCoordinator,
    private val defaultDialerRoleManager: DefaultDialerRoleManager
) : ViewModel() {

    val defaultDialerRoleState: StateFlow<DefaultDialerRoleState> =
        defaultDialerRoleManager.roleState

    val preferences: StateFlow<UserPreferencesData> = userPreferencesRepository.userPreferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferencesData()
        )

    val speechStatus: StateFlow<SpeechEngineStatus> = speechCoordinator.status

    private val _engineReady = MutableStateFlow(false)
    val engineReady: StateFlow<Boolean> = _engineReady.asStateFlow()

    private val _engineCheckMessage = MutableStateFlow("Checking on-device ASR models...")
    val engineCheckMessage: StateFlow<String> = _engineCheckMessage.asStateFlow()

    init {
        verifySpeechEngine()
    }

    fun verifySpeechEngine() {
        viewModelScope.launch {
            val result = speechBackend.initialize()
            if (result.isSuccess) {
                _engineReady.value = true
                _engineCheckMessage.value =
                    "Ready: bundled sherpa-onnx Whisper Tiny INT8 + Silero VAD v4 (100% offline)"
            } else {
                _engineReady.value = false
                _engineCheckMessage.value =
                    "Unavailable: ${result.exceptionOrNull()?.message ?: "ASR initialization error"}"
            }
        }
    }

    fun setProtectionEnabled(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setProtectionEnabled(enabled) }
    }

    fun setSensitivityLevel(level: SensitivityLevel) {
        viewModelScope.launch { userPreferencesRepository.setSensitivityLevel(level) }
    }

    fun setSoundOnAlert(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setSoundOnAlert(enabled) }
    }

    fun setVibrateOnAlert(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setVibrateOnAlert(enabled) }
    }

    fun setShowOverlayAlerts(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setShowOverlayAlerts(enabled) }
    }

    fun setHighContrastMode(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setHighContrastMode(enabled) }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch { userPreferencesRepository.setThemePreference(theme) }
    }

    fun setTwoPartyConsentBeep(enabled: Boolean) {
        viewModelScope.launch { userPreferencesRepository.setTwoPartyConsentBeep(enabled) }
    }

    fun setCallDefaults(displayName: String, liveKitUrl: String, tokenServerUrl: String) {
        viewModelScope.launch {
            userPreferencesRepository.setDisplayName(displayName)
            userPreferencesRepository.setLiveKitServerUrl(liveKitUrl)
            userPreferencesRepository.setTokenServerUrl(tokenServerUrl)
        }
    }

    fun refreshDefaultDialerStatus() {
        defaultDialerRoleManager.refreshStatus()
    }

    fun createRequestDefaultDialerIntent(): Intent? =
        defaultDialerRoleManager.createRequestRoleIntent()

    fun onDefaultDialerRoleResult(granted: Boolean) {
        defaultDialerRoleManager.onRoleRequestResult(granted)
    }

    fun createRequestCallScreeningIntent(): Intent? =
        defaultDialerRoleManager.createRequestCallScreeningRoleIntent()

    fun onCallScreeningRoleResult(granted: Boolean) {
        defaultDialerRoleManager.onCallScreeningRoleResult(granted)
    }

    fun createDefaultAppsSettingsIntent(): Intent =
        defaultDialerRoleManager.createDefaultAppsSettingsIntent()

    fun createFullScreenIntentSettingsIntent(): Intent =
        defaultDialerRoleManager.createFullScreenIntentSettingsIntent()
}
