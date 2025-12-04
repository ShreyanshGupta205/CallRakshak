package com.scamshield.app.detection

import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.abs

/**
 * Score fusion algorithm combining LLM and pattern matching scores.
 *
 * Fusion Logic:
 * - If both LLM and pattern score > 0.5: boost final score
 * - Default weight: LLM 70%, Pattern 30%
 * - Fallback to pattern-only if LLM fails/times out
 * - Agreement bonus when both methods agree
 *
 * Confidence calculation based on method agreement.
 */
@Singleton
class ScoreFusion @Inject constructor() {

    /**
     * Fuse LLM and pattern scores into final assessment.
     */
    fun fuse(llmResult: LlmResult?, patternResult: PatternResult): FusionResult {
        // If LLM failed or is unavailable, use pattern only
        if (llmResult == null || !llmResult.isValid) {
            return patternOnlyResult(patternResult)
        }

        val llmScore = llmResult.threatScore
        val patternScore = patternResult.score

        // Calculate base weighted score
        val baseScore = (llmScore * LLM_WEIGHT) + (patternScore * PATTERN_WEIGHT)

        // Apply agreement bonus/adjustment
        val (finalScore, confidence) = calculateFinalScoreWithConfidence(
            llmScore,
            patternScore,
            baseScore
        )

        return FusionResult(
            finalScore = finalScore.coerceIn(0f, 1f),
            llmScore = llmScore,
            patternScore = patternScore,
            confidence = confidence,
            usedLlm = true,
            usedPattern = true
        )
    }

    /**
     * Calculate final score with agreement-based adjustments.
     */
    private fun calculateFinalScoreWithConfidence(
        llmScore: Float,
        patternScore: Float,
        baseScore: Float
    ): Pair<Float, Confidence> {
        val scoreDifference = abs(llmScore - patternScore)

        return when {
            // Both high (>0.5) - apply bonus
            llmScore > HIGH_THREAT_THRESHOLD && patternScore > HIGH_THREAT_THRESHOLD -> {
                val boosted = maxOf(llmScore, patternScore) + AGREEMENT_BONUS
                Pair(boosted, Confidence.HIGH)
            }

            // Both low (<0.3) - high confidence safe
            llmScore < LOW_THREAT_THRESHOLD && patternScore < LOW_THREAT_THRESHOLD -> {
                Pair(baseScore, Confidence.HIGH)
            }

            // Strong agreement (difference < 0.2)
            scoreDifference < STRONG_AGREEMENT_THRESHOLD -> {
                Pair(baseScore, Confidence.HIGH)
            }

            // Moderate agreement (difference 0.2-0.4)
            scoreDifference < MODERATE_AGREEMENT_THRESHOLD -> {
                Pair(baseScore, Confidence.MEDIUM)
            }

            // Large disagreement (difference > 0.4)
            else -> {
                // Weight more heavily toward the higher score for safety
                val cautionScore = maxOf(llmScore, patternScore) * 0.8f + baseScore * 0.2f
                Pair(cautionScore, Confidence.LOW)
            }
        }
    }

    /**
     * Pattern-only result when LLM is unavailable.
     */
    private fun patternOnlyResult(patternResult: PatternResult): FusionResult {
        return FusionResult(
            finalScore = patternResult.score,
            llmScore = 0f,
            patternScore = patternResult.score,
            confidence = if (patternResult.score > 0.5f) Confidence.MEDIUM else Confidence.LOW,
            usedLlm = false,
            usedPattern = true
        )
    }

    /**
     * Quick fusion for simple cases.
     */
    fun quickFuse(llmScore: Float?, patternScore: Float): Float {
        if (llmScore == null) return patternScore

        val baseScore = (llmScore * LLM_WEIGHT) + (patternScore * PATTERN_WEIGHT)

        // Apply bonus if both are high
        return if (llmScore > HIGH_THREAT_THRESHOLD && patternScore > HIGH_THREAT_THRESHOLD) {
            minOf(maxOf(llmScore, patternScore) + AGREEMENT_BONUS, 1.0f)
        } else {
            baseScore
        }
    }

    companion object {
        // Weight configuration
        const val LLM_WEIGHT = 0.70f
        const val PATTERN_WEIGHT = 0.30f

        // Thresholds
        const val HIGH_THREAT_THRESHOLD = 0.5f
        const val LOW_THREAT_THRESHOLD = 0.3f

        // Agreement thresholds
        const val STRONG_AGREEMENT_THRESHOLD = 0.2f
        const val MODERATE_AGREEMENT_THRESHOLD = 0.4f

        // Bonus for strong agreement on high threat
        const val AGREEMENT_BONUS = 0.1f
    }
}

/**
 * Result of score fusion.
 */
data class FusionResult(
    val finalScore: Float,
    val llmScore: Float,
    val patternScore: Float,
    val confidence: Confidence,
    val usedLlm: Boolean,
    val usedPattern: Boolean
) {
    /**
     * Whether both methods were used.
     */
    val usedBothMethods: Boolean
        get() = usedLlm && usedPattern

    /**
     * Description of confidence level.
     */
    val confidenceDescription: String
        get() = when (confidence) {
            Confidence.HIGH -> "Both analysis methods agree"
            Confidence.MEDIUM -> "Methods partially agree"
            Confidence.LOW -> "Methods disagree - using cautious estimate"
        }
}
