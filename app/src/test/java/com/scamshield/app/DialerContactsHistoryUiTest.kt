package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.CallHistoryType
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.telecom.OutgoingCallResult
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class DialerContactsHistoryUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dialPad_entersDigitsAndPlacesCall() {
        var placedNumber: String? = null
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dialer.route,
                    onPlaceOutgoingCall = { num, _ ->
                        placedNumber = num
                        OutgoingCallResult.Placed(num)
                    }
                )
            }
        }

        composeRule.onNodeWithText("9").performScrollTo().performClick()
        composeRule.onNodeWithText("8").performClick()
        composeRule.onNodeWithText("7").performClick()
        composeRule.onNodeWithContentDescription("Place Cellular Call").performScrollTo().performClick()
        assertEquals("987", placedNumber)
    }

    @Test
    fun contactsAndCallHistory_renderRealRecordsAndTriggerActions() {
        var calledNumber: String? = null
        val sampleContacts = listOf(
            DeviceContact(id = "c1", displayName = "Ananya Verma", primaryNumber = "+919876500001")
        )
        val sampleHistory = listOf(
            CallHistoryEntry(
                id = 10L,
                phoneNumber = "+919876500002",
                cachedName = "Bank Official",
                presentationLabel = "+919876500002",
                type = CallHistoryType.MISSED,
                timestampMs = System.currentTimeMillis() - 60_000L,
                durationSeconds = 0L,
                photoUri = null
            )
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dashboard.route,
                    contacts = sampleContacts,
                    hasContactsPermission = true,
                    callHistoryEntries = sampleHistory,
                    hasCallLogPermission = true,
                    onPlaceOutgoingCall = { num, _ ->
                        calledNumber = num
                        OutgoingCallResult.Placed(num)
                    }
                )
            }
        }

        // Open Contacts from Dashboard
        composeRule.onNodeWithText("Contacts").performScrollTo().performClick()
        composeRule.onNodeWithText("Ananya Verma").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Call Ananya Verma").performClick()
        assertEquals("+919876500001", calledNumber)

        // Back -> Open Call History from Dashboard
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.onNodeWithText("Call History").performScrollTo().performClick()
        composeRule.onNodeWithText("Bank Official").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Return call").performClick()
        assertEquals("+919876500002", calledNumber)
    }
}
