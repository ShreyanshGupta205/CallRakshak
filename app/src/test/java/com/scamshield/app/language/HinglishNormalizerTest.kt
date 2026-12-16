package com.scamshield.app.language

import com.scamshield.app.audio.SpeakerIdentity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HinglishNormalizerTest {

    private val normalizer = HinglishNormalizer()

    @Test
    fun normalizesEnglishRomanHindiAndDevanagariToSharedConceptsWhilePreservingOriginal() {
        val hinglish = normalizer.normalize("Aapka account block ho jayega.", SpeakerIdentity.REMOTE_CALLER)
        val hindi = normalizer.normalize("आपका अकाउंट ब्लॉक हो जाएगा।", SpeakerIdentity.REMOTE_CALLER)
        val english = normalizer.normalize("Your account will be blocked.", SpeakerIdentity.REMOTE_CALLER)

        assertEquals("Aapka account block ho jayega.", hinglish.originalText)
        assertEquals("आपका अकाउंट ब्लॉक हो जाएगा।", hindi.originalText)
        assertEquals("Your account will be blocked.", english.originalText)

        assertTrue(hinglish.concepts.contains("ACCOUNT_BLOCKED"))
        assertTrue(hindi.concepts.contains("ACCOUNT_BLOCKED"))
        assertTrue(english.concepts.contains("ACCOUNT_BLOCKED"))
        assertEquals(SpeakerIdentity.REMOTE_CALLER, hinglish.speaker)
    }

    @Test
    fun preservesNegationsAcrossEnglishAndHinglish() {
        val safeEng = normalizer.normalize("Never tell anyone your OTP.", SpeakerIdentity.REMOTE_CALLER)
        val safeRemote = normalizer.normalize(
            "Do not install screen-sharing apps requested by strangers.",
            SpeakerIdentity.REMOTE_CALLER
        )
        val safeHindi = normalizer.normalize("OTP kisi ko mat batana.", SpeakerIdentity.REMOTE_CALLER)

        assertTrue(safeEng.hasNegation)
        assertTrue(safeEng.negatedTargets.contains("OTP"))
        assertEquals(UtteranceIntent.PROTECTIVE_ADVICE, safeEng.intent)

        assertTrue(safeRemote.hasNegation)
        assertTrue(safeRemote.negatedTargets.contains("REMOTE_APP") || safeRemote.negatedTargets.contains("SCREEN_SHARE"))
        assertEquals(UtteranceIntent.PROTECTIVE_ADVICE, safeRemote.intent)

        assertTrue(safeHindi.hasNegation)
        assertTrue(safeHindi.negatedTargets.contains("OTP"))
        assertFalse(safeHindi.requestedActions.contains("SHARE_OTP"))
    }

    @Test
    fun detectsEntitiesAndActionsInHinglishAndDevanagariRequests() {
        val otpReq = normalizer.normalize("अपना ओटीपी तुरंत बताइए", SpeakerIdentity.REMOTE_CALLER)
        assertTrue(otpReq.entities.contains("OTP"))
        assertTrue(otpReq.requestedActions.contains("SHARE_OTP"))
        assertFalse(otpReq.hasNegation)

        val remoteReq = normalizer.normalize("Install AnyDesk app jaldi aur screen share karo", SpeakerIdentity.REMOTE_CALLER)
        assertTrue(remoteReq.entities.contains("REMOTE_APP"))
        assertTrue(remoteReq.entities.contains("SCREEN_SHARE"))
        assertTrue(remoteReq.requestedActions.contains("INSTALL_OR_SHARE_SCREEN"))
        assertEquals(UtteranceIntent.REMOTE_ACCESS_INSTRUCTION, remoteReq.intent)
    }
}
