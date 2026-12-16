package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.ui.theme.CallRakshakTheme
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
                        statusMessage = "Not set as Default Phone app"
                    )
                )
            }
        }

        composeRule.onNodeWithText("Default Phone App").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Open System Default Apps Settings").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
    }
}
