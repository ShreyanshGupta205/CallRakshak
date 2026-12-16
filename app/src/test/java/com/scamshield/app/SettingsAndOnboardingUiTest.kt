package com.scamshield.app

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.scamshield.app.permission.PermissionManager
import com.scamshield.app.telecom.DefaultDialerRoleState
import com.scamshield.app.ui.screens.OnboardingScreen
import com.scamshield.app.ui.screens.SettingsScreen
import com.scamshield.app.ui.theme.CallRakshakTheme
import com.scamshield.app.ui.theme.ThemePreference
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class SettingsAndOnboardingUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun settingsScreen_switchesThemeAndShowsLockscreenCallAlertOption() {
        var selectedTheme: ThemePreference? = null
        var openedPrivacy = false

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                SettingsScreen(
                    defaultDialerRoleState = DefaultDialerRoleState(
                        isRoleSupported = true,
                        isDefaultDialer = true,
                        canUseFullScreenIntent = false,
                        statusMessage = "Default Phone active • Allow full-screen call alerts"
                    ),
                    onThemePreferenceChange = { selectedTheme = it },
                    onOpenPrivacyCentre = { openedPrivacy = true }
                )
            }
        }

        composeRule.onNodeWithText("Enable Lockscreen Call Alerts").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Appearance & Theme").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Dark").performScrollTo().performClick()
        assertEquals(ThemePreference.DARK, selectedTheme)

        composeRule.onNodeWithText("Privacy Architecture & Data").performScrollTo().performClick()
        assertTrue(openedPrivacy)
    }

    @Test
    fun darkTheme_fullNavigationIntegrationSmokeTest() {
        composeRule.setContent {
            CallRakshakTheme(darkTheme = true) {
                CallRakshakNavHost(
                    startDestination = Screen.Dashboard.route,
                    hasCallLogPermission = true
                )
            }
        }

        composeRule.onNodeWithText("CallRakshak").assertIsDisplayed()
        composeRule.onNodeWithText("Calls").performClick()
        composeRule.onNodeWithText("All (0)").assertIsDisplayed()
        composeRule.onNodeWithText("Contacts").performClick()
        composeRule.onNodeWithText("Messages").performClick()
        composeRule.onNodeWithText("No SMS Inbox Access").assertIsDisplayed()
        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("AI Scam Guard Active").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open Dial Pad").performClick()
        composeRule.onNodeWithText("Phone Dialer").assertIsDisplayed()
    }

    @Test
    fun onboardingScreen_walksThroughTruthfulSetupSteps() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val permissionManager = PermissionManager(context)
        var completed = false

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                OnboardingScreen(
                    permissionManager = permissionManager,
                    defaultDialerRoleState = DefaultDialerRoleState(isRoleSupported = true, isDefaultDialer = false),
                    onComplete = { completed = true }
                )
            }
        }

        composeRule.onNodeWithText("Welcome to CallRakshak").assertIsDisplayed()
        composeRule.onNodeWithText("100% On-Device AI Privacy").assertIsDisplayed()
        composeRule.onNodeWithText("Get Started").performClick()

        composeRule.onNodeWithText("Phone State").assertIsDisplayed()
        composeRule.onNodeWithText("Microphone").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performScrollTo().performClick()

        composeRule.onNodeWithText("Set as Default Phone App").assertIsDisplayed()
        composeRule.onNodeWithText("Skip for Now").performScrollTo().performClick()

        composeRule.onNodeWithText("Call Alert Overlays").assertIsDisplayed()
        composeRule.onNodeWithText("Skip for Now").performScrollTo().performClick()

        composeRule.onNodeWithText("CallRakshak Ready").assertIsDisplayed()
        composeRule.onNodeWithText("Open CallRakshak").performScrollTo().performClick()
        assertTrue(completed)
    }
}
