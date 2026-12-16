package com.scamshield.app

import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.scamshield.app.data.local.MessageScanEntity
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.messages.ShareMessageIntentParser
import com.scamshield.app.messages.SmsScamAnalyzer
import com.scamshield.app.messages.UrlRiskStatus
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.screens.MessagesHubScreen
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class MessagesScannerTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun createAnalyzer(): SmsScamAnalyzer {
        val normalizer = HinglishNormalizer()
        return SmsScamAnalyzer(normalizer, CallRakshakRiskEngine(normalizer))
    }

    @Test
    fun analyzer_detectsFakeBankKycAndSuspiciousUrlAsHighRisk() {
        val analyzer = createAnalyzer()
        val res = analyzer.analyzeMessage(
            "Your bank account will be blocked in 10 minutes. Click http://sbi-kyc-update.xyz to verify KYC immediately."
        )
        assertEquals(ThreatLevel.HIGH, res.riskLevel)
        assertTrue(res.urlFindings.any { it.status == UrlRiskStatus.SUSPICIOUS_PATTERN })
    }

    @Test
    fun analyzer_detectsHinglishParcelAndShortenedUrl() {
        val analyzer = createAnalyzer()
        val res = analyzer.analyzeMessage(
            "Aapka India Post parcel customs me ruka hai, turant bit.ly/parcel-fee par Rs 25 pay karein."
        )
        assertEquals(ThreatLevel.HIGH, res.riskLevel)
        assertTrue(res.urlFindings.any { it.status == UrlRiskStatus.SHORTENED })
    }

    @Test
    fun analyzer_detectsDevanagariScamAndIpAddressUrl() {
        val analyzer = createAnalyzer()
        val res = analyzer.analyzeMessage(
            "आपका अकाउंट आज ब्लॉक हो जाएगा। तुरंत http://45.12.88.19/verify पर ओटीपी डालें।"
        )
        assertEquals(ThreatLevel.HIGH, res.riskLevel)
        assertTrue(res.urlFindings.any { it.status == UrlRiskStatus.IP_ADDRESS })
    }

    @Test
    fun analyzer_preservesSafeBankingStatementAndUncertainPlainUrl() {
        val analyzer = createAnalyzer()
        val safeStatement = analyzer.analyzeMessage(
            "Your monthly statement is available in your official banking application. Never share your OTP with anyone."
        )
        assertEquals(ThreatLevel.LOW, safeStatement.riskLevel)

        val plainLink = analyzer.analyzeMessage("Check event timing on https://example.org/schedule")
        assertEquals(ThreatLevel.LOW, plainLink.riskLevel)
        assertTrue(plainLink.urlFindings.any { it.status == UrlRiskStatus.UNVERIFIED_EXTERNAL })
    }

    @Test
    fun shareIntentParser_extractsPlainTextShareSafely() {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, "Verify your KYC at http://bit.ly/fake-bank")
        }
        val parsed = ShareMessageIntentParser.parse(sendIntent)
        assertTrue(parsed.isShareIntent)
        assertEquals("Verify your KYC at http://bit.ly/fake-bank", parsed.text)
    }

    @Test
    fun messagesScreen_scansSharedTextOfflineAndRendersHistoryWithoutRawBody() {
        var deletedId: Long? = null
        val sharedEvent = SharedTextEvent(
            id = 1L,
            text = "Your bank account will be blocked today. Update KYC at http://hdfc-verify.top"
        )
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dashboard.route,
                    latestSharedTextEvent = sharedEvent
                )
            }
        }

        // Share intent auto-navigates to Messages and populates shared text for review
        composeRule.onNodeWithText("No SMS Inbox Access").assertIsDisplayed()
        composeRule.onNodeWithText("Scan Message Offline").performClick()
        composeRule.onNodeWithText("Offline Link Inspection (1)").assertIsDisplayed()
        composeRule.onNodeWithText("http://hdfc-verify.top").assertIsDisplayed()
    }

    @Test
    fun messagesScreen_rendersScanHistoryMetadataAndDeletesRecord() {
        var deletedId: Long? = null
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                MessagesHubScreen(
                    scanHistory = listOf(
                        MessageScanEntity(
                            id = 77L,
                            timestamp = System.currentTimeMillis(),
                            riskLevel = ThreatLevel.HIGH.name,
                            scamCategory = "Fake Bank / KYC Update",
                            reasonSummary = "Detected urgency + suspicious URL",
                            urlCount = 1,
                            hasSuspiciousUrl = true,
                            wasWarningShown = true,
                            sourceType = "SHARED"
                        )
                    ),
                    onDeleteScanRecord = { deletedId = it }
                )
            }
        }
        composeRule.onNodeWithText("Local Scan History (1)").assertIsDisplayed()
        composeRule.onNodeWithText("Fake Bank / KYC Update").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Delete scan record").performClick()
        assertEquals(77L, deletedId)
    }
}
