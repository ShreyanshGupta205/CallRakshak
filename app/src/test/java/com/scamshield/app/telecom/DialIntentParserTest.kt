package com.scamshield.app.telecom

import android.content.Intent
import android.net.Uri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DialIntentParserTest {

    @Test
    fun parse_actionDialWithTelUri_extractsNormalizedNumber() {
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:%2B91%2098765-43210"))
        val parsed = DialIntentParser.parse(intent)

        assertTrue(parsed.isDialIntent)
        assertEquals("+919876543210", parsed.phoneNumber)
    }

    @Test
    fun parse_actionDialWithoutUri_marksDialIntentWithEmptyNumber() {
        val intent = Intent(Intent.ACTION_DIAL)
        val parsed = DialIntentParser.parse(intent)

        assertTrue(parsed.isDialIntent)
        assertEquals("", parsed.phoneNumber)
    }

    @Test
    fun parse_unrelatedAction_returnsNotDialIntent() {
        val intent = Intent(Intent.ACTION_MAIN)
        val parsed = DialIntentParser.parse(intent)

        assertFalse(parsed.isDialIntent)
        assertEquals("", parsed.phoneNumber)
    }

    @Test
    fun sanitizeDialString_preservesDtmfAndPlusPrefixOnly() {
        assertEquals("+91123*45#67,;", DialIntentParser.sanitizeDialString("+91(123)*45#+67,;abc"))
    }
}
