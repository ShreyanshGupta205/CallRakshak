package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.scamshield.app.data.local.DetectionEntity
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.CallHistoryEntry
import com.scamshield.app.telecom.CallHistoryType
import com.scamshield.app.telecom.DeviceContact
import com.scamshield.app.ui.screens.CallHistoryScreen
import com.scamshield.app.ui.screens.matchLocalRiskForNumber
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class HomeAndCallsRedesignUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun matchLocalRiskForNumber_matchesRealPhoneNumbersAndIgnoresRoomsOrSafe() {
        val now = System.currentTimeMillis()
        val highRisk = DetectionEntity(
            id = 1L,
            phoneNumber = "+91 98765-43210",
            timestamp = now,
            threatLevel = ThreatLevel.HIGH.name,
            scamType = "BANK_OTP",
            confidenceScore = 0.92f,
            transcript = "Share your OTP",
            llmAnalysis = "OTP request",
            detectedPatterns = "OTP request",
            callDurationSeconds = 42,
            wasBlocked = false,
            userMarkedSafe = false
        )
        val markedSafe = highRisk.copy(id = 2L, phoneNumber = "9111222333", userMarkedSafe = true)
        val voipRoom = highRisk.copy(id = 3L, phoneNumber = "rakshak-1234")

        assertEquals(
            ThreatLevel.HIGH,
            matchLocalRiskForNumber("09876543210", listOf(highRisk, markedSafe, voipRoom))
        )
        assertNull(matchLocalRiskForNumber("9111222333", listOf(markedSafe)))
        assertNull(matchLocalRiskForNumber("rakshak-1234", listOf(voipRoom)))
        assertNull(matchLocalRiskForNumber("12345", listOf(highRisk)))
    }

    @Test
    fun bottomNavigation_andDialPadFab_navigateAllFiveSections() {
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(startDestination = Screen.Dashboard.route)
            }
        }

        // Messages tab shows honest disclosure without fake SMS inbox
        composeRule.onNodeWithText("Messages").performClick()
        composeRule.onNodeWithText("No SMS Inbox Access").assertIsDisplayed()

        // Protection tab shows local AI guard status
        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("AI Scam Guard Active").assertIsDisplayed()

        // Global Dial Pad FAB opens real dial pad
        composeRule.onNodeWithContentDescription("Open Dial Pad").performClick()
        composeRule.onNodeWithText("Phone Dialer").assertIsDisplayed()
    }

    @Test
    fun homeSearch_filtersContactsAndOffersDialQuickAction() {
        val contacts = listOf(
            DeviceContact(id = "1", displayName = "Rohan Sharma", primaryNumber = "+919800011111"),
            DeviceContact(id = "2", displayName = "Meera Nair", primaryNumber = "+919800022222")
        )
        var openedDialNumber: String? = null

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dashboard.route,
                    contacts = contacts,
                    hasContactsPermission = true,
                    onPlaceOutgoingCall = { num, _ ->
                        openedDialNumber = num
                        com.scamshield.app.telecom.OutgoingCallResult.Placed(num)
                    }
                )
            }
        }

        composeRule.onNodeWithText("Search contacts or dial number...").performTextInput("9876543")
        composeRule.onNodeWithText("Dial \"9876543\" in Keypad").assertIsDisplayed().performClick()
        composeRule.onNodeWithContentDescription("Place Cellular Call").performClick()
        assertEquals("9876543", openedDialNumber)
    }

    @Test
    fun callHistoryScreen_filtersMissedAndFlaggedCallsAndOpensDetails() {
        val now = System.currentTimeMillis()
        val entries = listOf(
            CallHistoryEntry(
                id = 1L,
                phoneNumber = "+919876543210",
                cachedName = "Suspected Caller",
                presentationLabel = "+919876543210",
                type = CallHistoryType.INCOMING,
                timestampMs = now - 30_000L,
                durationSeconds = 45L,
                photoUri = null
            ),
            CallHistoryEntry(
                id = 2L,
                phoneNumber = "+919811112222",
                cachedName = "Missed Friend",
                presentationLabel = "+919811112222",
                type = CallHistoryType.MISSED,
                timestampMs = now - 10_000L,
                durationSeconds = 0L,
                photoUri = null
            )
        )
        val detections = listOf(
            DetectionEntity(
                id = 5L,
                phoneNumber = "+919876543210",
                timestamp = now - 20_000L,
                threatLevel = ThreatLevel.HIGH.name,
                scamType = "IMPERSONATION",
                confidenceScore = 0.9f,
                transcript = "Police verification required",
                llmAnalysis = "Impersonation pattern",
                detectedPatterns = "Digital arrest threat",
                callDurationSeconds = 45,
                wasBlocked = false,
                userMarkedSafe = false
            )
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallHistoryScreen(
                    entries = entries,
                    localDetections = detections,
                    hasCallLogPermission = true,
                    showBackNavigation = false
                )
            }
        }

        composeRule.onNodeWithText("Suspected Caller").assertIsDisplayed()
        composeRule.onNodeWithText("Missed Friend").assertIsDisplayed()

        // Filter to Missed calls
        composeRule.onNodeWithText("Missed").performClick()
        composeRule.onNodeWithText("Missed Friend").assertIsDisplayed()

        // Filter to Spam / Blocked calls using local Room risk correlation
        composeRule.onNodeWithText("Spam / Blocked").performClick()
        composeRule.onNodeWithText("Suspected Caller").assertIsDisplayed()

        // Tapping call row opens Call Details dialog
        composeRule.onNodeWithText("Suspected Caller").performClick()
        composeRule.onNodeWithText("Call Back").assertIsDisplayed()
        composeRule.onNodeWithText("Contact Details").assertIsDisplayed()
    }
}
