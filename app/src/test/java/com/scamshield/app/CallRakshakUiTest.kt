package com.scamshield.app

import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.scamshield.app.ui.theme.CallRakshakTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h915dp-xxhdpi")
class CallRakshakUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun screenRoutes_encodeParametersSafely() {
        assertEquals("active_call/room%201/User%20A", Screen.ActiveCall.createRoute("room 1", "User A"))
        assertEquals("detection/42", Screen.DetectionDetail.createRoute(42L))
    }

    @Test
    fun homeDashboard_navigatesToStartCallActiveCallAndScamAlert() {
        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                CallRakshakNavHost(startDestination = Screen.Dashboard.route)
            }
        }

        // Home screen renders CallRakshak branding, 5-tab bottom nav, Dial Pad FAB & core call action
        composeRule.onNodeWithText("CallRakshak").assertIsDisplayed()
        composeRule.onNodeWithText("Home").assertIsDisplayed()
        composeRule.onNodeWithText("Calls").assertIsDisplayed()
        composeRule.onNodeWithText("Contacts").assertIsDisplayed()
        composeRule.onNodeWithText("Messages").assertIsDisplayed()
        composeRule.onNodeWithText("Protection").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Open Dial Pad").assertIsDisplayed()
        composeRule.onNodeWithText("Start / Join Protected Call").assertIsDisplayed()

        // Navigate Home -> Protection tab to verify Protection Hub links
        composeRule.onNodeWithText("Protection").performClick()
        composeRule.onNodeWithText("Demo Mode").assertIsDisplayed()
        composeRule.onNodeWithText("Scam Alert").assertIsDisplayed()
        composeRule.onNodeWithText("Privacy Centre").assertIsDisplayed()

        // Navigate back to Home -> Start Call
        composeRule.onNodeWithText("Home").performClick()
        composeRule.onNodeWithText("Start / Join Protected Call").performClick()
        composeRule.onNodeWithText("Start Protected Call").assertIsDisplayed()

        // Consent checkbox gates joining
        composeRule.onNodeWithText("Create & Enter Call").performScrollTo().assertIsEnabled()
        composeRule.onNodeWithText("I acknowledge on-device call protection is active").performScrollTo().performClick()
        composeRule.onNodeWithText("Create & Enter Call").assertIsNotEnabled()
        composeRule.onNodeWithText("I acknowledge on-device call protection is active").performClick()
        composeRule.onNodeWithText("Create & Enter Call").assertIsEnabled()

        // Navigate Start Call -> Active Call
        composeRule.onNodeWithText("Create & Enter Call").performClick()
        composeRule.onNodeWithText("Live Conversation Transcript").assertIsDisplayed()

        // Mute button toggles responsively
        composeRule.onNodeWithText("Mute").performClick()
        composeRule.onNodeWithText("Mic Muted").assertIsDisplayed()

        // Navigate Active Call -> Risk Status Screen
        composeRule.onNodeWithText("Risk Status").performClick()
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.onNodeWithText("NO ACTIVE SCAM ALERT").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("END CALL NOW").performScrollTo().assertIsDisplayed()

        // End call returns to Home Dashboard
        composeRule.onNodeWithText("END CALL NOW").performClick()
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.onNodeWithText("CallRakshak").assertIsDisplayed()

        // Navigate Home -> Settings and verify real settings UI
        composeRule.onNodeWithContentDescription("Settings").performClick()
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.onNodeWithText("On-Device AI Engine").assertIsDisplayed()
        composeRule.onNodeWithText("Calling Server Defaults").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Back").performClick()
        composeRule.mainClock.advanceTimeBy(1000L)
        composeRule.onNodeWithText("CallRakshak").assertIsDisplayed()
    }
}
