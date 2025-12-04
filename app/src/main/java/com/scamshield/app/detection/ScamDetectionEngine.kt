package com.scamshield.app.detection

import android.util.Log
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.stt.ConversationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Main scam detection engine orchestrating all analysis components.
 *
 * Architecture:
 * - Receives ConversationContext every 5 seconds
 * - Runs LLM and Pattern analysis in parallel
 * - Fuses scores using weighted algorithm
 * - Classifies threat level
 * - Emits ThreatAssessment for alert system
 *
 * Fallback: If LLM fails, uses pattern-only matching.
 */
@Singleton
class ScamDetectionEngine @Inject constructor(
    private val llmAnalyzer: LlmAnalyzer,
    private val patternMatcher: PatternMatcher,
    private val scoreFusion: ScoreFusion,
    private val threatClassifier: ThreatClassifier
) {
    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())

    private val _state = MutableStateFlow(DetectionState.NOT_INITIALIZED)
    val state: StateFlow<DetectionState> = _state.asStateFlow()

    private val _assessments = MutableSharedFlow<ThreatAssessment>(extraBufferCapacity = 10)
    val assessments: SharedFlow<ThreatAssessment> = _assessments.asSharedFlow()

    private val _errors = MutableSharedFlow<DetectionError>(extraBufferCapacity = 5)
    val errors: SharedFlow<DetectionError> = _errors.asSharedFlow()

    // Track last assessment to detect escalation
    private var lastThreatLevel: ThreatLevel = ThreatLevel.SAFE

    /**
     * Initialize the detection engine.
     */
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        _state.value = DetectionState.INITIALIZING

        try {
            val llmReady = llmAnalyzer.initialize()

            if (!llmReady) {
                Log.w(TAG, "LLM initialization failed, will use pattern matching only")
            }

            _state.value = DetectionState.READY
            Log.i(TAG, "Detection engine initialized (LLM: $llmReady)")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize detection engine", e)
            _state.value = DetectionState.ERROR
            false
        }
    }

    /**
     * Analyze conversation context for scam indicators.
     * This is called every 5 seconds by the CallMonitorService.
     */
    suspend fun analyze(context: ConversationContext): ThreatAssessment {
        if (_state.value != DetectionState.READY) {
            Log.w(TAG, "Engine not ready, state: ${_state.value}")
            return ThreatAssessment.safe()
        }

        if (!context.hasSubstantialContent) {
            Log.v(TAG, "Not enough content to analyze")
            return ThreatAssessment.safe()
        }

        _state.value = DetectionState.ANALYZING

        return try {
            val assessment = performAnalysis(context)

            // Check for threat escalation
            if (assessment.level > lastThreatLevel) {
                Log.w(TAG, "Threat escalated: ${lastThreatLevel.name} -> ${assessment.level.name}")
            }
            lastThreatLevel = assessment.level

            // Emit assessment
            _assessments.emit(assessment)

            _state.value = DetectionState.READY
            assessment
        } catch (e: Exception) {
            Log.e(TAG, "Analysis error", e)
            _state.value = DetectionState.READY
            scope.launch { _errors.emit(DetectionError.Unknown(e.message ?: "Unknown")) }
            ThreatAssessment.safe()
        }
    }

    /**
     * Analyze transcript directly (for testing or simpler usage).
     */
    suspend fun analyzeTranscript(transcript: String): ThreatAssessment {
        val context = ConversationContext(
            timestamp = System.currentTimeMillis(),
            durationSeconds = 0,
            callerUtterances = emptyList(),
            userUtterances = emptyList(),
            combinedTranscript = transcript,
            averageConfidence = 0.8f,
            speakerSegments = 1
        )
        return analyze(context)
    }

    /**
     * Quick check for scam patterns (no LLM, fast).
     */
    fun quickCheck(transcript: String): Boolean {
        return patternMatcher.containsScamPatterns(transcript)
    }

    /**
     * Get current monitoring interval based on threat level.
     */
    fun getMonitoringIntervalMs(): Long {
        return threatClassifier.getMonitoringIntervalMs(lastThreatLevel)
    }

    /**
     * Reset threat tracking (new call).
     */
    fun reset() {
        lastThreatLevel = ThreatLevel.SAFE
    }

    /**
     * Shutdown and release resources.
     */
    fun shutdown() {
        llmAnalyzer.shutdown()
        _state.value = DetectionState.NOT_INITIALIZED
        Log.i(TAG, "Detection engine shut down")
    }

    private suspend fun performAnalysis(context: ConversationContext): ThreatAssessment {
        return withContext(Dispatchers.Default) {
            val startTime = System.currentTimeMillis()

            // Run LLM and Pattern analysis in parallel
            val llmDeferred = async {
                if (llmAnalyzer.isReady()) {
                    llmAnalyzer.analyze(context)
                } else {
                    null
                }
            }

            val patternDeferred = async {
                patternMatcher.analyze(context.combinedTranscript)
            }

            val llmResult = try {
                llmDeferred.await()
            } catch (e: Exception) {
                Log.e(TAG, "LLM analysis failed", e)
                null
            }

            val patternResult = patternDeferred.await()

            // Fuse scores
            val fusionResult = scoreFusion.fuse(llmResult, patternResult)

            // Classify threat
            val classification = threatClassifier.classify(fusionResult)

            // Determine scam type
            val scamType = determineScamType(llmResult, patternResult)

            // Build explanation
            val explanation = buildExplanation(llmResult, patternResult, classification)

            // Build indicators list
            val indicators = buildIndicatorsList(llmResult, patternResult)

            val processingTime = System.currentTimeMillis() - startTime
            Log.d(TAG, "Analysis completed in ${processingTime}ms, threat: ${classification.level}")

            ThreatAssessment(
                score = fusionResult.finalScore,
                level = classification.level,
                scamType = scamType,
                indicators = indicators,
                explanation = explanation,
                action = classification.action,
                confidence = fusionResult.confidence,
                llmResult = llmResult,
                patternResult = patternResult
            )
        }
    }

    private fun determineScamType(
        llmResult: LlmResult?,
        patternResult: PatternResult
    ): ScamType? {
        // Prefer LLM result if available
        llmResult?.scamType?.let { return it }

        // Fall back to pattern-based detection
        if (patternResult.matchedPatterns.isNotEmpty()) {
            return patternMatcher.detectScamType(
                patternResult.matchedPatterns.joinToString(" ") { it.matchedText }
            )
        }

        return null
    }

    private fun buildExplanation(
        llmResult: LlmResult?,
        patternResult: PatternResult,
        classification: ClassificationResult
    ): String {
        // Use LLM explanation if available and valid
        if (llmResult?.isValid == true && llmResult.explanation.isNotBlank()) {
            return llmResult.explanation
        }

        // Build explanation from pattern results
        if (patternResult.matchedPatterns.isNotEmpty()) {
            return patternMatcher.getExplanation(patternResult)
        }

        // Default message based on threat level
        return threatClassifier.getLevelMessage(classification.level, null)
    }

    private fun buildIndicatorsList(
        llmResult: LlmResult?,
        patternResult: PatternResult
    ): List<String> {
        val indicators = mutableListOf<String>()

        // Add LLM indicators
        llmResult?.indicators?.let { indicators.addAll(it) }

        // Add pattern indicators
        patternResult.matchedPatterns.forEach { match ->
            indicators.add(match.pattern)
        }

        return indicators.distinct().take(10) // Limit to top 10
    }

    companion object {
        private const val TAG = "ScamDetectionEngine"
    }
}
