package com.scamshield.app.messages

import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.detection.CallRakshakRiskEngine
import com.scamshield.app.detection.CallRakshakScamCategory
import com.scamshield.app.language.HinglishNormalizer
import com.scamshield.app.language.UtteranceIntent
import com.scamshield.app.model.ThreatLevel
import java.net.URI
import javax.inject.Inject
import javax.inject.Singleton

enum class UrlRiskStatus(val label: String) {
    MALFORMED("Malformed URL"),
    IP_ADDRESS("IP-Address URL (No Domain)"),
    SHORTENED("Shortened Link (Uncertain Destination)"),
    SUSPICIOUS_PATTERN("Suspicious Phishing / APK Pattern"),
    UNVERIFIED_EXTERNAL("Unverified External Link")
}

data class UrlCheckFinding(
    val rawUrl: String,
    val status: UrlRiskStatus,
    val explanation: String
)

data class MessageScanResult(
    val riskLevel: ThreatLevel,
    val scamCategory: String,
    val headline: String,
    val reason: String,
    val recommendedAction: String,
    val urlFindings: List<UrlCheckFinding> = emptyList(),
    val matchedSignals: List<String> = emptyList(),
    val inputWasShared: Boolean = false,
    val scannedAtMs: Long = System.currentTimeMillis()
)

/**
 * 100% offline SMS, pasted message, and URL scam analyzer supporting English,
 * Devanagari Hindi, and Hinglish. Never uploads message text and never opens links.
 */
