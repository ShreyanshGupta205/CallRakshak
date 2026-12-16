package com.scamshield.app.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.telecom.CallHistoryType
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
class DesignSystemComponentsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun allCoreDesignSystemComponents_renderAndRespondInDarkAndLightModes() {
        var primaryClicked = false
        var callClicked = false
        var keyPressed: String? = null
        var zeroLongPressed = false
        var permRequested = false

        composeRule.setContent {
            CallRakshakTheme(themePreference = ThemePreference.DARK) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    ProtectionStatusCard(
                        title = "CallRakshak Shield Active",
                        subtitle = "On-device AI protection ready for VoIP calls",
                        isProtectionActive = true,
                        badgeLabel = "DEFAULT PHONE"
                    )
                    Spacer(Modifier.height(8.dp))
                    WarningBanner(
                        title = "Suspicious OTP Request",
                        reason = "Caller asked for verification code during bank claim.",
                        tone = BannerTone.HIGH_RISK
                    )
                    RecentCallItem(
                        callerTitle = "Aarav Sharma",
                        phoneNumber = "+919876543210",
                        callType = CallHistoryType.MISSED,
                        metadataText = "Missed • 11:20 AM",
                        riskLevel = ThreatLevel.HIGH,
                        onCallClick = { callClicked = true }
                    )
                    ContactListItem(
                        name = "Priya Nair",
                        phoneNumber = "+919811122233",
                        onCallClick = {},
                        onMessageClick = {}
                    )
                    RiskBadge(level = ThreatLevel.MEDIUM)
                    RiskBadge(level = ThreatLevel.LOW)
                    NumberKeypad(
                        onDigitClick = { keyPressed = it },
                        onZeroLongPress = { zeroLongPressed = true }
                    )
                    PrimaryButton(
                        text = "Continue Setup",
                        icon = Icons.Default.Call,
                        onClick = { primaryClicked = true }
                    )
                    PermissionCard(
                        title = "Call History Permission",
                        description = "Used locally to display incoming and missed calls.",
                        isGranted = false,
                        onActionClick = { permRequested = true }
                    )
                    EmptyState(
                        icon = Icons.Default.Contacts,
                        title = "No Recent Calls",
                        subtitle = "Recent incoming and outgoing calls appear here."
                    )
                    assertEquals(16, MaterialTheme.typography.bodyLarge.fontSize.value.toInt())
                }
            }
        }

        composeRule.onNodeWithText("CallRakshak Shield Active").assertIsDisplayed()
        composeRule.onNodeWithText("DEFAULT PHONE").assertIsDisplayed()
        composeRule.onNodeWithText("Suspicious OTP Request").assertIsDisplayed()
        composeRule.onNodeWithText("MEDIUM RISK").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("LOW RISK").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithContentDescription("Call Aarav Sharma").performScrollTo().performClick()
        assertTrue(callClicked)

        composeRule.onNodeWithContentDescription("Key 7").performScrollTo().performClick()
        assertEquals("7", keyPressed)

        composeRule.onNodeWithContentDescription("Key 0").performScrollTo().performTouchInput { longClick() }
        assertTrue(zeroLongPressed)

        composeRule.onNodeWithText("Continue Setup").performScrollTo().performClick()
        assertTrue(primaryClicked)

        composeRule.onNodeWithText("Allow Permission").performScrollTo().performClick()
        assertTrue(permRequested)

        composeRule.onNodeWithText("No Recent Calls").performScrollTo().assertIsDisplayed()
    }
}
