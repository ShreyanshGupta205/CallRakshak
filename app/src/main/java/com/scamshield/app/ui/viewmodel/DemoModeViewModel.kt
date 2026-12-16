package com.scamshield.app.ui.viewmodel

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.data.local.DetectionDao
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.detection.CallRakshakScamCategory
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.service.AlertNotificationManager
import com.scamshield.app.speech.OfflineSpeechBackend
import com.scamshield.app.speech.VadSegmenter
import com.scamshield.app.telecom.TelecomCallRepository
import com.scamshield.app.ui.screens.ScamAlertUiModel
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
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
    val hasRunAnalysis: Boolean = false,
    val isMicListening: Boolean = false,
    val isMicProcessing: Boolean = false,
    val micStatusMessage: String = "Speak into your microphone to test offline Whisper + Scam Engine on this phone.",
    val micErrorMessage: String? = null,
    val lastMicLatencyMs: Long? = null
) {
    companion object {
        const val DEFAULT_DEMO_TRANSCRIPT =
            "Calling from your bank. Aapka account block ho jayega today. Please share your OTP immediately."
    }
}

@HiltViewModel
class DemoModeViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val riskEngine: CallRakshakRiskEngine,
    private val detectionDao: DetectionDao,
    private val speechBackend: OfflineSpeechBackend,
    private val alertNotificationManager: AlertNotificationManager,
    private val telecomCallRepository: TelecomCallRepository
) : ViewModel() {

    private var micJob: Job? = null
    @Volatile
    private var stopRequested: Boolean = false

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

    fun toggleLiveMicCheck() {
        if (_uiState.value.isMicListening) {
            stopLiveMicCheck()
        } else {
            startLiveMicCheck()
        }
    }

    @SuppressLint("MissingPermission")
    fun startLiveMicCheck() {
        if (_uiState.value.isMicListening || _uiState.value.isMicProcessing) return
        if (telecomCallRepository.hasCalls()) {
            _uiState.update {
                it.copy(micErrorMessage = "Finish your active SIM call before using the single-phone mic test.")
            }
            return
        }
        val micGranted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!micGranted) {
            _uiState.update {
                it.copy(micErrorMessage = "Microphone permission is required for Live Mic AI Check.")
            }
            return
        }

        stopRequested = false
        _uiState.update {
            it.copy(
                isMicListening = true,
                isMicProcessing = false,
                micErrorMessage = null,
                micStatusMessage = "Listening... speak a scam phrase like 'Share your OTP for KYC'"
            )
        }

        micJob = viewModelScope.launch(Dispatchers.IO) {
            val initResult = speechBackend.initialize()
            if (initResult.isFailure) {
                _uiState.update {
                    it.copy(
                        isMicListening = false,
                        micErrorMessage = initResult.exceptionOrNull()?.message
                            ?: "Offline Whisper model failed to initialize."
                    )
                }
                return@launch
            }

            var vad: VadSegmenter? = null
            var recorder: AudioRecord? = null
            val rawShortBuf = ShortArray(1024)
            val fallbackSamples = ArrayList<Float>(16_000 * 12)
            val capturedSegments = mutableListOf<String>()

            try {
                vad = speechBackend.createVadSegmenter()
                val minBuf = AudioRecord.getMinBufferSize(
                    16_000,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                ).coerceAtLeast(4096)

                val rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    16_000,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf * 2
                )
                recorder = rec
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    _uiState.update {
                        it.copy(
                            isMicListening = false,
                            micErrorMessage = "Could not open microphone audio stream."
                        )
                    }
                    return@launch
                }

                rec.startRecording()
                val startedMs = System.currentTimeMillis()
                while (isActive && !stopRequested && System.currentTimeMillis() - startedMs < 15_000L) {
                    val read = rec.read(rawShortBuf, 0, rawShortBuf.size)
                    if (read <= 0) continue

                    val floats = FloatArray(read) { idx -> rawShortBuf[idx] / 32768.0f }
                    for (s in floats) {
                        if (fallbackSamples.size < 16_000 * 12) fallbackSamples.add(s)
                    }

                    val vadSegments = vad.acceptSamples(floats)
                    for (seg in vadSegments) {
                        val decoded = speechBackend.transcribe(seg).getOrNull()
                        val text = decoded?.text?.trim().orEmpty()
                        if (text.isNotBlank()) {
                            capturedSegments.add(text)
                            val combined = capturedSegments.joinToString(" ")
                            applyTranscribedText(combined, decoded?.inferenceLatencyMs)
                        }
                    }
                }

                _uiState.update {
                    it.copy(
                        isMicListening = false,
                        isMicProcessing = true,
                        micStatusMessage = "Running offline Whisper Tiny INT8..."
                    )
                }

                val flushed = vad.flush()
                for (seg in flushed) {
                    val decoded = speechBackend.transcribe(seg).getOrNull()
                    val text = decoded?.text?.trim().orEmpty()
                    if (text.isNotBlank()) {
                        capturedSegments.add(text)
                    }
                }

                var finalLatencyMs: Long? = null
                if (capturedSegments.isEmpty() && fallbackSamples.size >= 4_000) {
                    val decoded = speechBackend.transcribe(fallbackSamples.toFloatArray()).getOrNull()
                    val text = decoded?.text?.trim().orEmpty()
                    finalLatencyMs = decoded?.inferenceLatencyMs
                    if (text.isNotBlank()) {
                        capturedSegments.add(text)
                    }
                }

                val finalTranscript = capturedSegments.joinToString(" ").trim()
                if (finalTranscript.isBlank()) {
                    _uiState.update {
                        it.copy(
                            isMicListening = false,
                            isMicProcessing = false,
                            micStatusMessage = "No clear speech detected — speak closer to the mic and try again."
                        )
                    }
                } else {
                    applyTranscribedText(finalTranscript, finalLatencyMs)
                    _uiState.update {
                        it.copy(
                            isMicListening = false,
                            isMicProcessing = false,
                            micStatusMessage = "Transcribed offline via Whisper Tiny INT8."
                        )
                    }
                }
            } catch (t: Throwable) {
                _uiState.update {
                    it.copy(
                        isMicListening = false,
                        isMicProcessing = false,
                        micErrorMessage = "Mic check error: ${t.message}"
                    )
                }
            } finally {
                fallbackSamples.clear()
                rawShortBuf.fill(0)
                runCatching { recorder?.stop() }
                runCatching { recorder?.release() }
                runCatching { vad?.release() }
            }
        }
    }

    fun stopLiveMicCheck() {
        stopRequested = true
    }

    private fun applyTranscribedText(transcript: String, latencyMs: Long?) {
        _uiState.update {
            it.copy(
                speaker = "CALLER",
                transcriptInput = transcript,
                lastMicLatencyMs = latencyMs ?: it.lastMicLatencyMs
            )
        }
        runLocalAnalysis(saveToHistory = true, notifyOnRisk = true)
    }

    override fun onCleared() {
        stopRequested = true
        micJob?.cancel()
        super.onCleared()
    }

    fun runLocalAnalysis(saveToHistory: Boolean = false, notifyOnRisk: Boolean = false) {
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

        if (notifyOnRisk && assessment.shouldAlert) {
            alertNotificationManager.showLiveScamNotification(
                headline = assessment.headline,
                category = categoryName,
                reason = assessment.reason,
                level = assessment.threatLevel
            )
        }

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
