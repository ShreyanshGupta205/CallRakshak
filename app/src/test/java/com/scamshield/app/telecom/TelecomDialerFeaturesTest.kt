package com.scamshield.app.telecom

import android.content.Context
import android.provider.CallLog
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TelecomDialerFeaturesTest {

    @Test
    fun outgoingCallManager_detectsEmergencyNumbersAndHandsOffSafely() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val manager = TelecomOutgoingCallManager(context)

        assertTrue(manager.isEmergencyNumber("112"))
        assertTrue(manager.isEmergencyNumber("911"))
        assertTrue(manager.isEmergencyNumber("100"))
        assertFalse(manager.isEmergencyNumber("+919876543210"))

        val emergencyResult = manager.placeOutgoingCall("112")
        assertTrue(emergencyResult is OutgoingCallResult.EmergencyHandoff)

        val emptyResult = manager.placeOutgoingCall("   ")
        assertTrue(emptyResult is OutgoingCallResult.Failure)
    }

    @Test
    fun callLogMapper_mapsTypesAndFormatsDurationCorrectly() {
        assertEquals(CallHistoryType.INCOMING, CallLogMapper.mapCallType(CallLog.Calls.INCOMING_TYPE))
        assertEquals(CallHistoryType.OUTGOING, CallLogMapper.mapCallType(CallLog.Calls.OUTGOING_TYPE))
        assertEquals(CallHistoryType.MISSED, CallLogMapper.mapCallType(CallLog.Calls.MISSED_TYPE))
        assertEquals(CallHistoryType.REJECTED, CallLogMapper.mapCallType(CallLog.Calls.REJECTED_TYPE))
        assertEquals(CallHistoryType.BLOCKED, CallLogMapper.mapCallType(CallLog.Calls.BLOCKED_TYPE))

        assertEquals("Missed", CallLogMapper.formatDurationLabel(0L, CallHistoryType.MISSED))
        assertEquals("Rejected", CallLogMapper.formatDurationLabel(0L, CallHistoryType.REJECTED))
        assertEquals("2m 5s", CallLogMapper.formatDurationLabel(125L, CallHistoryType.INCOMING))
    }

    @Test
    fun callHistoryEntry_prefersCachedNameOverNumber() {
        val withName = CallHistoryEntry(
            id = 1L,
            phoneNumber = "+919876543210",
            cachedName = "Priya Nair",
            presentationLabel = "+919876543210",
            type = CallHistoryType.INCOMING,
            timestampMs = 1000L,
            durationSeconds = 42L,
            photoUri = null
        )
        assertEquals("Priya Nair", withName.displayTitle())

        val unknown = CallHistoryEntry(
            id = 2L,
            phoneNumber = "",
            cachedName = null,
            presentationLabel = "Private Number",
            type = CallHistoryType.MISSED,
            timestampMs = 1000L,
            durationSeconds = 0L,
            photoUri = null
        )
        assertEquals("Private Number", unknown.displayTitle())
    }
}
