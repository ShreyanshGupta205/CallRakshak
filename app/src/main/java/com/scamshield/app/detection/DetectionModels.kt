package com.scamshield.app.detection

import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel

/**
 * Result from LLM analysis.
 */
data class LlmResult(
    val threatScore: Float,
    val scamType: ScamType?,
    val indicators: List<String>,
    val explanation: String,
    val recommendedAction: RecommendedAction,
    val rawResponse: String,
    val isValid: Boolean = true,
    val processingTimeMs: Long = 0
)

/**
 * Result from pattern matching.
 */
data class PatternResult(
    val score: Float,
    val matchedCategories: List<PatternCategory>,
    val matchedPatterns: List<MatchedPattern>,
    val processingTimeMs: Long = 0
)

/**
 * A single matched pattern.
 */
data class MatchedPattern(
    val category: String,
    val pattern: String,
    val matchedText: String,
    val weight: Float
)

/**
 * Pattern category for grouping related patterns.
 */
enum class PatternCategory(
    val displayName: String,
    val weight: Float
) {
    IMPERSONATION("Impersonation", 0.25f),
    URGENCY("Urgency Tactics", 0.20f),
    FINANCIAL_REQUEST("Financial Request", 0.30f),
    REMOTE_ACCESS("Remote Access", 0.25f),
    INFO_HARVESTING("Information Harvesting", 0.20f),
    SECRECY("Secrecy Request", 0.15f),
    EMOTIONAL("Emotional Manipulation", 0.15f)
}

/**
 * Recommended action based on threat assessment.
 */
enum class RecommendedAction(
    val displayText: String,
    val urgency: Int
) {
    SAFE("Continue normally", 0),
    CONTINUE_CAUTIOUSLY("Stay alert", 1),
    VERIFY_IDENTITY("Ask to verify who they are", 2),
    HANG_UP("End this call now", 3)
}

/**
 * Confidence level of the assessment.
 */
enum class Confidence(
    val displayText: String
) {
    LOW("Not very sure"),
    MEDIUM("Somewhat confident"),
    HIGH("Very confident")
}

/**
 * Complete threat assessment result.
 */
data class ThreatAssessment(
    val score: Float,
    val level: ThreatLevel,
    val scamType: ScamType?,
    val indicators: List<String>,
    val explanation: String,
    val action: RecommendedAction,
    val confidence: Confidence,
    val llmResult: LlmResult?,
    val patternResult: PatternResult?,
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Whether to show an alert to the user.
     */
    val shouldAlert: Boolean
        get() = level >= ThreatLevel.MEDIUM

    /**
     * Whether to show a full-screen alert.
     */
    val shouldShowFullAlert: Boolean
        get() = level >= ThreatLevel.HIGH

    /**
     * Simple message for elderly users.
     */
    val simpleMessage: String
        get() = when (level) {
            ThreatLevel.SAFE -> "This call seems safe"
            ThreatLevel.LOW -> "This call seems okay"
            ThreatLevel.MEDIUM -> "Be careful with this caller"
            ThreatLevel.HIGH -> "This might be a scam!"
            ThreatLevel.CRITICAL -> "DANGER! This is likely a scam!"
        }

    companion object {
        fun safe() = ThreatAssessment(
            score = 0f,
            level = ThreatLevel.SAFE,
            scamType = null,
            indicators = emptyList(),
            explanation = "No threats detected",
            action = RecommendedAction.SAFE,
            confidence = Confidence.HIGH,
            llmResult = null,
            patternResult = null
        )
    }
}

/**
 * State of the detection engine.
 */
enum class DetectionState {
    NOT_INITIALIZED,
    INITIALIZING,
    READY,
    ANALYZING,
    ERROR
}

/**
 * Error types for detection.
 */
sealed class DetectionError {
    data object ModelNotLoaded : DetectionError()
    data object InferenceTimeout : DetectionError()
    data object ParseError : DetectionError()
    data class Unknown(val message: String) : DetectionError()
}
