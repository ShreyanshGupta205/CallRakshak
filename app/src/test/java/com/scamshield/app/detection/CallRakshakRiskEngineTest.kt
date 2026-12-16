package com.scamshield.app.detection

import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.language.HinglishNormalizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRakshakRiskEngineTest {

    private val engine = CallRakshakRiskEngine(HinglishNormalizer())

    @Test
    fun immediateDangerousRequestsTriggerHighRiskWithoutWaitingForMoreIndicators() {
        val otpCall = engine.evaluateSingleTurnStateless(
            "Please tell me your OTP.",
            SpeakerIdentity.REMOTE_CALLER
        )
        assertEquals(RiskTier.HIGH, otpCall.riskTier)
        assertEquals(CallRakshakScamCategory.OTP_REQUEST, otpCall.primaryCategory)
        assertTrue(otpCall.shouldAlert)

        val screenCall = engine.evaluateSingleTurnStateless(
            "Install a screen-sharing app so I can control your phone.",
            SpeakerIdentity.REMOTE_CALLER
        )
        assertEquals(RiskTier.HIGH, screenCall.riskTier)
        assertTrue(
            screenCall.matchedCategories.contains(CallRakshakScamCategory.SCREEN_SHARING) ||
                screenCall.matchedCategories.contains(CallRakshakScamCategory.REMOTE_ACCESS_APP)
        )
    }

    @Test
    fun negatedWarningsAndNormalConversationsAvoidHighRiskAlerts() {
        val safeOtpAdvice = engine.evaluateSingleTurnStateless(
            "Never tell anyone your OTP.",
            SpeakerIdentity.REMOTE_CALLER
        )
        assertEquals(RiskTier.LOW, safeOtpAdvice.riskTier)
        assertFalse(safeOtpAdvice.shouldAlert)

        val safeScreenAdvice = engine.evaluateSingleTurnStateless(
            "Do not install screen-sharing apps requested by strangers.",
            SpeakerIdentity.REMOTE_CALLER
        )
        assertEquals(RiskTier.LOW, safeScreenAdvice.riskTier)
        assertFalse(safeScreenAdvice.shouldAlert)

        val normalBankReminder = engine.evaluateSingleTurnStateless(
            "This is an automated payment reminder that your EMI due date is tomorrow. Never share your OTP or PIN.",
            SpeakerIdentity.REMOTE_CALLER
        )
        assertEquals(RiskTier.LOW, normalBankReminder.riskTier)
        assertFalse(normalBankReminder.shouldAlert)
    }

    @Test
    fun allTwelveScamCategoriesAndHinglishMultiTurnEscalationAreDetected() {
        val samples = mapOf(
            CallRakshakScamCategory.OTP_REQUEST to "Apna OTP jaldi batao.",
            CallRakshakScamCategory.PIN_PASSWORD_REQUEST to "Please confirm your ATM PIN code.",
            CallRakshakScamCategory.BANK_IMPERSONATION to "Calling from your SBI bank. Aapka account block ho jayega.",
            CallRakshakScamCategory.POLICE_IMPERSONATION to "This is Inspector Verma from cyber crime police.",
            CallRakshakScamCategory.DIGITAL_ARREST to "You are under digital arrest, do not cut the call.",
            CallRakshakScamCategory.FALSE_URGENCY to "Act immediately within 10 minutes, do not tell anyone.",
            CallRakshakScamCategory.COURIER_IMPERSONATION to "Your FedEx parcel has been seized with illegal drugs.",
            CallRakshakScamCategory.SCREEN_SHARING to "Turn on screen sharing now.",
            CallRakshakScamCategory.REMOTE_ACCESS_APP to "Download AnyDesk app immediately.",
            CallRakshakScamCategory.SUSPICIOUS_UPI to "Approve this UPI collect request and pay money now.",
            CallRakshakScamCategory.QR_MANIPULATION to "Scan this QR code to receive your refund money.",
            CallRakshakScamCategory.THREATS_INTIMIDATION to "Police coming with an arrest warrant to put you in jail."
        )

        for ((expectedCategory, phrase) in samples) {
            val res = engine.evaluateSingleTurnStateless(phrase, SpeakerIdentity.REMOTE_CALLER)
            assertTrue(
                "Expected $expectedCategory in ${res.matchedCategories} for '$phrase'",
                res.matchedCategories.contains(expectedCategory)
            )
            assertTrue("Expected non-blank reason for $expectedCategory", res.reason.isNotBlank())
        }

        // Multi-turn escalation across caller + user
        engine.reset()
        val turn1 = engine.evaluateUtterance("Hello, I am calling from your bank.", SpeakerIdentity.REMOTE_CALLER, 1000L)
        assertTrue(turn1.score < 0.62f)
        val turn2 = engine.evaluateUtterance("What happened?", SpeakerIdentity.LOCAL_USER, 2000L)
        assertTrue(turn2.score < 0.62f)
        val turn3 = engine.evaluateUtterance("Your account will be blocked today. Please share your OTP.", SpeakerIdentity.REMOTE_CALLER, 3000L)
        assertEquals(RiskTier.HIGH, turn3.riskTier)
        assertTrue(turn3.matchedCategories.contains(CallRakshakScamCategory.BANK_IMPERSONATION))
        assertTrue(turn3.matchedCategories.contains(CallRakshakScamCategory.OTP_REQUEST))
    }

    @Test
    fun speakerIdentityPreventsUserOwnCautionarySpeechFromFalseHighRiskAlert() {
        engine.reset()
        val userSpeech = engine.evaluateUtterance(
            "I will not share my OTP or PIN with anyone.",
            SpeakerIdentity.LOCAL_USER,
            1000L
        )
        assertEquals(RiskTier.LOW, userSpeech.riskTier)
        assertFalse(userSpeech.shouldAlert)
    }
}
