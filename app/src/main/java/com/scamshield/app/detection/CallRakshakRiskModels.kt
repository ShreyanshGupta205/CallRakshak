package com.scamshield.app.detection

import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.language.NormalizedUtterance
import com.scamshield.app.model.ThreatLevel

enum class CallRakshakScamCategory(
    val displayName: String,
    val headline: String,
    val safeResponse: String,
    val recommendedAction: String
) {
    OTP_REQUEST(
        displayName = "OTP Request",
        headline = "DO NOT SHARE YOUR OTP!",
        safeResponse = "Say: \"I never share OTPs on phone calls\" and disconnect.",
        recommendedAction = "Hang up immediately. Banks never ask for OTPs over calls."
    ),
    PIN_PASSWORD_REQUEST(
        displayName = "PIN / Password Request",
        headline = "DO NOT SHARE YOUR PIN OR PASSWORD!",
        safeResponse = "Say: \"I do not disclose PINs or passwords\" and end the call.",
        recommendedAction = "Disconnect and verify directly through your official bank app."
    ),
    BANK_IMPERSONATION(
        displayName = "Bank Impersonation",
        headline = "VERIFY BANK CALLER INDEPENDENTLY!",
        safeResponse = "Say: \"I will call my bank's official helpline number\" and hang up.",
        recommendedAction = "Disconnect and dial the official customer care number on your card."
    ),
    POLICE_IMPERSONATION(
        displayName = "Police / Agency Impersonation",
        headline = "POSSIBLE FAKE POLICE / AGENCY CALL!",
        safeResponse = "Say: \"I will verify this at my nearest police station\" and end the call.",
        recommendedAction = "Hang up. Real agencies do not demand money or secrecy over calls."
    ),
    DIGITAL_ARREST(
        displayName = "Digital Arrest Threat",
        headline = "FAKE DIGITAL ARREST SCAM!",
        safeResponse = "Do not stay on the call or transfer money. Disconnect now.",
        recommendedAction = "Hang up immediately. 'Digital arrest' is a scam tactic — call 1930."
    ),
    FALSE_URGENCY(
        displayName = "False Urgency Pressure",
        headline = "DO NOT RUSH INTO AN ACTION!",
        safeResponse = "Say: \"I need time to verify this independently\" and hang up.",
        recommendedAction = "Pause and verify with family or official support before acting."
    ),
    COURIER_IMPERSONATION(
        displayName = "Courier / Customs Impersonation",
        headline = "POSSIBLE FAKE COURIER / PARCEL SCAM!",
        safeResponse = "Say: \"I will check the tracking status on the official courier site.\"",
        recommendedAction = "Disconnect and never pay customs/fines demanded over phone calls."
    ),
    SCREEN_SHARING(
        displayName = "Screen-Sharing Instruction",
        headline = "DO NOT SHARE YOUR SCREEN!",
        safeResponse = "Say: \"I will not share my phone screen\" and disconnect immediately.",
        recommendedAction = "Stop screen sharing and hang up. Scammers watch OTPs and banking apps."
    ),
    REMOTE_ACCESS_APP(
        displayName = "Remote-Access App Request",
        headline = "DO NOT INSTALL REMOTE-CONTROL APPS!",
        safeResponse = "Say: \"I will not install TeamViewer or AnyDesk\" and end the call.",
        recommendedAction = "Never install remote-access apps requested by an unverified caller."
    ),
    SUSPICIOUS_UPI(
        displayName = "Suspicious UPI Payment",
        headline = "DO NOT APPROVE THIS UPI PAYMENT!",
        safeResponse = "Say: \"I will not approve any UPI request on this call\" and hang up.",
        recommendedAction = "Remember: you NEVER enter your UPI PIN to receive money."
    ),
    QR_MANIPULATION(
        displayName = "QR-Code Payment Manipulation",
        headline = "DO NOT SCAN THAT QR CODE!",
        safeResponse = "Say: \"I will not scan any QR code to receive money.\"",
        recommendedAction = "Scanning a QR code and entering a PIN SENDS money — hang up now."
    ),
    THREATS_INTIMIDATION(
        displayName = "Threats & Intimidation",
        headline = "SCAM THREAT DETECTED — HANG UP!",
        safeResponse = "Do not panic or obey threats. Disconnect and inform family or call 1930.",
        recommendedAction = "End the call immediately and verify independently."
    )
}

enum class RiskTier {
    LOW,
    MEDIUM,
    HIGH;

    fun toThreatLevel(score: Float): ThreatLevel = when (this) {
        HIGH -> if (score >= 0.85f) ThreatLevel.CRITICAL else ThreatLevel.HIGH
        MEDIUM -> ThreatLevel.MEDIUM
        LOW -> if (score >= 0.20f) ThreatLevel.LOW else ThreatLevel.SAFE
    }
}

data class CallRakshakRiskAssessment(
    val riskTier: RiskTier,
    val threatLevel: ThreatLevel,
    val score: Float,
    val primaryCategory: CallRakshakScamCategory?,
    val matchedCategories: Set<CallRakshakScamCategory>,
    val sourceSpeaker: SpeakerIdentity,
    val headline: String,
    val reason: String,
    val safeResponse: String,
    val recommendedAction: String,
    val evidenceSignals: List<String>,
    val triggerAudioTimestampMs: Long,
    val assessedTimestampMs: Long
) {
    val shouldAlert: Boolean
        get() = riskTier == RiskTier.MEDIUM || riskTier == RiskTier.HIGH
}
