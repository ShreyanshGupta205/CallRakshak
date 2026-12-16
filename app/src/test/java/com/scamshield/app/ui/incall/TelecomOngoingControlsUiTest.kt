package com.scamshield.app.ui.incall

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.scamshield.app.telecom.TelecomAudioEndpoint
import com.scamshield.app.telecom.TelecomAudioEndpointType
import com.scamshield.app.telecom.TelecomAudioState
import com.scamshield.app.telecom.TelecomCallState
import com.scamshield.app.telecom.TelecomCallUiModel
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
class TelecomOngoingControlsUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun ongoingControls_muteHoldDtmfBluetoothAndCallWaitingWork() {
        var muteClicked = false
        var holdCallId: String? = null
        var selectedEndpoint: String? = null
        var dtmfPlayed: Char? = null
        var acceptedWaitingId: String? = null
        var swapped = false

        val active = TelecomCallUiModel(
            callId = "tc-1",
            phoneNumber = "+919876543210",
            contactName = "Rohan",
            isSavedContact = true,
            state = TelecomCallState.ACTIVE,
            connectTimeMillis = System.currentTimeMillis() - 10_000L,
            canHold = true,
            canMergeConference = false
        )
        val held = TelecomCallUiModel(
            callId = "tc-2",
            phoneNumber = "+919111222333",
            contactName = "Office",
            isSavedContact = true,
            state = TelecomCallState.HOLDING,
            canHold = true
        )
        val waiting = TelecomCallUiModel(
            callId = "tc-3",
            phoneNumber = "+919988776655",
            state = TelecomCallState.RINGING,
            directionIncoming = true
        )

        val audioState = TelecomAudioState(
            isMuted = false,
            activeEndpoint = TelecomAudioEndpoint("ep-ear", "Earpiece", TelecomAudioEndpointType.EARPIECE),
            availableEndpoints = listOf(
                TelecomAudioEndpoint("ep-ear", "Earpiece", TelecomAudioEndpointType.EARPIECE),
                TelecomAudioEndpoint("ep-spk", "Speaker", TelecomAudioEndpointType.SPEAKER),
                TelecomAudioEndpoint("ep-bt", "Pixel Buds", TelecomAudioEndpointType.BLUETOOTH)
            )
        )

        composeRule.setContent {
            CallRakshakTheme(darkTheme = false) {
                TelecomInCallScreen(
                    ringingCall = waiting,
                    primaryCall = active,
                    heldCall = held,
                    totalCallCount = 3,
                    audioState = audioState,
                    onAcceptCall = { acceptedWaitingId = it },
                    onRejectCall = {},
                    onDisconnectCall = {},
                    onToggleMute = { muteClicked = true },
                    onSelectAudioEndpoint = { selectedEndpoint = it },
                    onToggleHold = { holdCallId = it },
                    onSwapCalls = { swapped = true },
                    onPlayDtmf = { _, digit -> dtmfPlayed = digit },
                    onCloseUi = {}
                )
            }
        }

        // Call waiting & held banners
        composeRule.onNodeWithText("CALL WAITING • +919988776655").assertIsDisplayed()
        composeRule.onNodeWithText("ON HOLD").assertIsDisplayed()
        composeRule.onNodeWithText("Hold & Answer").performClick()
        assertEquals("tc-3", acceptedWaitingId)

        // Swap button
        composeRule.onNodeWithContentDescription("Swap").performClick()
        assertTrue(swapped)

        // Mute and Hold controls
        composeRule.onNodeWithContentDescription("Mute").performClick()
        assertTrue(muteClicked)

        composeRule.onNodeWithContentDescription("Hold").performClick()
        assertEquals("tc-1", holdCallId)

        // Audio endpoint chooser opens when Bluetooth + Speaker + Earpiece available
        composeRule.onNodeWithText("Earpiece").performClick()
        composeRule.onNodeWithText("Select Audio Output").assertIsDisplayed()
        composeRule.onNodeWithText("Pixel Buds").performClick()
        assertEquals("ep-bt", selectedEndpoint)

        // DTMF keypad opens and sends digits
        composeRule.onNodeWithContentDescription("Keypad").performClick()
        composeRule.onNodeWithText("5").performClick()
        assertEquals('5', dtmfPlayed)
    }
}
