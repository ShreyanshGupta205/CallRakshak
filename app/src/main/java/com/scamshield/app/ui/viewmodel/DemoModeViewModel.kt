package com.scamshield.app.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.detection.CallRakshakScamCategory
import com.scamshield.app.model.ScamType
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
    val lastHeadline: String = "",
    val lastReason: String = "Run analysis to evaluate this sample locally using CallRakshakRiskEngine.",
    val lastSafeResponse: String = "",
    val lastRecommendedAction: String = "",
    val matchedIndicators: List<String> = emptyList(),
    val hasRunAnalysis: Boolean = false
) {
    companion object {
        const val DEFAULT_DEMO_TRANSCRIPT =
            "Calling from your bank. Aapka account block ho jayega today. Please share your OTP immediately."
    }
}

@HiltViewModel
class DemoModeViewModel @Inject constructor(
    private val riskEngine: CallRakshakRiskEngine,
    private val detectionDao: DetectionDao
) : ViewModel() {

    val scenarios = listOf(
        DemoScenario(
            id = "bank_otp",
            title = "Demo A: Bank OTP Scam",
            subtitle = "Bank impersonation + Hinglish OTP request",
            speaker = "CALLER",
            transcript = DemoModeUiState.DEFAULT_DEMO_TRANSCRIPT
        ),
        DemoScenario(
            id = "digital_arrest",
            title = "Demo B: Digital Arrest & AnyDesk",
            subtitle = "Hindi-English police threat + remote access",
            speaker = "CALLER",
            transcript = "This is CBI police officer. You are under digital arrest. Download AnyDesk app aur screen share karo immediately, kisi ko mat batana."
        ),
        DemoScenario(
            id = "safe_reminder",
            title = "Demo C: Normal Bank Reminder",
            subtitle = "Legitimate call warning never to share OTP",
            speaker = "CALLER",
            transcript = "Hello, your monthly loan EMI payment reminder is tomorrow. Never tell anyone your OTP or PIN."
        ),
        DemoScenario(
            id = "qr_upi",
            title = "UPI / QR Refund Manipulation",
            subtitle = "Asks to scan QR to receive money",
            speaker = "CALLER",
            transcript = "Scan this QR code and enter your UPI PIN to receive your cashback refund."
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
        val speakerId = if (current.speaker == "USER") {
            SpeakerIdentity.LOCAL_USER
        } else {
            SpeakerIdentity.REMOTE_CALLER
        }

        val assessment = riskEngine.evaluateSingleTurnStateless(
            text = current.transcriptInput,
            speaker = speakerId
        )

        val categoryName = assessment.primaryCategory?.displayName ?: "Safe / No Threat"

        _uiState.value = current.copy(
            lastScore = assessment.score,
            lastThreatLevel = assessment.threatLevel,
            lastCategory = categoryName,
            lastHeadline = assessment.headline,
            lastReason = assessment.reason,
            lastSafeResponse = assessment.safeResponse,
            lastRecommendedAction = assessment.recommendedAction,
            matchedIndicators = assessment.evidenceSignals,
            hasRunAnalysis = true
        )

        if (saveToHistory && assessment.shouldAlert) {
            val mappedScamType = when (assessment.primaryCategory) {
                CallRakshakScamCategory.BANK_IMPERSONATION,
                CallRakshakScamCategory.OTP_REQUEST,
                CallRakshakScamCategory.PIN_PASSWORD_REQUEST,
                CallRakshakScamCategory.SUSPICIOUS_UPI,
                CallRakshakScamCategory.QR_MANIPULATION -> ScamType.BANK_FRAUD
                CallRakshakScamCategory.SCREEN_SHARING,
                CallRakshakScamCategory.REMOTE_ACCESS_APP -> ScamType.TECH_SUPPORT
                CallRakshakScamCategory.POLICE_IMPERSONATION,
                CallRakshakScamCategory.DIGITAL_ARREST,
                CallRakshakScamCategory.THREATS_INTIMIDATION -> ScamType.IRS_TAX
                else -> ScamType.UNKNOWN
            }
            viewModelScope.launch {
                detectionDao.insert(
                    DetectionEntity(
                        phoneNumber = "Demo (${current.speaker})",
                        timestamp = System.currentTimeMillis(),
                        threatLevel = assessment.threatLevel.name,
                        scamType = mappedScamType.name,
                        confidenceScore = assessment.score,
                        transcript = "",
                        llmAnalysis = assessment.reason,
                        detectedPatterns = assessment.evidenceSignals.joinToString("|||"),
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
            headline = s.lastHeadline.ifBlank { "SCAM RISK DETECTED" },
            speakerLabel = s.speaker,
            scamCategory = s.lastCategory,
            reason = s.lastReason,
            safeResponse = s.lastSafeResponse.ifBlank {
                "Do not share confidential details or install unknown apps."
            },
            recommendedAction = s.lastRecommendedAction.ifBlank {
                "Disconnect and verify independently."
            },
            indicators = s.matchedIndicators,
            timestampMs = System.currentTimeMillis(),
            isDemoPreview = true
        )
    }
}
