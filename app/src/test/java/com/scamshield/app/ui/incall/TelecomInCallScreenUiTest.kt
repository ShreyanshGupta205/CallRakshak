package com.scamshield.app.ui.incall

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.scamshield.app.telecom.TelecomCallState
import com.scamshield.app.telecom.TelecomCallUiModel
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class TelecomInCallScreenUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun incomingRingingCall_rendersCallerAndWiresAcceptReject() {
        var acceptedId: String? = null
        var rejectedId: String? = null

        val ringing = TelecomCallUiModel(
            callId = "tc-10",
            phoneNumber = "+919811122233",
            contactName = "Mom",
            isSavedContact = true,
            state = TelecomCallState.RINGING,
            directionIncoming = true
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                TelecomInCallScreen(
                    ringingCall = ringing,
                    primaryCall = ringing,
                    totalCallCount = 1,
                    onAcceptCall = { acceptedId = it },
                    onRejectCall = { rejectedId = it },
                    onDisconnectCall = {},
                    onCloseUi = {}
                )
            }
        }

        composeRule.onNodeWithText("INCOMING PHONE CALL").assertIsDisplayed()
        composeRule.onNodeWithText("Mom").assertIsDisplayed()
        composeRule.onNodeWithText("+919811122233").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE CONVERSATION ANALYSIS UNAVAILABLE").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Accept").performClick()
        assertEquals("tc-10", acceptedId)

        composeRule.onNodeWithContentDescription("Decline").performClick()
        assertEquals("tc-10", rejectedId)
    }

    @Test
    fun activeCellularCall_showsCellularDisclaimerAndEndCall() {
        var disconnectedId: String? = null

        val active = TelecomCallUiModel(
            callId = "tc-11",
            phoneNumber = "+919900112233",
            state = TelecomCallState.ACTIVE,
            directionIncoming = true,
            connectTimeMillis = System.currentTimeMillis() - 5_000L
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                TelecomInCallScreen(
                    ringingCall = null,
                    primaryCall = active,
                    totalCallCount = 1,
                    onAcceptCall = {},
                    onRejectCall = {},
                    onDisconnectCall = { disconnectedId = it },
                    onCloseUi = {}
                )
            }
        }

        composeRule.onNodeWithText("CONNECTED").assertIsDisplayed()
        composeRule.onNodeWithText("CELLULAR CALL ACTIVE").assertIsDisplayed()
        composeRule.onNodeWithText("LIVE CONVERSATION ANALYSIS UNAVAILABLE").assertIsDisplayed()

        composeRule.onNodeWithContentDescription("End Call").performClick()
        assertEquals("tc-11", disconnectedId)
    }

    @Test
    fun activeCellularCall_midCallScamAssistFlagsOtpAndEndsCall() {
        var reportedCallId: String? = null
        var reportedNumber: String? = null

        val active = TelecomCallUiModel(
            callId = "tc-assist",
            phoneNumber = "+919988776655",
            state = TelecomCallState.ACTIVE,
            directionIncoming = true,
            connectTimeMillis = System.currentTimeMillis() - 3_000L
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                TelecomInCallScreen(
                    ringingCall = null,
                    primaryCall = active,
                    totalCallCount = 1,
                    onAcceptCall = {},
                    onRejectCall = {},
                    onDisconnectCall = {},
                    onReportSpamAndDisconnect = { callId, number, _ ->
                        reportedCallId = callId
                        reportedNumber = number
                    },
                    onCloseUi = {}
                )
            }
        }

        composeRule.onNodeWithText("Check What Caller Asked").performClick()
        composeRule.onNodeWithText("Mid-Call Scam Check").assertIsDisplayed()
        composeRule.onNodeWithText("OTP / PIN").performClick()
        composeRule.onNodeWithText("End Call & Flag Spam").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("End Call & Flag Spam").performClick()

        assertEquals("tc-assist", reportedCallId)
        assertEquals("+919988776655", reportedNumber)
    }
}
