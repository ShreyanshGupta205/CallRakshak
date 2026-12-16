package com.scamshield.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Privacy-preserving Room entity for local message scan history.
 * Raw SMS / message bodies are NOT stored by default.
 */
@Entity(tableName = "message_scans")
data class MessageScanEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val timestamp: Long,
    val riskLevel: String,
    val scamCategory: String,
    val reasonSummary: String,
    val urlCount: Int,
    val hasSuspiciousUrl: Boolean,
    val wasWarningShown: Boolean,
    val sourceType: String
)
