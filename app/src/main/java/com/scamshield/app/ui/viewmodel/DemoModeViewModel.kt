package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.detection.PatternMatcher
import com.scamshield.app.detection.ThreatClassifier
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.screens.ScamAlertUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DemoScenario(
    val id: String,
    val title: String,
    val subtitle: String,
    val speaker: String,
    val transcript: String
)

data class DemoModeUiState(
    val selectedScenarioId: String = "bank_otp",
    val speaker: String = "CALLER",
    val transcriptInput: String = DEFAULT_DEMO_TRANSCRIPT,
    val lastScore: Float = 0f,
    val lastThreatLevel: ThreatLevel = ThreatLevel.SAFE,
    val lastCategory: String = "Not analyzed yet",
    val lastReason: String = "Run analysis to evaluate this sample locally using PatternMatcher.",
    val matchedIndicators: List<String> = emptyList(),
    val hasRunAnalysis: Boolean = false
) {
    companion object {
        const val DEFAULT_DEMO_TRANSCRIPT =
            "Calling from your bank. Your account will be suspended today. Please verify your account number and read the PIN code back to me immediately."
    }
}

@HiltViewModel
class DemoModeViewModel @Inject constructor(
    private val patternMatcher: PatternMatcher,
    private val threatClassifier: ThreatClassifier,
    private val detectionDao: DetectionDao
) : ViewModel() {

    val scenarios = listOf(
        DemoScenario(
            id = "bank_otp",
            title = "Bank Impersonation",
            subtitle = "Account freeze + PIN/code request",
            speaker = "CALLER",
            transcript = DemoModeUiState.DEFAULT_DEMO_TRANSCRIPT
        ),
        DemoScenario(
            id = "remote_access",
            title = "Remote Access Scam",
            subtitle = "Tech support + TeamViewer/AnyDesk",
            speaker = "CALLER",
            transcript = "This is Microsoft tech support. Your computer is infected with a virus. Download TeamViewer immediately so I can access your device."
        ),
        DemoScenario(
            id = "arrest_threat",
            title = "Arrest & Secrecy Threat",
            subtitle = "Urgent warrant + gift card demand",
            speaker = "CALLER",
            transcript = "Officer Miller calling. There is an arrest warrant today. Buy gift cards right away and do not tell anyone."
        ),
        DemoScenario(
            id = "safe_call",
            title = "Legitimate Conversation",
            subtitle = "Normal family check-in",
            speaker = "CALLER",
            transcript = "Hi, I reached home safely. Let us have dinner at 8 PM tonight."
        )
    )

    private val _uiState = MutableStateFlow(DemoModeUiState())
    val uiState: StateFlow<DemoModeUiState> = _uiState.asStateFlow()

    fun selectScenario(scenario: DemoScenario) {
        _uiState.value = _uiState.value.copy(
            selectedScenarioId = scenario.id,
            speaker = scenario.speaker,
            transcriptInput = scenario.transcript,
            hasRunAnalysis = false
        )
    }

    fun updateTranscript(text: String) {
        _uiState.value = _uiState.value.copy(transcriptInput = text)
    }

    fun updateSpeaker(speaker: String) {
        _uiState.value = _uiState.value.copy(speaker = speaker)
    }

    fun runLocalAnalysis(saveToHistory: Boolean = false) {
        val current = _uiState.value
        val result = patternMatcher.analyze(current.transcriptInput)
        val level = threatClassifier.scoreToLevel(result.score)
        val scamType = patternMatcher.detectScamType(current.transcriptInput)
        val reason = if (result.matchedPatterns.isEmpty()) {
            "No baseline scam phrases matched in this demo input."
        } else {
            patternMatcher.getExplanation(result)
        }
        val indicators = result.matchedPatterns.map { it.pattern }.distinct()

        _uiState.value = current.copy(
            lastScore = result.score,
            lastThreatLevel = level,
            lastCategory = scamType.displayName,
            lastReason = reason,
            matchedIndicators = indicators,
            hasRunAnalysis = true
        )

        if (saveToHistory && level >= ThreatLevel.MEDIUM) {
            viewModelScope.launch {
                detectionDao.insert(
                    DetectionEntity(
                        phoneNumber = "Demo (${current.speaker})",
                        timestamp = System.currentTimeMillis(),
                        threatLevel = level.name,
                        scamType = scamType.name,
                        confidenceScore = result.score,
                        transcript = "",
                        llmAnalysis = reason,
                        detectedPatterns = indicators.joinToString("|||"),
                        callDurationSeconds = 15,
                        wasBlocked = false
                    )
                )
            }
        }
    }

    fun toAlertModel(): ScamAlertUiModel {
        val s = _uiState.value
        return ScamAlertUiModel(
            riskLevel = s.lastThreatLevel,
            headline = if (s.lastThreatLevel >= ThreatLevel.HIGH) {
                "LIKELY SCAM DETECTED!"
            } else {
                "STAY CAUTIOUS"
            },
            speakerLabel = s.speaker,
            scamCategory = s.lastCategory,
            reason = s.lastReason,
            safeResponse = "Do not share confidential details or install unknown apps. Verify independently.",
            recommendedAction = threatClassifier.getLevelMessage(s.lastThreatLevel, null),
            indicators = s.matchedIndicators,
            timestampMs = System.currentTimeMillis(),
            isDemoPreview = true
        )
    }
}
