package com.scamshield.app.model

/**
 * Complete threat assessment result from the scam detection engine.
 * Combines LLM analysis with pattern matching for comprehensive scoring.
 */
data class ThreatAssessment(
    val threatLevel: ThreatLevel,
    val scamType: ScamType,
    val confidenceScore: Float,
    val detectedPatterns: List<String>,
    val llmAnalysis: String,
    val riskIndicators: List<RiskIndicator>,
    val recommendation: String,
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Whether this assessment warrants showing an alert overlay.
     */
    val shouldShowAlert: Boolean
        get() = threatLevel >= ThreatLevel.MEDIUM

    /**
     * Whether this assessment is high confidence.
     */
    val isHighConfidence: Boolean
        get() = confidenceScore >= 0.75f
}

/**
 * Individual risk indicator detected in the call.
 */
data class RiskIndicator(
    val type: RiskIndicatorType,
    val phrase: String,
    val weight: Float
)

/**
 * Types of risk indicators to look for in transcripts.
 */
enum class RiskIndicatorType(
    val displayName: String,
    val baseWeight: Float
) {
    URGENCY(
        displayName = "Creates urgency",
        baseWeight = 0.3f
    ),
    THREAT(
        displayName = "Makes threats",
        baseWeight = 0.4f
    ),
    MONEY_REQUEST(
        displayName = "Asks for money",
        baseWeight = 0.5f
    ),
    PERSONAL_INFO(
        displayName = "Asks for personal info",
        baseWeight = 0.4f
    ),
    AUTHORITY_CLAIM(
        displayName = "Claims to be authority",
        baseWeight = 0.3f
    ),
    SECRECY(
        displayName = "Asks to keep secret",
        baseWeight = 0.5f
    ),
    UNUSUAL_PAYMENT(
        displayName = "Unusual payment method",
        baseWeight = 0.6f
    ),
    TOO_GOOD(
        displayName = "Too good to be true",
        baseWeight = 0.4f
    )
}
