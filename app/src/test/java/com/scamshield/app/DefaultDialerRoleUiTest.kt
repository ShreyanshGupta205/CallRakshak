package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.scamshield.app.telecom.DefaultDialerRoleState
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
class DefaultDialerRoleUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun dialerScreen_showsPrefilledNumberAndRoleControls() {
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dialer.route,
                    dialPrefillNumber = "+919876543210",
                    openedFromDialIntent = true,
                    defaultDialerRoleState = DefaultDialerRoleState(
                        isRoleSupported = true,
                        isDefaultDialer = false,
                        currentDefaultDialerPackage = "com.google.android.dialer",
                        statusMessage = "Not set as Default Phone app"
                    )
                )
            }
        }

        composeRule.onNodeWithText("Phone Dialer").assertIsDisplayed()
        composeRule.onNodeWithText("Default Phone App Status").assertIsDisplayed()
        composeRule.onNodeWithText("Set as Default Phone App").assertIsDisplayed()
        composeRule.onNodeWithText("+919876543210").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun settingsScreen_showsDefaultPhoneAppSection() {
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Settings.route,
                    defaultDialerRoleState = DefaultDialerRoleState(
                        isRoleSupported = true,
                        isDefaultDialer = false,
                        isCallScreeningSupported = true,
                        isCallScreeningHeld = false,
                        statusMessage = "Not set as Default Phone app"
                    )
                )
            }
        }

        composeRule.onNodeWithText("Default Phone App").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Enable Caller ID & Spam Screening").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Open System Default Apps Settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
    }

    @Test
    fun dialerScreen_showsLockscreenCallAlertBannerAndMatchesLiveContacts() {
        var dialedNumber: String? = null
        val contacts = listOf(
            DeviceContact(id = "c1", displayName = "Priya Nair", primaryNumber = "+919876501234")
        )
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(
                    startDestination = Screen.Dialer.route,
                    dialPrefillNumber = "98765",
                    contacts = contacts,
                    defaultDialerRoleState = DefaultDialerRoleState(
                        isRoleSupported = true,
                        isDefaultDialer = true,
                        canUseFullScreenIntent = false,
                        statusMessage = "Default Phone active • Allow full-screen call alerts"
                    ),
                    onPlaceOutgoingCall = { num, _ ->
                        dialedNumber = num
                        OutgoingCallResult.Placed(num)
                    }
                )
            }
        }

        composeRule.onNodeWithText("Enable Lockscreen Incoming Call UI").assertIsDisplayed()
        composeRule.onNodeWithText("Priya Nair").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Call Priya Nair").performClick()
        assertEquals("+919876501234", dialedNumber)
    }
}
