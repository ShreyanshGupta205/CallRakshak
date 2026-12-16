package com.scamshield.app.ui.screens

import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.model.ThreatLevel

/**
 * Pure telemetry aggregate computed strictly from persisted local Room tables
 * (DetectionEntity & MessageScanEntity). Zero hardcoded or synthetic counters.
 */
data class ProtectionTelemetrySummary(
    val totalCallDetections: Int = 0,
    val highRiskCalls: Int = 0,
    val mediumRiskCalls: Int = 0,
    val lowOrSafeCalls: Int = 0,
    val totalMessageScans: Int = 0,
    val highRiskMessages: Int = 0,
    val mediumRiskMessages: Int = 0,
    val lowRiskMessages: Int = 0
)

fun buildProtectionTelemetry(
    detections: List<DetectionEntity>,
    messageScans: List<MessageScanEntity>
): ProtectionTelemetrySummary {
    var highCalls = 0
    var medCalls = 0
    var lowCalls = 0

    for (entry in detections) {
        if (entry.userMarkedSafe) {
            lowCalls++
            continue
        }
        val level = runCatching { ThreatLevel.valueOf(entry.threatLevel) }
            .getOrDefault(ThreatLevel.LOW)
        when (level) {
            ThreatLevel.CRITICAL, ThreatLevel.HIGH -> highCalls++
            ThreatLevel.MEDIUM -> medCalls++
            ThreatLevel.LOW, ThreatLevel.SAFE -> lowCalls++
        }
    }

    var highMsgs = 0
    var medMsgs = 0
    var lowMsgs = 0
    for (scan in messageScans) {
        val level = runCatching { ThreatLevel.valueOf(scan.riskLevel) }
            .getOrDefault(ThreatLevel.LOW)
        when (level) {
            ThreatLevel.CRITICAL, ThreatLevel.HIGH -> highMsgs++
            ThreatLevel.MEDIUM -> medMsgs++
            ThreatLevel.LOW, ThreatLevel.SAFE -> lowMsgs++
        }
    }

    return ProtectionTelemetrySummary(
        totalCallDetections = detections.size,
        highRiskCalls = highCalls,
        mediumRiskCalls = medCalls,
        lowOrSafeCalls = lowCalls,
        totalMessageScans = messageScans.size,
        highRiskMessages = highMsgs,
        mediumRiskMessages = medMsgs,
        lowRiskMessages = lowMsgs
    )
}
