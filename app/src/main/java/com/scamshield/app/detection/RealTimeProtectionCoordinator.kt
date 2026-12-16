package com.scamshield.app.detection

import android.util.Log
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.preferences.UserPreferencesRepository
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.service.AlertNotificationManager
import com.scamshield.app.service.AlertSoundManager
import com.scamshield.app.speech.DualSpeechRecognitionCoordinator
import com.scamshield.app.speech.LiveTranscriptSegment
import com.scamshield.app.ui.screens.ScamAlertUiModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Connects real-time audio capture -> sherpa-onnx streaming/VAD speech recognition ->
 * Hinglish normalizer -> CallRakshakRiskEngine -> ScamAlert UI + haptic/sound feedback.
 */
@Singleton
class RealTimeProtectionCoordinator @Inject constructor(
    private val speechCoordinator: DualSpeechRecognitionCoordinator,
    private val riskEngine: CallRakshakRiskEngine,
    private val alertSoundManager: AlertSoundManager,
    private val alertNotificationManager: AlertNotificationManager,
    private val userPreferencesRepository: UserPreferencesRepository,
    private val detectionDao: DetectionDao
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    private var monitorJob: Job? = null
    private var lastAlertCategory: CallRakshakScamCategory? = null
    private var markedSafeForCurrentCall = false
    private var activeRoomLabel: String = "Live Call"
    private var callStartedAtMs: Long = 0L

    private val _latestAssessment = MutableStateFlow<CallRakshakRiskAssessment?>(null)
    val latestAssessment: StateFlow<CallRakshakRiskAssessment?> = _latestAssessment.asStateFlow()

    private val _activeAlert = MutableStateFlow<ScamAlertUiModel?>(null)
    val activeAlert: StateFlow<ScamAlertUiModel?> = _activeAlert.asStateFlow()

    private val _lastMeasuredLatencyMs = MutableStateFlow<Long?>(null)
    val lastMeasuredLatencyMs: StateFlow<Long?> = _lastMeasuredLatencyMs.asStateFlow()

    fun startMonitoring(roomName: String = "Live Call") {
        if (monitorJob?.isActive == true) return
        riskEngine.reset()
        lastAlertCategory = null
        markedSafeForCurrentCall = false
        activeRoomLabel = roomName.trim().ifBlank { "Live Call" }
        callStartedAtMs = System.currentTimeMillis()
        _latestAssessment.value = null
        _activeAlert.value = null
        _lastMeasuredLatencyMs.value = null

        monitorJob = scope.launch {
            speechCoordinator.allSegments.collect { segment ->
                processSegment(segment)
            }
        }
    }

    suspend fun processSegment(segment: LiveTranscriptSegment) {
        val prefs = runCatching { userPreferencesRepository.userPreferences.first() }.getOrNull()
        if (prefs?.isProtectionEnabled == false) {
            return
        }

        val assessment = if (segment.isPartial) {
            riskEngine.evaluateSingleTurnStateless(
                text = segment.text,
                speaker = segment.speaker,
                audioTimestampMs = segment.audioTimestampMs
            )
        } else {
            riskEngine.evaluateUtterance(
                text = segment.text,
                speaker = segment.speaker,
                audioTimestampMs = segment.audioTimestampMs
            )
        }

        _latestAssessment.value = assessment
        val multiplier = prefs?.sensitivityLevel?.thresholdMultiplier ?: 1.0f
        val effectiveScore = (assessment.score / multiplier).coerceIn(0f, 1f)
        val shouldTrigger = assessment.shouldAlert ||
            (multiplier < 1.0f && effectiveScore >= 0.45f && assessment.primaryCategory != null)
        Log.i(
            "RealTimeProtection",
            "Eval [${segment.speaker}] partial=${segment.isPartial} score=${assessment.score} level=${assessment.threatLevel} trigger=$shouldTrigger"
        )
        if (!shouldTrigger || markedSafeForCurrentCall) return

        val latencyMs = (System.currentTimeMillis() - segment.audioTimestampMs).coerceAtLeast(0L)
        _lastMeasuredLatencyMs.value = latencyMs

        val uiModel = ScamAlertUiModel(
            riskLevel = assessment.threatLevel,
            headline = assessment.headline,
            speakerLabel = assessment.sourceSpeaker.label,
            scamCategory = assessment.primaryCategory?.displayName ?: "Suspicious Call",
            reason = assessment.reason,
            safeResponse = assessment.safeResponse,
            recommendedAction = assessment.recommendedAction,
            indicators = assessment.evidenceSignals,
            timestampMs = assessment.assessedTimestampMs,
            detectionLatencyMs = latencyMs,
            isDemoPreview = false
        )
        _activeAlert.value = uiModel

        if (assessment.primaryCategory != lastAlertCategory) {
            lastAlertCategory = assessment.primaryCategory
            triggerFeedback(assessment, uiModel)
            persistMetadataOnly(assessment)
        }
    }

    fun dismissActiveAlert() {
        _activeAlert.value = null
        alertSoundManager.stopAlerts()
    }

    fun markCurrentCallSafe() {
        markedSafeForCurrentCall = true
        _activeAlert.value = null
        alertSoundManager.stopAlerts()
    }

    fun stopMonitoring() {
        monitorJob?.cancel()
        monitorJob = null
        alertSoundManager.stopAlerts()
        riskEngine.reset()
        _activeAlert.value = null
        _latestAssessment.value = null
        lastAlertCategory = null
        markedSafeForCurrentCall = false
    }

    private suspend fun triggerFeedback(
        assessment: CallRakshakRiskAssessment,
        uiModel: ScamAlertUiModel
    ) {
        val level = assessment.threatLevel
        val prefs = runCatching { userPreferencesRepository.userPreferences.first() }.getOrNull()
        alertNotificationManager.showLiveScamNotification(
            headline = uiModel.headline,
            category = uiModel.scamCategory,
            reason = uiModel.reason,
            level = level
        )
        val allowSound = prefs?.soundOnAlert ?: true
        val allowVibrate = prefs?.vibrateOnAlert ?: true
        if (!allowSound && !allowVibrate) return

        when (level) {
            ThreatLevel.CRITICAL -> alertSoundManager.playCriticalAlert()
            ThreatLevel.HIGH -> alertSoundManager.playHighAlert()
            ThreatLevel.MEDIUM -> alertSoundManager.playMediumAlert()
            else -> Unit
        }
    }

    private suspend fun persistMetadataOnly(assessment: CallRakshakRiskAssessment) {
        val mappedType = when (assessment.primaryCategory) {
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
        val durationSec = if (callStartedAtMs > 0L) {
            ((System.currentTimeMillis() - callStartedAtMs) / 1000L).toInt().coerceAtLeast(1)
        } else {
            0
        }
        runCatching {
            detectionDao.insert(
                DetectionEntity(
                    phoneNumber = "$activeRoomLabel (${assessment.sourceSpeaker.label})",
                    timestamp = assessment.assessedTimestampMs,
                    threatLevel = assessment.threatLevel.name,
                    scamType = mappedType.name,
                    confidenceScore = assessment.score,
                    transcript = "", // Never store raw call transcript permanently
                    llmAnalysis = assessment.reason,
                    detectedPatterns = assessment.evidenceSignals.joinToString("|||"),
                    callDurationSeconds = durationSec,
                    wasBlocked = false
                )
            )
        }
    }
}