@Singleton
class SmsScamAnalyzer @Inject constructor(
    private val normalizer: HinglishNormalizer,
    private val riskEngine: CallRakshakRiskEngine
) {

    fun analyzeMessage(
        rawMessage: String,
        wasShared: Boolean = false,
        nowMs: Long = System.currentTimeMillis()
    ): MessageScanResult {
        val trimmed = rawMessage.trim()
        if (trimmed.isBlank()) {
            return MessageScanResult(
                riskLevel = ThreatLevel.SAFE,
                scamCategory = "Empty Input",
                headline = "NO MESSAGE TO SCAN",
                reason = "Paste or share a suspicious SMS, WhatsApp forward, or link to scan it locally.",
                recommendedAction = "Share text into CallRakshak or paste a message above.",
                inputWasShared = wasShared,
                scannedAtMs = nowMs
            )
        }

        val normalized = normalizer.normalize(trimmed, SpeakerIdentity.REMOTE_CALLER, nowMs)
        val canonical = normalized.canonicalText
        val callEngineAssessment = riskEngine.evaluateSingleTurnStateless(trimmed, SpeakerIdentity.REMOTE_CALLER, nowMs)
        val urlFindings = inspectUrls(trimmed)

        // Respect explicit protective bank/security advisories when there is no dangerous link/action
        val hasDangerousUrl = urlFindings.any {
            it.status == UrlRiskStatus.IP_ADDRESS ||
                it.status == UrlRiskStatus.SUSPICIOUS_PATTERN ||
                it.status == UrlRiskStatus.MALFORMED
        }
        val hasAnyUrl = urlFindings.isNotEmpty()
        val hasAdvisoryNegation = normalized.intent == UtteranceIntent.PROTECTIVE_ADVICE ||
            SAFE_ADVISORY_REGEX.containsMatchIn(trimmed)

        if (hasAdvisoryNegation && !hasDangerousUrl && !hasActionBait(canonical, trimmed)) {
            return MessageScanResult(
                riskLevel = ThreatLevel.LOW,
                scamCategory = "Official / Advisory Notice",
                headline = "LOW RISK MESSAGE",
                reason = "This text reads like an informational alert or security reminder (for example, do not share OTP) with no suspicious link or demand.",
                recommendedAction = "Still verify inside your official app before acting on sensitive notifications.",
                urlFindings = urlFindings,
                matchedSignals = listOf("Protective / informational phrasing preserved"),
                inputWasShared = wasShared,
                scannedAtMs = nowMs
            )
        }

        val signals = mutableListOf<String>()
        var score = 0f
        var primaryCategory = callEngineAssessment.primaryCategory?.displayName ?: "General Message"

        // Blend base voice/call risk engine signals
        if (callEngineAssessment.threatLevel >= ThreatLevel.MEDIUM) {
            score = maxOf(score, callEngineAssessment.score)
            signals += callEngineAssessment.evidenceSignals
        }

        // SMS-specific Hinglish & English categories
        if (FAKE_KYC_REGEX.containsMatchIn(canonical) || FAKE_KYC_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, if (hasAnyUrl || URGENCY_REGEX.containsMatchIn(canonical)) 0.88f else 0.58f)
            primaryCategory = "Fake Bank / KYC Update"
            signals += "KYC or PAN update bait"
        }

        if (PARCEL_SCAM_REGEX.containsMatchIn(canonical) || PARCEL_SCAM_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, if (hasAnyUrl) 0.84f else 0.55f)
            primaryCategory = "Fake Parcel / Courier Notice"
            signals += "Parcel customs / delivery link or fee claim"
        }

        if (PRIZE_LOTTERY_REGEX.containsMatchIn(canonical) || PRIZE_LOTTERY_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, 0.82f)
            primaryCategory = "Prize / Lottery / Reward Bait"
            signals += "Unsolicited prize, lottery, or easy-money promise"
        }

        if (UTILITY_GOV_THREAT_REGEX.containsMatchIn(canonical) || UTILITY_GOV_THREAT_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, if (URGENCY_REGEX.containsMatchIn(canonical) || hasAnyUrl) 0.86f else 0.60f)
            primaryCategory = "Fake Utility / Government Notice"
            signals += "Disconnection, challan, or government threat"
        }

        if (ACCOUNT_SUSPEND_REGEX.containsMatchIn(canonical) || ACCOUNT_SUSPEND_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, if (hasAnyUrl || URGENCY_REGEX.containsMatchIn(canonical)) 0.86f else 0.58f)
            if (primaryCategory == "General Message") primaryCategory = "Account Suspension Threat"
            signals += "Threat of account freeze or block"
        }

        if (REMOTE_ACCESS_REGEX.containsMatchIn(canonical) || APK_LINK_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, 0.90f)
            primaryCategory = CallRakshakScamCategory.REMOTE_ACCESS_APP.displayName
            signals += "Remote-access tool or direct .apk download request"
        }

        if (PAYMENT_UPI_BAIT_REGEX.containsMatchIn(canonical) || PAYMENT_UPI_BAIT_REGEX.containsMatchIn(trimmed)) {
            score = maxOf(score, if (hasAnyUrl || URGENCY_REGEX.containsMatchIn(canonical)) 0.85f else 0.56f)
            if (primaryCategory == "General Message") primaryCategory = "Suspicious Payment / UPI Request"
            signals += "UPI PIN, collect request, or refund confirmation bait"
        }

        if (URGENCY_REGEX.containsMatchIn(canonical) || URGENCY_REGEX.containsMatchIn(trimmed)) {
            score = (score + 0.12f).coerceAtMost(1.0f)
            signals += "Artificial urgency pressure"
        }

        // Factor offline URL checks honestly
        for (finding in urlFindings) {
            when (finding.status) {
                UrlRiskStatus.IP_ADDRESS -> {
                    score = maxOf(score, 0.86f)
                    if (primaryCategory == "General Message") primaryCategory = "Phishing Link (Raw IP)"
                    signals += "Raw IP-address URL detected"
                }
                UrlRiskStatus.SUSPICIOUS_PATTERN -> {
                    score = maxOf(score, 0.84f)
                    if (primaryCategory == "General Message") primaryCategory = "Phishing / Spoofed Link"
                    signals += "Suspicious domain or KYC/APK link pattern"
                }
                UrlRiskStatus.MALFORMED -> {
                    score = maxOf(score, 0.62f)
                    if (primaryCategory == "General Message") primaryCategory = "Malformed / Obfuscated Link"
                    signals += "Malformed or obfuscated URL structure"
                }
                UrlRiskStatus.SHORTENED -> {
                    score = maxOf(score, 0.56f)
                    if (primaryCategory == "General Message") primaryCategory = "Shortened Link (Unverified)"
                    signals += "Shortened URL hides true destination"
                }
                UrlRiskStatus.UNVERIFIED_EXTERNAL -> {
                    // Never mark a plain benign message HIGH solely for containing a normal URL
                    if (score > 0.40f) {
                        score = maxOf(score, 0.62f)
                    }
                    signals += "External link could not be reputation-checked offline"
                }
            }
        }

        val riskLevel = when {
            score >= 0.72f -> ThreatLevel.HIGH
            score >= 0.42f -> ThreatLevel.MEDIUM
            else -> ThreatLevel.LOW
        }

        val headline = when (riskLevel) {
            ThreatLevel.HIGH, ThreatLevel.CRITICAL -> "HIGH RISK MESSAGE"
            ThreatLevel.MEDIUM -> "SUSPICIOUS MESSAGE"
            ThreatLevel.LOW, ThreatLevel.SAFE -> "LOW RISK MESSAGE"
        }

        val reason = when (riskLevel) {
            ThreatLevel.HIGH, ThreatLevel.CRITICAL ->
                "Detected high-risk indicators ($primaryCategory): ${signals.distinct().take(3).joinToString("; ")}."
            ThreatLevel.MEDIUM ->
                "Detected caution signals ($primaryCategory): ${signals.distinct().take(3).joinToString("; ")}. Cannot verify link safety offline."
            ThreatLevel.LOW, ThreatLevel.SAFE ->
                if (hasAnyUrl) {
                    "No strong scam keywords matched, though an external link is present (unverified offline)."
                } else {
                    "No strong SMS scam, urgency, credential theft, or phishing indicators matched offline."
                }
        }

        val recommendedAction = when (riskLevel) {
            ThreatLevel.HIGH, ThreatLevel.CRITICAL ->
                "Do not tap any link, install APKs, or share OTP/UPI PIN. Verify only by opening your official bank or service app directly."
            ThreatLevel.MEDIUM ->
                "Treat this message with caution. Do not open shortened or unfamiliar links without confirming independently."
            ThreatLevel.LOW, ThreatLevel.SAFE ->
                if (hasAnyUrl) {
                    "Still check the sender and website address before opening any link."
                } else {
                    "No immediate scam pattern found. Continue exercising normal caution."
                }
        }

        return MessageScanResult(
            riskLevel = riskLevel,
            scamCategory = primaryCategory,
            headline = headline,
            reason = reason,
            recommendedAction = recommendedAction,
            urlFindings = urlFindings,
            matchedSignals = signals.distinct(),
            inputWasShared = wasShared,
            scannedAtMs = nowMs
        )
    }

    fun inspectUrls(text: String): List<UrlCheckFinding> {
        val candidates = linkedSetOf<String>()
        HTTP_URL_REGEX.findAll(text).forEach { candidates += it.value.trimEnd('.', ',', ')', ']', ';') }
        BARE_DOMAIN_REGEX.findAll(text).forEach { match ->
            val candidate = match.value.trimEnd('.', ',', ')', ']', ';')
            val alreadyContained = candidates.any { it.contains(candidate, ignoreCase = true) }
            if (!alreadyContained) candidates += candidate
        }

        return candidates.map { raw -> classifyUrl(raw) }
    }

    private fun classifyUrl(rawUrl: String): UrlCheckFinding {
        val normalizedInput = if (rawUrl.contains("://")) rawUrl else "https://$rawUrl"
        val parsed = runCatching { URI(normalizedInput) }.getOrNull()
        val host = parsed?.host?.lowercase()

        if (parsed == null || host.isNullOrBlank() || rawUrl.contains(" ") || !host.contains('.')) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.MALFORMED,
                explanation = "URL syntax looks malformed, incomplete, or obfuscated."
            )
        }

        if (!parsed.userInfo.isNullOrBlank()) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.SUSPICIOUS_PATTERN,
                explanation = "Contains '@' credentials bait often used to disguise the real host."
            )
        }

        if (IPV4_HOST_REGEX.matches(host)) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.IP_ADDRESS,
                explanation = "Points directly to a numeric IP ($host) instead of a verifiable domain."
            )
        }

        if (SHORTENER_HOSTS.any { host == it || host.endsWith(".$it") }) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.SHORTENED,
                explanation = "Link shortener ($host) hides the final destination; cannot resolve safely offline."
            )
        }

        val lowerFull = rawUrl.lowercase()
        val lowerHost = host.lowercase()
        val hasBrandBait = BRAND_BAIT_KEYWORDS.any { brand ->
            lowerHost.contains(brand) && !OFFICIAL_DOMAIN_WHITELIST.any { official ->
                lowerHost == official || lowerHost.endsWith(".$official")
            }
        }
        val hasPhishingTermsInHostOrPath = PHISH_URL_KEYWORDS.any { lowerFull.contains(it) }
        val hasRiskyTld = RISKY_TLDS.any { lowerHost.endsWith(it) }
        val hasApkDownload = lowerFull.endsWith(".apk") || lowerFull.contains(".apk?")
        val isPunycode = lowerHost.contains("xn--")
        val isPlainHttpSensitive = rawUrl.startsWith("http://", ignoreCase = true) &&
            (hasPhishingTermsInHostOrPath || hasBrandBait)

        if (hasApkDownload || isPunycode || (hasBrandBait && (hasPhishingTermsInHostOrPath || hasRiskyTld)) ||
            isPlainHttpSensitive || (hasRiskyTld && hasPhishingTermsInHostOrPath)
        ) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.SUSPICIOUS_PATTERN,
                explanation = "Matches offline phishing indicators (lookalike brand wording, risky domain, APK link, or insecure HTTP)."
            )
        }

        if (hasBrandBait || hasRiskyTld) {
            return UrlCheckFinding(
                rawUrl = rawUrl,
                status = UrlRiskStatus.SUSPICIOUS_PATTERN,
                explanation = "Host '$host' resembles a sensitive service or high-risk domain; do not tap blindly."
            )
        }

        return UrlCheckFinding(
            rawUrl = rawUrl,
            status = UrlRiskStatus.UNVERIFIED_EXTERNAL,
            explanation = "No obvious spoofing pattern matched, but CallRakshak cannot verify live website reputation offline."
        )
    }

    private fun hasActionBait(canonical: String, original: String): Boolean {
        return ACTION_BAIT_REGEX.containsMatchIn(canonical) || ACTION_BAIT_REGEX.containsMatchIn(original)
    }

    companion object {
        private val HTTP_URL_REGEX = Regex("""https?://[^\s<>"]+""", RegexOption.IGNORE_CASE)
        private val BARE_DOMAIN_REGEX = Regex(
            """\b(?:[a-zA-Z0-9-]+\.)+(?:com|in|org|net|co\.in|xyz|top|vip|click|tk|ml|ga|cf|info|ly|gd|gy|re)\b(?:/[^\s<>"]*)?""",
            RegexOption.IGNORE_CASE
        )
        private val IPV4_HOST_REGEX = Regex("""^(?:\d{1,3}\.){3}\d{1,3}$""")

        private val SAFE_ADVISORY_REGEX = Regex(
            """\b(monthly statement|e-statement|official banking app|never share your otp|do not share otp|if this was you|thanks for banking)\b""",
            RegexOption.IGNORE_CASE
        )
        private val FAKE_KYC_REGEX = Regex(
            """\b(kyc update|update kyc|verify kyc|kyc expired|pan card update|re-?kyc|aadhaar update|ekyc|yono kyc|kyc link)\b""",
            RegexOption.IGNORE_CASE
        )
        private val PARCEL_SCAM_REGEX = Regex(
            """\b(india post|customs hold|parcel held|delivery failed|incomplete address|redeliver|courier fee|pay rs\.?\s?\d+.*deliver)\b""",
            RegexOption.IGNORE_CASE
        )
        private val PRIZE_LOTTERY_REGEX = Regex(
            """\b(won rs|lottery|kbc winner|lucky draw|congratulations you won|claim prize|free reward|jackpot|crore|lakh)\b""",
            RegexOption.IGNORE_CASE
        )
        private val UTILITY_GOV_THREAT_REGEX = Regex(
            """\b(electricity.*disconnect|power.*cut tonight|challan pending|e-challan|income tax notice|trai disconnect|sim.*block.*24)\b""",
            RegexOption.IGNORE_CASE
        )
        private val ACCOUNT_SUSPEND_REGEX = Regex(
            """\b(account.*(block|suspend|freeze|deactivat|hold)|khata.*(band|block)|card.*(block|suspend))\b""",
            RegexOption.IGNORE_CASE
        )
        private val REMOTE_ACCESS_REGEX = Regex(
            """\b(anydesk|teamviewer|quicksupport|rustdesk|screen share|download apk|install support app)\b""",
            RegexOption.IGNORE_CASE
        )
        private val APK_LINK_REGEX = Regex("""\.apk\b""", RegexOption.IGNORE_CASE)
        private val PAYMENT_UPI_BAIT_REGEX = Regex(
            """\b(enter upi pin|approve collect|upi pin to receive|claim cashback|claim refund|pay now to unlock)\b""",
            RegexOption.IGNORE_CASE
        )
        private val URGENCY_REGEX = Regex(
            """\b(immediately|urgent|within \d+ min|today only|last warning|final notice|turant|abhi|aaj hi)\b""",
            RegexOption.IGNORE_CASE
        )
        private val ACTION_BAIT_REGEX = Regex(
            """\b(click|tap link|open link|download|install|enter pin|send otp|share otp|call now|verify now|login here|update now)\b""",
            RegexOption.IGNORE_CASE
        )

        private val SHORTENER_HOSTS = setOf(
            "bit.ly", "tinyurl.com", "rb.gy", "t.co", "is.gd",
            "cutt.ly", "shorturl.at", "rebrand.ly", "goo.gl", "ow.ly", "tiny.cc"
        )
        private val RISKY_TLDS = listOf(".xyz", ".top", ".vip", ".click", ".tk", ".ml", ".ga", ".cf", ".gq")
        private val PHISH_URL_KEYWORDS = listOf(
            "kyc", "verify", "update", "reverify", "login", "unlock", "refund", "claim", "customs", "challan", "reward"
        )
        private val BRAND_BAIT_KEYWORDS = listOf(
            "sbi", "hdfc", "icici", "axis", "kotak", "pnb", "paytm", "phonepe", "gpay", "bhim", "indiapost", "epfo", "uidai", "rbi"
        )
        private val OFFICIAL_DOMAIN_WHITELIST = setOf(
            "onlinesbi.sbi", "sbi.co.in", "hdfcbank.com", "icicibank.com", "axisbank.com",
            "kotak.com", "paytm.com", "phonepe.com", "indiapost.gov.in", "uidai.gov.in", "rbi.org.in"
        )
    }
}
