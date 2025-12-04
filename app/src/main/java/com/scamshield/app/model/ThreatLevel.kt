package com.scamshield.app.model

/**
 * Threat level classification for detected calls.
 * Uses simple, clear language suitable for elderly users.
 */
enum class ThreatLevel(
    val score: Int,
    val displayName: String,
    val description: String
) {
    SAFE(
        score = 0,
        displayName = "Safe",
        description = "This call looks safe"
    ),
    LOW(
        score = 25,
        displayName = "Low Risk",
        description = "Probably safe, but stay alert"
    ),
    MEDIUM(
        score = 50,
        displayName = "Be Careful",
        description = "This might be a scam"
    ),
    HIGH(
        score = 75,
        displayName = "Warning",
        description = "This is likely a scam"
    ),
    CRITICAL(
        score = 100,
        displayName = "DANGER",
        description = "This is almost certainly a scam!"
    );

    companion object {
        fun fromScore(score: Int): ThreatLevel = when {
            score >= 90 -> CRITICAL
            score >= 70 -> HIGH
            score >= 45 -> MEDIUM
            score >= 20 -> LOW
            else -> SAFE
        }
    }
}
