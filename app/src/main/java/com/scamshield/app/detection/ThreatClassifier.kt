package com.scamshield.app.detection

import com.scamshield.app.model.RiskIndicator
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Classifies threat level based on fused scores.
 *
 * Threat Levels:
 * - SAFE (0.0-0.3): No action needed
 * - LOW (0.3-0.45): Continue with caution
 * - MEDIUM (0.45-0.6): Show subtle alert
 * - HIGH (0.6-0.8): Show warning alert
 * - CRITICAL (0.8-1.0): Full-screen danger alert
 *
 * Maps scores to appropriate user actions.
 */
@Singleton
class ThreatClassifier @Inject constructor() {

    /**
     * Classify threat level from fusion result.
     */
    fun classify(fusionResult: FusionResult): ClassificationResult {
        val level = scoreToLevel(fusionResult.finalScore)
        val action = levelToAction(level)

        return ClassificationResult(
            level = level,
            score = fusionResult.finalScore,
            confidence = fusionResult.confidence,
            action = action,
            shouldAlert = level >= ThreatLevel.MEDIUM,
            shouldShowFullAlert = level >= ThreatLevel.HIGH
        )
    }

    /**
     * Calculate threat level from combined scores.
     */
    fun calculateThreatLevel(
        llmScore: Float,
        patternScore: Float,
        riskIndicators: List<RiskIndicator>
    ): ThreatLevel {
        // Apply indicator boost
        val indicatorBoost = calculateIndicatorBoost(riskIndicators)
        val boostedScore = ((llmScore * 0.7f) + (patternScore * 0.3f) + indicatorBoost)
            .coerceIn(0f, 1f)

        return scoreToLevel(boostedScore)
    }

    /**
     * Calculate confidence score.
     */
    fun calculateConfidence(
        llmConfidence: Float,
        patternMatches: Int
    ): Float {
        // More pattern matches increase confidence
        val patternConfidence = when {
            patternMatches >= 5 -> 0.9f
            patternMatches >= 3 -> 0.7f
            patternMatches >= 1 -> 0.5f
            else -> 0.3f
        }

        // Combine LLM and pattern confidence
        return (llmConfidence * 0.6f + patternConfidence * 0.4f).coerceIn(0f, 1f)
    }

    /**
     * Convert score to threat level.
     */
    fun scoreToLevel(score: Float): ThreatLevel {
        return when {
            score >= CRITICAL_THRESHOLD -> ThreatLevel.CRITICAL
            score >= HIGH_THRESHOLD -> ThreatLevel.HIGH
            score >= MEDIUM_THRESHOLD -> ThreatLevel.MEDIUM
            score >= LOW_THRESHOLD -> ThreatLevel.LOW
            else -> ThreatLevel.SAFE
        }
    }

    /**
     * Get recommended action for threat level.
     */
    fun levelToAction(level: ThreatLevel): RecommendedAction {
        return when (level) {
            ThreatLevel.CRITICAL -> RecommendedAction.HANG_UP
            ThreatLevel.HIGH -> RecommendedAction.HANG_UP
            ThreatLevel.MEDIUM -> RecommendedAction.VERIFY_IDENTITY
            ThreatLevel.LOW -> RecommendedAction.CONTINUE_CAUTIOUSLY
            ThreatLevel.SAFE -> RecommendedAction.SAFE
        }
    }

    /**
     * Get user-friendly message for threat level.
     */
    fun getLevelMessage(level: ThreatLevel, scamType: ScamType?): String {
        val typeMessage = scamType?.let { " This looks like a ${it.displayName}." } ?: ""

        return when (level) {
            ThreatLevel.CRITICAL -> "DANGER! This is almost certainly a scam!$typeMessage HANG UP NOW!"
            ThreatLevel.HIGH -> "WARNING! This call is very suspicious.$typeMessage Consider ending this call."
            ThreatLevel.MEDIUM -> "Be careful with this caller.$typeMessage Ask them to verify who they are."
            ThreatLevel.LOW -> "This call seems mostly okay, but stay alert."
            ThreatLevel.SAFE -> "This call appears safe."
        }
    }

    /**
     * Get monitoring interval for threat level.
     */
    fun getMonitoringIntervalMs(level: ThreatLevel): Long {
        return when (level) {
            ThreatLevel.CRITICAL -> 1000L  // Check every second
            ThreatLevel.HIGH -> 2000L      // Check every 2 seconds
            ThreatLevel.MEDIUM -> 3000L    // Check every 3 seconds
            ThreatLevel.LOW -> 4000L       // Check every 4 seconds
            ThreatLevel.SAFE -> 5000L      // Standard 5 seconds
        }
    }

    private fun calculateIndicatorBoost(indicators: List<RiskIndicator>): Float {
        if (indicators.isEmpty()) return 0f

        // Sum up indicator weights
        val totalWeight = indicators.sumOf { it.weight.toDouble() }.toFloat()

        // Cap the boost at 0.2
        return minOf(totalWeight * 0.5f, 0.2f)
    }

    companion object {
        // Threshold configuration
        const val CRITICAL_THRESHOLD = 0.80f
        const val HIGH_THRESHOLD = 0.60f
        const val MEDIUM_THRESHOLD = 0.45f
        const val LOW_THRESHOLD = 0.30f
    }
}

/**
 * Result of threat classification.
 */
data class ClassificationResult(
    val level: ThreatLevel,
    val score: Float,
    val confidence: Confidence,
    val action: RecommendedAction,
    val shouldAlert: Boolean,
    val shouldShowFullAlert: Boolean
)
