package com.scamshield.app.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * Domain model representing a scam detection event.
 * Used throughout the app for displaying detection history and details.
 */
data class Detection(
    val id: Long = 0,
    val phoneNumber: String?,
    val timestamp: Long,
    val threatLevel: ThreatLevel,
    val scamType: ScamType,
    val confidenceScore: Float,
    val transcript: String,
    val llmAnalysis: String,
    val detectedPatterns: List<String>,
    val callDurationSeconds: Int,
    val wasBlocked: Boolean,
    val userMarkedSafe: Boolean = false
) {
    /**
     * Formatted date string for display (e.g., "Today at 2:30 PM").
     */
    val formattedDate: String
        get() {
            val dateTime = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(timestamp),
                ZoneId.systemDefault()
            )
            val now = LocalDateTime.now()

            return when {
                dateTime.toLocalDate() == now.toLocalDate() -> {
                    "Today at ${dateTime.format(timeFormatter)}"
                }
                dateTime.toLocalDate() == now.toLocalDate().minusDays(1) -> {
                    "Yesterday at ${dateTime.format(timeFormatter)}"
                }
                else -> {
                    dateTime.format(fullFormatter)
                }
            }
        }

    /**
     * Masked phone number for privacy (e.g., "***-***-1234").
     */
    val maskedPhoneNumber: String
        get() = phoneNumber?.let { number ->
            if (number.length >= 4) {
                "***-***-${number.takeLast(4)}"
            } else {
                "Unknown"
            }
        } ?: "Unknown Caller"

    /**
     * Short summary for list display.
     */
    val shortSummary: String
        get() = "${scamType.displayName} - ${threatLevel.displayName}"

    companion object {
        private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a")
        private val fullFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a")
    }
}
