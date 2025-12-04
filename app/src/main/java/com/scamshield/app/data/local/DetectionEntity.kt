package com.scamshield.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.scamshield.app.model.Detection
import com.scamshield.app.model.ScamType
import com.scamshield.app.model.ThreatLevel

/**
 * Room entity for storing detection history locally.
 * All data stays on-device - no cloud sync.
 */
@Entity(tableName = "detections")
data class DetectionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val phoneNumber: String?,
    val timestamp: Long,
    val threatLevel: String,
    val scamType: String,
    val confidenceScore: Float,
    val transcript: String,
    val llmAnalysis: String,
    val detectedPatterns: String, // JSON array stored as string
    val callDurationSeconds: Int,
    val wasBlocked: Boolean,
    val userMarkedSafe: Boolean = false
) {
    /**
     * Convert entity to domain model.
     */
    fun toDetection(): Detection = Detection(
        id = id,
        phoneNumber = phoneNumber,
        timestamp = timestamp,
        threatLevel = ThreatLevel.valueOf(threatLevel),
        scamType = ScamType.valueOf(scamType),
        confidenceScore = confidenceScore,
        transcript = transcript,
        llmAnalysis = llmAnalysis,
        detectedPatterns = detectedPatterns.split(PATTERN_DELIMITER).filter { it.isNotBlank() },
        callDurationSeconds = callDurationSeconds,
        wasBlocked = wasBlocked,
        userMarkedSafe = userMarkedSafe
    )

    companion object {
        private const val PATTERN_DELIMITER = "|||"

        /**
         * Convert domain model to entity for storage.
         */
        fun fromDetection(detection: Detection): DetectionEntity = DetectionEntity(
            id = detection.id,
            phoneNumber = detection.phoneNumber,
            timestamp = detection.timestamp,
            threatLevel = detection.threatLevel.name,
            scamType = detection.scamType.name,
            confidenceScore = detection.confidenceScore,
            transcript = detection.transcript,
            llmAnalysis = detection.llmAnalysis,
            detectedPatterns = detection.detectedPatterns.joinToString(PATTERN_DELIMITER),
            callDurationSeconds = detection.callDurationSeconds,
            wasBlocked = detection.wasBlocked,
            userMarkedSafe = detection.userMarkedSafe
        )
    }
}
