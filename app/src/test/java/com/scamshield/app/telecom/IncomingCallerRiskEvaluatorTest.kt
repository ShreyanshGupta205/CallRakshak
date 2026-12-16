package com.scamshield.app.telecom

import android.telecom.Connection
import android.telecom.TelecomManager
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.scamshield.app.data.local.AppDatabase
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.ui.incall.TelecomInCallScreen
import com.scamshield.app.ui.theme.CallRakshakTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class IncomingCallerRiskEvaluatorTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun evaluator_flagsSpamReportedNumberAndClearsWhenMarkedSafe() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val evaluator = IncomingCallerRiskEvaluator(db.detectionDao())

        // Clean unsaved number has null risk
        val clean = evaluator.evaluateIncomingCall("+919800012345", isSavedContact = false)
        assertNull(clean.riskLevel)

        // User reports number as spam
        evaluator.reportNumberAsSpam("+919800012345")
        val flagged = evaluator.evaluateIncomingCall("09800012345", isSavedContact = false)
        assertEquals(ThreatLevel.HIGH, flagged.riskLevel)
        assertTrue(flagged.reason.orEmpty().contains("Spam"))

        // User marks safe -> risk cleared
        evaluator.markNumberSafe("+919800012345")
        val cleared = evaluator.evaluateIncomingCall("+919800012345", isSavedContact = false)
        assertNull(cleared.riskLevel)

        db.close()
    }

    @Test
    fun evaluator_detectsStirShakenFailureTelemarketer140AndRestrictedId() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val evaluator = IncomingCallerRiskEvaluator(db.detectionDao())

        val spoofed = evaluator.evaluateFromRecords(
            rawNumber = "+919900011223",
            detections = emptyList(),
            verificationStatus = Connection.VERIFICATION_STATUS_FAILED,
            isSavedContact = false
        )
        assertEquals(ThreatLevel.MEDIUM, spoofed.riskLevel)

        val telemarketer = evaluator.evaluateFromRecords(
            rawNumber = "+911409123456",
            detections = emptyList(),
            isSavedContact = false
        )
        assertEquals(ThreatLevel.MEDIUM, telemarketer.riskLevel)

        val restricted = evaluator.evaluateFromRecords(
            rawNumber = "",
            detections = emptyList(),
            presentation = TelecomManager.PRESENTATION_RESTRICTED
        )
        assertEquals(ThreatLevel.MEDIUM, restricted.riskLevel)

        val officialBfsi1600 = evaluator.evaluateFromRecords(
            rawNumber = "+911600123456",
            detections = emptyList(),
            isSavedContact = false
        )
        assertNull(officialBfsi1600.riskLevel)

        val unsavedInternational = evaluator.evaluateFromRecords(
            rawNumber = "+447700900123",
            detections = emptyList(),
            isSavedContact = false
        )
        assertEquals(ThreatLevel.MEDIUM, unsavedInternational.riskLevel)

        db.close()
    }

    @Test
    fun incomingCallScreen_displaysSuspectedSpamWarningBanner() {
        val ringingSpam = TelecomCallUiModel(
            callId = "tc-spam",
            phoneNumber = "+911409123456",
            state = TelecomCallState.RINGING,
            directionIncoming = true,
            spamRiskLevel = ThreatLevel.HIGH,
            spamReason = "Previously flagged as Spam / Scam on this device."
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                TelecomInCallScreen(
                    ringingCall = ringingSpam,
                    primaryCall = ringingSpam,
                    totalCallCount = 1,
                    onAcceptCall = {},
                    onRejectCall = {},
                    onDisconnectCall = {},
                    onCloseUi = {}
                )
            }
        }

        composeRule.onNodeWithText("SUSPECTED SPAM / SCAM CALLER").assertIsDisplayed()
        composeRule.onNodeWithText("Previously flagged as Spam / Scam on this device.").assertIsDisplayed()
    }
}
