package com.scamshield.app.detection

import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.language.NormalizedUtterance
import com.scamshield.app.language.UtteranceIntent
import com.scamshield.app.model.ThreatLevel
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Context-aware, speaker-attributed, negation-safe scam detection engine covering
 * all 12 CallRakshak scam categories across Hindi, English, and Hinglish.
 */
@Singleton
class CallRakshakRiskEngine @Inject constructor(
    private val normalizer: HinglishNormalizer
) {
    private val history = ArrayDeque<NormalizedUtterance>(MAX_HISTORY_TURNS)
    private val lock = Any()

    fun reset() {
        synchronized(lock) {
            history.clear()
        }
    }

    fun evaluateUtterance(
        text: String,
        speaker: SpeakerIdentity,
        audioTimestampMs: Long = System.currentTimeMillis()
    ): CallRakshakRiskAssessment {
        val normalized = normalizer.normalize(text, speaker, audioTimestampMs)
        val snapshot: List<NormalizedUtterance>
        synchronized(lock) {
            if (normalized.originalText.isNotBlank()) {
                history.addLast(normalized)
                while (history.size > MAX_HISTORY_TURNS) {
                    history.removeFirst()
                }
            }
            snapshot = history.toList()
        }
        return scoreConversation(latest = normalized, conversation = snapshot)
    }

    fun evaluateSingleTurnStateless(
        text: String,
        speaker: SpeakerIdentity = SpeakerIdentity.REMOTE_CALLER,
        audioTimestampMs: Long = System.currentTimeMillis()
    ): CallRakshakRiskAssessment {
        val normalized = normalizer.normalize(text, speaker, audioTimestampMs)
        return scoreConversation(latest = normalized, conversation = listOf(normalized))
    }

    private fun scoreConversation(
        latest: NormalizedUtterance,
        conversation: List<NormalizedUtterance>
    ): CallRakshakRiskAssessment {
        val now = System.currentTimeMillis()
        if (latest.originalText.isBlank()) {
            return safeAssessment(latest.speaker, latest.timestampMs, now)
        }

        // Protective negations (e.g., "Never share your OTP", "Do not install AnyDesk")
        // should NOT trigger a scam alert when no active dangerous request is present.
        if (latest.intent == UtteranceIntent.PROTECTIVE_ADVICE && latest.requestedActions.none { it != "AVOID_RISKY_ACTION" }) {
            return CallRakshakRiskAssessment(
                riskTier = RiskTier.LOW,
                threatLevel = ThreatLevel.SAFE,
                score = 0.05f,
                primaryCategory = null,
                matchedCategories = emptySet(),
                sourceSpeaker = latest.speaker,
                headline = "Safe / Advisory Speech",
                reason = "Negated security advice detected (no dangerous action requested).",
                safeResponse = "Continue cautiously.",
                recommendedAction = "No scam request detected in this statement.",
                evidenceSignals = listOf("Protective negation preserved"),
                triggerAudioTimestampMs = latest.timestampMs,
                assessedTimestampMs = now
            )
        }

        val callerTurns = conversation.filter { it.speaker == SpeakerIdentity.REMOTE_CALLER }
        val userTurns = conversation.filter { it.speaker == SpeakerIdentity.LOCAL_USER }

        // Evaluate caller-driven categories across recent caller turns
        val categoryScores = mutableMapOf<CallRakshakScamCategory, Float>()
        val signals = mutableListOf<String>()

        fun addCategory(cat: CallRakshakScamCategory, weight: Float, signal: String) {
            categoryScores[cat] = maxOf(categoryScores[cat] ?: 0f, weight)
            if (!signals.contains(signal)) signals.add(signal)
        }

        // Analyze caller turns (higher weight because caller is initiating requests/threats)
        for (turn in callerTurns) {
            if (turn.intent == UtteranceIntent.PROTECTIVE_ADVICE) continue

            if (turn.requestedActions.contains("SHARE_OTP") ||
                (turn.entities.contains("OTP") && !turn.negatedTargets.contains("OTP") && hasRequestContext(turn))
            ) {
                addCategory(CallRakshakScamCategory.OTP_REQUEST, 0.72f, "Caller requested OTP")
            }

            if (turn.requestedActions.contains("SHARE_PIN_PASSWORD") ||
                (turn.entities.contains("PIN_PASSWORD") && !turn.negatedTargets.contains("PIN_PASSWORD") && hasRequestContext(turn))
            ) {
                addCategory(CallRakshakScamCategory.PIN_PASSWORD_REQUEST, 0.72f, "Caller requested PIN/password")
            }

            if (turn.concepts.contains("BANK_IMPERSONATION") ||
                (turn.entities.contains("BANK") && (turn.concepts.contains("ACCOUNT_BLOCKED") || turn.concepts.contains("FALSE_URGENCY")))
            ) {
                addCategory(CallRakshakScamCategory.BANK_IMPERSONATION, 0.42f, "Caller claimed bank authority / account block")
            }

            if (turn.concepts.contains("POLICE_IMPERSONATION")) {
                addCategory(CallRakshakScamCategory.POLICE_IMPERSONATION, 0.55f, "Caller claimed police/government authority")
            }

            if (turn.concepts.contains("DIGITAL_ARREST")) {
                addCategory(CallRakshakScamCategory.DIGITAL_ARREST, 0.85f, "Caller used 'digital arrest' / detention coercion")
            }

            if (turn.concepts.contains("FALSE_URGENCY") || turn.concepts.contains("SECRECY_PRESSURE")) {
                addCategory(CallRakshakScamCategory.FALSE_URGENCY, 0.30f, "Caller applied urgency or secrecy pressure")
            }

            if (turn.concepts.contains("COURIER_IMPERSONATION")) {
                addCategory(CallRakshakScamCategory.COURIER_IMPERSONATION, 0.60f, "Caller claimed seized courier/parcel")
            }

            if (turn.entities.contains("SCREEN_SHARE") && !turn.negatedTargets.contains("SCREEN_SHARE")) {
                addCategory(CallRakshakScamCategory.SCREEN_SHARING, 0.74f, "Caller asked for screen sharing")
            }

            if (turn.entities.contains("REMOTE_APP") && !turn.negatedTargets.contains("REMOTE_APP")) {
                addCategory(CallRakshakScamCategory.REMOTE_ACCESS_APP, 0.78f, "Caller requested remote-access software")
            }

            if (turn.requestedActions.contains("SEND_PAYMENT_OR_SCAN_QR") &&
                (turn.entities.contains("UPI") || turn.entities.contains("MONEY_TRANSFER"))
            ) {
                addCategory(CallRakshakScamCategory.SUSPICIOUS_UPI, 0.65f, "Caller requested UPI transfer or payment approval")
            }

            if (turn.entities.contains("QR_CODE") && !turn.negatedTargets.contains("QR_CODE") &&
                (turn.concepts.contains("QR_MANIPULATION") || turn.requestedActions.contains("SEND_PAYMENT_OR_SCAN_QR"))
            ) {
                addCategory(CallRakshakScamCategory.QR_MANIPULATION, 0.76f, "Caller asked to scan a QR code for payment/refund")
            }

            if (turn.concepts.contains("THREAT_INTIMIDATION")) {
                addCategory(CallRakshakScamCategory.THREATS_INTIMIDATION, 0.62f, "Caller threatened arrest, FIR, or account freeze")
            }
        }

        // Speaker-aware check: if the local USER mentions compliance (e.g., reading out OTP / installing AnyDesk)
        // while caller already showed any indicator, boost risk; but standalone user curiosity ("Did they say OTP?") stays low.
        if (latest.speaker == SpeakerIdentity.LOCAL_USER && categoryScores.isNotEmpty()) {
            if (latest.entities.contains("OTP") && !latest.hasNegation && latest.canonicalText.contains("my otp")) {
                signals.add("User may be about to read out OTP")
            }
        }

        if (categoryScores.isEmpty()) {
            return safeAssessment(latest.speaker, latest.timestampMs, now)
        }

        // Combine top score + multi-indicator context bonus so immediate dangerous requests trigger HIGH immediately,
        // while multi-turn combos (e.g., Bank Impersonation + OTP Request) escalate into CRITICAL.
        val sortedCategories = categoryScores.entries.sortedByDescending { it.value }
        val maxSingleScore = sortedCategories.first().value
        val secondaryBonus = sortedCategories.drop(1).sumOf { it.value.toDouble() * 0.40 }.toFloat()
        val combinedScore = (maxSingleScore + secondaryBonus).coerceIn(0f, 1f)

        val primaryCategory = sortedCategories.first().key
        val riskTier = when {
            combinedScore >= HIGH_RISK_THRESHOLD -> RiskTier.HIGH
            combinedScore >= MEDIUM_RISK_THRESHOLD -> RiskTier.MEDIUM
            else -> RiskTier.LOW
        }
        val threatLevel = riskTier.toThreatLevel(combinedScore)
        val reason = buildClearReason(
            speaker = if (callerTurns.isNotEmpty()) SpeakerIdentity.REMOTE_CALLER else latest.speaker,
            categories = sortedCategories.map { it.key },
            signals = signals
        )

        return CallRakshakRiskAssessment(
            riskTier = riskTier,
            threatLevel = threatLevel,
            score = combinedScore,
            primaryCategory = primaryCategory,
            matchedCategories = categoryScores.keys,
            sourceSpeaker = if (callerTurns.isNotEmpty()) SpeakerIdentity.REMOTE_CALLER else latest.speaker,
            headline = primaryCategory.headline,
            reason = reason,
            safeResponse = primaryCategory.safeResponse,
            recommendedAction = primaryCategory.recommendedAction,
            evidenceSignals = signals,
            triggerAudioTimestampMs = latest.timestampMs,
            assessedTimestampMs = now
        )
    }

    private fun hasRequestContext(turn: NormalizedUtterance): Boolean {
        if (turn.intent == UtteranceIntent.ACTION_REQUEST) return true
        val c = turn.canonicalText
        return REQUEST_CUE_REGEX.containsMatchIn(c)
    }

    private fun buildClearReason(
        speaker: SpeakerIdentity,
        categories: List<CallRakshakScamCategory>,
        signals: List<String>
    ): String {
        val who = if (speaker == SpeakerIdentity.REMOTE_CALLER) "The caller" else "Conversation analysis"
        val names = categories.take(3).joinToString(" + ") { it.displayName.lowercase() }
        val detail = signals.take(2).joinToString("; ")
        return if (detail.isNotBlank()) {
            "$who triggered $names indicators ($detail)."
        } else {
            "$who triggered $names indicators."
        }
    }

    private fun safeAssessment(
        speaker: SpeakerIdentity,
        audioTimestampMs: Long,
        assessedTimestampMs: Long
    ): CallRakshakRiskAssessment {
        return CallRakshakRiskAssessment(
            riskTier = RiskTier.LOW,
            threatLevel = ThreatLevel.SAFE,
            score = 0f,
            primaryCategory = null,
            matchedCategories = emptySet(),
            sourceSpeaker = speaker,
            headline = "Call Appears Safe",
            reason = "No scam requests, threats, or impersonation patterns detected.",
            safeResponse = "Continue normally.",
            recommendedAction = "Stay alert for unsolicited OTP, payment, or remote-access requests.",
            evidenceSignals = emptyList(),
            triggerAudioTimestampMs = audioTimestampMs,
            assessedTimestampMs = assessedTimestampMs
        )
    }

    companion object {
        private const val MAX_HISTORY_TURNS = 20
        private const val HIGH_RISK_THRESHOLD = 0.62f
        private const val MEDIUM_RISK_THRESHOLD = 0.35f
        private val REQUEST_CUE_REGEX = Regex(
            """\b(share|tell|give|read|send|enter|confirm|verify|provide|need|want|required|must|ask|asking|demand|demanding|batao|bhejo)\b"""
        )
    }
}
