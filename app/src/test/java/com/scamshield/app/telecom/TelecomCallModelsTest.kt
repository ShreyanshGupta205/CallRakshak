package com.scamshield.app.telecom

import android.telecom.Call
import android.telecom.TelecomManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TelecomCallModelsTest {

    @Test
    fun mapState_mapsAllAndroidTelecomStates() {
        assertEquals(TelecomCallState.RINGING, TelecomCallMapper.mapState(Call.STATE_RINGING))
        assertEquals(TelecomCallState.ACTIVE, TelecomCallMapper.mapState(Call.STATE_ACTIVE))
        assertEquals(TelecomCallState.HOLDING, TelecomCallMapper.mapState(Call.STATE_HOLDING))
        assertEquals(TelecomCallState.DIALING, TelecomCallMapper.mapState(Call.STATE_DIALING))
        assertEquals(TelecomCallState.CONNECTING, TelecomCallMapper.mapState(Call.STATE_CONNECTING))
        assertEquals(TelecomCallState.SELECT_PHONE_ACCOUNT, TelecomCallMapper.mapState(Call.STATE_SELECT_PHONE_ACCOUNT))
        assertEquals(TelecomCallState.DISCONNECTED, TelecomCallMapper.mapState(Call.STATE_DISCONNECTED))
    }

    @Test
    fun presentationLabel_respectsRestrictedAndPayphone() {
        assertEquals(
            "Private Number",
            TelecomCallMapper.presentationLabel(TelecomManager.PRESENTATION_RESTRICTED, "")
        )
        assertEquals(
            "Payphone",
            TelecomCallMapper.presentationLabel(TelecomManager.PRESENTATION_PAYPHONE, "")
        )
        assertEquals(
            "+919876543210",
            TelecomCallMapper.presentationLabel(TelecomManager.PRESENTATION_ALLOWED, "+919876543210")
        )
    }

    @Test
    fun uiModelTitles_preferContactNameThenPhoneNumber() {
        val savedContact = TelecomCallUiModel(
            callId = "tc-1",
            phoneNumber = "+919876543210",
            contactName = "Aarav Sharma",
            isSavedContact = true,
            state = TelecomCallState.RINGING
        )
        assertEquals("Aarav Sharma", savedContact.primaryTitle())
        assertEquals("+919876543210", savedContact.secondarySubtitle())

        val unsavedCaller = TelecomCallUiModel(
            callId = "tc-2",
            phoneNumber = "+911234567890",
            state = TelecomCallState.RINGING
        )
        assertEquals("+911234567890", unsavedCaller.primaryTitle())
        assertEquals("Unsaved number • Incoming Call", unsavedCaller.secondarySubtitle())
    }
}
