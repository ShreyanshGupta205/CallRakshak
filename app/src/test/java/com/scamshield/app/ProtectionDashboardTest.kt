package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.speech.SpeechEngineStatus
import com.scamshield.app.ui.screens.ProtectionHubScreen
import com.scamshield.app.ui.screens.ScamAlertUiModel
import com.scamshield.app.ui.screens.buildProtectionTelemetry
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class ProtectionDashboardTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun buildProtectionTelemetry_aggregatesRealCallAndMessageCountsRespectingMarkedSafe() {
        val now = System.currentTimeMillis()
        val calls = listOf(
            DetectionEntity(
                id = 1L,
                phoneNumber = "+919876543210",
                timestamp = now,
                threatLevel = ThreatLevel.HIGH.name,
                scamType = "BANK_OTP",
                confidenceScore = 0.9f,
                transcript = "",
                llmAnalysis = "",
                detectedPatterns = "",
                callDurationSeconds = 20,
                wasBlocked = false,
                userMarkedSafe = false
            ),
            DetectionEntity(
                id = 2L,
                phoneNumber = "+919800011111",
                timestamp = now - 1000L,
                threatLevel = ThreatLevel.HIGH.name,
                scamType = "UNKNOWN",
                confidenceScore = 0.8f,
                transcript = "",
                llmAnalysis = "",
                detectedPatterns = "",
                callDurationSeconds = 15,
                wasBlocked = false,
                userMarkedSafe = true
            ),
            DetectionEntity(
                id = 3L,
                phoneNumber = null,
                timestamp = now - 2000L,
                threatLevel = ThreatLevel.MEDIUM.name,
                scamType = "FALSE_URGENCY",
                confidenceScore = 0.6f,
                transcript = "",
                llmAnalysis = "",
                detectedPatterns = "",
                callDurationSeconds = 30,
                wasBlocked = false,
                userMarkedSafe = false
            )
        )
        val scans = listOf(
            MessageScanEntity(1L, now, ThreatLevel.HIGH.name, "KYC", "reason", 1, true, true, "SHARED"),
            MessageScanEntity(2L, now, ThreatLevel.LOW.name, "Advisory", "safe", 0, false, false, "PASTED")
        )

        val summary = buildProtectionTelemetry(calls, scans)
        assertEquals(3, summary.totalCallDetections)
        assertEquals(1, summary.highRiskCalls)
        assertEquals(1, summary.mediumRiskCalls)
        assertEquals(1, summary.lowOrSafeCalls)
        assertEquals(2, summary.totalMessageScans)
        assertEquals(1, summary.highRiskMessages)
        assertEquals(0, summary.mediumRiskMessages)
        assertEquals(1, summary.lowRiskMessages)
    }

    @Test
    fun protectionHubScreen_showsRealMetricsAndOpensDetectionDetail() {
        var openedDetailId: Long? = null
        val detection = DetectionEntity(
            id = 42L,
            phoneNumber = "+919988776655",
            timestamp = System.currentTimeMillis(),
            threatLevel = ThreatLevel.HIGH.name,
            scamType = "DIGITAL_ARREST",
            confidenceScore = 0.94f,
            transcript = "",
            llmAnalysis = "Digital arrest impersonation",
            detectedPatterns = "Police impersonation",
            callDurationSeconds = 55,
            wasBlocked = true,
            userMarkedSafe = false
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                ProtectionHubScreen(
                    isProtectionEnabled = true,
                    detectionCount = 1,
                    latestThreatLevel = ThreatLevel.HIGH,
                    speechStatus = SpeechEngineStatus(
                        isInitialized = true,
                        lastInferenceLatencyMs = 420L
                    ),
                    engineReady = true,
                    localDetections = listOf(detection),
                    latestAlertModel = ScamAlertUiModel.noActiveAlert().copy(detectionLatencyMs = 1180L),
                    hasMicPermission = true,
                    isDefaultDialer = true,
                    onOpenDetectionDetail = { openedDetailId = it }
                )
            }
        }

        val listNode = composeRule.onNodeWithTag("protection_dashboard_list")
        composeRule.onNodeWithText("AI Scam Guard Active").assertIsDisplayed()
        listNode.performScrollToNode(hasText("On-Device AI & Latency Metrics"))
        composeRule.onNodeWithText("420 ms").assertIsDisplayed()
        composeRule.onNodeWithText("1180 ms (Target < 3000 ms)").assertIsDisplayed()
        listNode.performScrollToNode(hasText("Real Risk Distribution (Local DB)"))
        composeRule.onNodeWithText("Real Risk Distribution (Local DB)").assertIsDisplayed()
        listNode.performScrollToNode(hasText("DIGITAL_ARREST"))
        composeRule.onNodeWithText("DIGITAL_ARREST").performClick()
        assertEquals(42L, openedDetailId)
        listNode.performScrollToNode(hasText("Scam Safety Guidelines"))
        composeRule.onNodeWithText("Scam Safety Guidelines").assertIsDisplayed()
    }
}
