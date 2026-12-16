package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.preferences.UserPreferencesData
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.screens.ScamAlertUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import javax.inject.Inject

/**
 * ViewModel providing real protection status, stored detection metrics,
 * and latest recorded alert details to Home Dashboard.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    userPreferencesRepository: UserPreferencesRepository,
    detectionDao: DetectionDao,
    speechCoordinator: DualSpeechRecognitionCoordinator
) : ViewModel() {

    val preferences: StateFlow<UserPreferencesData> = userPreferencesRepository.userPreferences
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferencesData()
        )

    val detections: StateFlow<List<DetectionEntity>> = detectionDao.getAllDetections()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val speechStatus: StateFlow<SpeechEngineStatus> = speechCoordinator.status

    val latestAlertUiModel: StateFlow<ScamAlertUiModel?> = detections
        .map { list ->
            list.firstOrNull()?.toScamAlertUiModel()
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    private fun DetectionEntity.toScamAlertUiModel(): ScamAlertUiModel {
        val level = runCatching { ThreatLevel.valueOf(threatLevel) }.getOrDefault(ThreatLevel.HIGH)
        val patterns = detectedPatterns.split("|||").filter { it.isNotBlank() }
        return ScamAlertUiModel(
            riskLevel = level,
            headline = if (level >= ThreatLevel.HIGH) "SCAM RISK DETECTED" else "SUSPICIOUS CALL LOGGED",
            speakerLabel = phoneNumber.orEmpty().ifBlank { "CALLER" },
            scamCategory = scamType ?: "Suspicious Activity",
            reason = llmAnalysis.orEmpty().ifBlank { "Flagged by local CallRakshak risk analysis." },
            safeResponse = "Verify independently using official contact details before sharing information or paying.",
            recommendedAction = "Disconnect immediately if pressed for OTP, PIN, remote access, or money.",
            indicators = patterns,
            timestampMs = timestamp,
            detectionLatencyMs = null,
            isDemoPreview = false
        )
    }
}
