package com.scamshield.app.language

import com.scamshield.app.audio.SpeakerIdentity
import javax.inject.Inject
import javax.inject.Singleton

enum class UtteranceIntent {
    IMPERSONATION_CLAIM,
    COERCION_THREAT,
    ACTION_REQUEST,
    PAYMENT_INSTRUCTION,
    REMOTE_ACCESS_INSTRUCTION,
    PROTECTIVE_ADVICE,
    GENERAL_STATEMENT
}

data class NormalizedUtterance(
    val originalText: String,
    val romanizedText: String,
    val canonicalText: String,
    val speaker: SpeakerIdentity,
    val timestampMs: Long,
    val hasNegation: Boolean,
    val negatedTargets: Set<String>,
    val entities: Set<String>,
    val concepts: Set<String>,
    val requestedActions: Set<String>,
    val intent: UtteranceIntent
)

/**
 * 100% local, offline normalizer for Devanagari Hindi, Roman Hindi (Hinglish), and English.
 * Preserves the original transcript, speaker identity, negations, entities, intent, and actions.
 */
@Singleton
class HinglishNormalizer @Inject constructor() {

    fun normalize(
        text: String,
        speaker: SpeakerIdentity = SpeakerIdentity.REMOTE_CALLER,
        timestampMs: Long = System.currentTimeMillis()
    ): NormalizedUtterance {
        val original = text.trim()
        if (original.isEmpty()) {
            return NormalizedUtterance(
                originalText = "",
                romanizedText = "",
                canonicalText = "",
                speaker = speaker,
                timestampMs = timestampMs,
                hasNegation = false,
                negatedTargets = emptySet(),
                entities = emptySet(),
                concepts = emptySet(),
                requestedActions = emptySet(),
                intent = UtteranceIntent.GENERAL_STATEMENT
            )
        }

        val devanagariReplaced = replaceKnownDevanagariWords(original)
        val romanized = transliterateDevanagariToRoman(devanagariReplaced)
            .lowercase()
            .replace(PUNCT_REGEX, " ")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()

        val canonical = applyHinglishCanonicalization(romanized)
        val entities = extractEntities(canonical)
        val concepts = extractConcepts(canonical)
        val negatedTargets = extractNegatedTargets(canonical, entities)
        val hasNegation = NEGATION_REGEX.containsMatchIn(canonical) || negatedTargets.isNotEmpty()
        val requestedActions = extractRequestedActions(canonical, entities, negatedTargets)
        val intent = classifyIntent(concepts, requestedActions, hasNegation, negatedTargets)

        return NormalizedUtterance(
            originalText = original,
            romanizedText = romanized,
            canonicalText = canonical,
            speaker = speaker,
            timestampMs = timestampMs,
            hasNegation = hasNegation,
            negatedTargets = negatedTargets,
            entities = entities,
            concepts = concepts,
            requestedActions = requestedActions,
            intent = intent
        )
    }

    private fun replaceKnownDevanagariWords(input: String): String {
        var out = input
        for ((dev, eng) in DEVANAGARI_LEXICON) {
            out = out.replace(dev, " $eng ")
        }
        return out
    }

    private fun transliterateDevanagariToRoman(input: String): String {
        val sb = StringBuilder(input.length * 2)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            val code = ch.code
            if (code !in 0x0900..0x097F) {
                sb.append(ch)
                i++
                continue
            }

            // Independent vowels
            val indVowel = INDEPENDENT_VOWELS[ch]
            if (indVowel != null) {
                sb.append(indVowel)
                i++
                continue
            }

            // Consonants
            val cons = CONSONANTS[ch]
            if (cons != null) {
                var effectiveCons = cons
                var nextIdx = i + 1
                // Handle nukta
                if (nextIdx < input.length && input[nextIdx] == '\u093C') {
                    effectiveCons = NUKTA_MAP[ch] ?: cons
                    nextIdx++
                }
                if (nextIdx < input.length) {
                    val nextCh = input[nextIdx]
                    if (nextCh == '\u094D') {
                        // Halant / virama suppresses inherent 'a'
                        sb.append(effectiveCons)
                        i = nextIdx + 1
                        continue
                    }
                    val matra = MATRAS[nextCh]
                    if (matra != null) {
                        sb.append(effectiveCons).append(matra)
                        i = nextIdx + 1
                        continue
                    }
                }
                // Inherent 'a' unless word-final
                val isWordEnd = nextIdx >= input.length || !isDevanagariLetter(input[nextIdx])
                sb.append(effectiveCons)
                if (!isWordEnd) {
                    sb.append('a')
                }
                i = nextIdx
                continue
            }

            val misc = MISC_SIGNS[ch]
            if (misc != null) {
                sb.append(misc)
            }
            i++
        }
        return sb.toString()
    }

    private fun isDevanagariLetter(ch: Char): Boolean {
        val code = ch.code
        return (code in 0x0904..0x0939) || (code in 0x0958..0x0961)
    }

    private fun applyHinglishCanonicalization(text: String): String {
        var out = " $text "
        for ((pattern, replacement) in PHONETIC_NORMALIZATIONS) {
            out = pattern.replace(out, " $replacement ")
        }
        return out.replace(MULTI_SPACE_REGEX, " ").trim()
    }

    private fun extractEntities(canonical: String): Set<String> {
        val found = mutableSetOf<String>()
        for ((entity, regex) in ENTITY_PATTERNS) {
            if (regex.containsMatchIn(canonical)) {
                found.add(entity)
            }
        }
        return found
    }

    private fun extractConcepts(canonical: String): Set<String> {
        val found = mutableSetOf<String>()
        for ((concept, regex) in CONCEPT_PATTERNS) {
            if (regex.containsMatchIn(canonical)) {
                found.add(concept)
            }
        }
        return found
    }

    private fun extractNegatedTargets(canonical: String, entities: Set<String>): Set<String> {
        val negated = mutableSetOf<String>()
        for ((target, regex) in NEGATED_TARGET_PATTERNS) {
            if (regex.containsMatchIn(canonical)) {
                negated.add(target)
            }
        }
        if (entities.isNotEmpty() && GLOBAL_ADVISORY_NEGATION_REGEX.containsMatchIn(canonical)) {
            val safeAdvisoryTargets = setOf("OTP", "PIN_PASSWORD", "SCREEN_SHARE", "REMOTE_APP", "QR_CODE")
            negated.addAll(entities.intersect(safeAdvisoryTargets))
        }
        return negated
    }

    private fun extractRequestedActions(
        canonical: String,
        entities: Set<String>,
        negatedTargets: Set<String>
    ): Set<String> {
        val actions = mutableSetOf<String>()
        if (entities.contains("OTP") && !negatedTargets.contains("OTP") && SHARE_VERB_REGEX.containsMatchIn(canonical)) {
            actions.add("SHARE_OTP")
        }
        if (entities.contains("PIN_PASSWORD") && !negatedTargets.contains("PIN_PASSWORD") && SHARE_VERB_REGEX.containsMatchIn(canonical)) {
            actions.add("SHARE_PIN_PASSWORD")
        }
        if ((entities.contains("REMOTE_APP") || entities.contains("SCREEN_SHARE")) &&
            !negatedTargets.contains("REMOTE_APP") && !negatedTargets.contains("SCREEN_SHARE") &&
            INSTALL_OR_SHARE_REGEX.containsMatchIn(canonical)
        ) {
            actions.add("INSTALL_OR_SHARE_SCREEN")
        }
        if ((entities.contains("UPI") || entities.contains("QR_CODE") || entities.contains("MONEY_TRANSFER")) &&
            !negatedTargets.contains("UPI") && !negatedTargets.contains("QR_CODE") && !negatedTargets.contains("MONEY_TRANSFER") &&
            PAY_OR_SCAN_REGEX.containsMatchIn(canonical)
        ) {
            actions.add("SEND_PAYMENT_OR_SCAN_QR")
        }
        if (negatedTargets.isNotEmpty()) {
            actions.add("AVOID_RISKY_ACTION")
        }
        return actions
    }

    private fun classifyIntent(
        concepts: Set<String>,
        actions: Set<String>,
        hasNegation: Boolean,
        negatedTargets: Set<String>
    ): UtteranceIntent {
        if (negatedTargets.isNotEmpty() || (hasNegation && actions.contains("AVOID_RISKY_ACTION"))) {
            return UtteranceIntent.PROTECTIVE_ADVICE
        }
        return when {
            actions.contains("INSTALL_OR_SHARE_SCREEN") -> UtteranceIntent.REMOTE_ACCESS_INSTRUCTION
            actions.contains("SEND_PAYMENT_OR_SCAN_QR") -> UtteranceIntent.PAYMENT_INSTRUCTION
            actions.contains("SHARE_OTP") || actions.contains("SHARE_PIN_PASSWORD") -> UtteranceIntent.ACTION_REQUEST
            concepts.contains("DIGITAL_ARREST") || concepts.contains("THREAT_INTIMIDATION") -> UtteranceIntent.COERCION_THREAT
            concepts.contains("BANK_IMPERSONATION") || concepts.contains("POLICE_IMPERSONATION") || concepts.contains("COURIER_IMPERSONATION") ->
                UtteranceIntent.IMPERSONATION_CLAIM
            else -> UtteranceIntent.GENERAL_STATEMENT
        }
    }

    companion object {
        private val PUNCT_REGEX = Regex("""[।.,!?;:"'()\[\]{}\-/]+""")
        private val MULTI_SPACE_REGEX = Regex("""\s+""")

        private val DEVANAGARI_LEXICON = linkedMapOf(
            "ओटीपी" to "otp",
            "ओ टी पी" to "otp",
            "पिन" to "pin",
            "पासवर्ड" to "password",
            "अकाउंट" to "account",
            "खाता" to "account",
            "ब्लॉक" to "block",
            "बंद" to "block",
            "फ्रीज" to "freeze",
            "सस्पेंड" to "suspend",
            "बैंक" to "bank",
            "पुलिस" to "police",
            "थाना" to "police station",
            "डिजिटल अरेस्ट" to "digital arrest",
            "अरेस्ट" to "arrest",
            "गिरफ्तार" to "arrest",
            "वारंट" to "warrant",
            "कूरियर" to "courier",
            "पार्सल" to "parcel",
            "कस्टम्स" to "customs",
            "स्क्रीन" to "screen",
            "शेयर" to "share",
            "टीमव्यूअर" to "teamviewer",
            "एनीडेस्क" to "anydesk",
            "यूपीआई" to "upi",
            "क्यूआर" to "qr",
            "पेमेंट" to "payment",
            "पैसे" to "money",
            "भेजो" to "send",
            "भेजिए" to "send",
            "ट्रांसफर" to "transfer",
            "बताओ" to "tell",
            "बताइए" to "tell",
            "बताएं" to "tell",
            "बतायें" to "tell",
            "जल्दी" to "immediately",
            "तुरंत" to "immediately",
            "अभी" to "now",
            "मत" to "do not",
            "कभी नहीं" to "never",
            "कभी मत" to "never",
            "केवाईसी" to "kyc",
            "लिंक" to "link",
            "आपका" to "aapka",
            "आपकी" to "aapki",
            "अपना" to "apna",
            "हो जाएगा" to "will be",
            "हो जायेगी" to "will be",
            "हो जाएगी" to "will be",
            "करो" to "do",
            "कीजिए" to "please do"
        )

        private val INDEPENDENT_VOWELS = mapOf(
            'अ' to "a", 'आ' to "aa", 'इ' to "i", 'ई' to "ee",
            'उ' to "u", 'ऊ' to "oo", 'ए' to "e", 'ऐ' to "ai",
            'ओ' to "o", 'औ' to "au", 'ऋ' to "ri"
        )

        private val MATRAS = mapOf(
            'ा' to "a", 'ि' to "i", 'ी' to "ee", 'ु' to "u",
            'ू' to "oo", 'े' to "e", 'ै' to "ai", 'ो' to "o",
            'ौ' to "au", 'ृ' to "ri"
        )

        private val CONSONANTS = mapOf(
            'क' to "k", 'ख' to "kh", 'ग' to "g", 'घ' to "gh", 'ङ' to "ng",
            'च' to "ch", 'छ' to "chh", 'ज' to "j", 'झ' to "jh", 'ञ' to "ny",
            'ट' to "t", 'ठ' to "th", 'ड' to "d", 'ढ' to "dh", 'ण' to "n",
            'त' to "t", 'थ' to "th", 'द' to "d", 'ध' to "dh", 'न' to "n",
            'प' to "p", 'फ' to "ph", 'ब' to "b", 'भ' to "bh", 'म' to "m",
            'य' to "y", 'र' to "r", 'ल' to "l", 'व' to "v",
            'श' to "sh", 'ष' to "sh", 'स' to "s", 'ह' to "h"
        )

        private val NUKTA_MAP = mapOf(
            'क' to "q", 'ख' to "kh", 'ग' to "gh", 'ज' to "z", 'फ' to "f", 'ड' to "r", 'ढ' to "rh"
        )

        private val MISC_SIGNS = mapOf(
            'ं' to "n", 'ँ' to "n", 'ः' to "h", 'ऑ' to "o", 'ॉ' to "o"
        )

        private val PHONETIC_NORMALIZATIONS = listOf(
            Regex("\\b(opka|apka|aapka|aapke|aapki)\\b") to "your",
            Regex("\\b(apna|apne|apni)\\b") to "your",
            Regex("\\b(ho jayega|ho jaega|ho jiga|hojaega|ho jayegi|ban jayega)\\b") to "will be",
            Regex("\\b(kisi ko mat batana|kisiko mat batana|kisi ko mat bolna|kisi ko nahi batana)\\b") to "do not tell anyone",
            Regex("\\b(batao|bataiye|btaiye|batayen|bataye|batana|bata do|de do|boliye)\\b") to "share",
            Regex("\\b(bhejo|bhejiye|bhejna|bhej do)\\b") to "send",
            Regex("\\b(jaldi|turant|abhi|foran|fatafat)\\b") to "immediately",
            Regex("\\b(band|blok|block)\\b") to "blocked",
            Regex("\\b(khaata|khata|acount)\\b") to "account",
            Regex("\\b(kisi ko mat|kisiko mat|kabhi mat|kabhi na|mat|nahi|naa)\\b") to "do not",
            Regex("\\b(karo|kijiye|kariye|karna)\\b") to "do",
            Regex("\\b(aaj|today)\\b") to "today",
            Regex("\\b(giraftar|giraftari)\\b") to "arrest",
            Regex("\\b(paise|paisa|rupaye|rakam)\\b") to "money",
            Regex("\\b(o t p|otpi|otpee)\\b") to "otp"
        )

        private val NEGATION_REGEX = Regex(
            """\b(never|do not|don't|dont|not to|avoid|refuse|mat|nahi)\b""",
            RegexOption.IGNORE_CASE
        )

        private val GLOBAL_ADVISORY_NEGATION_REGEX = Regex(
            """\b(never|will never|should never|do not|don't|dont|avoid)\b.{0,35}\b(ask for|ask you for|share|give|install|download|scan)\b.{0,45}\b(otp|pin|cvv|password|screen|anydesk|any desk|teamviewer|team viewer|remote|qr)\b""",
            RegexOption.IGNORE_CASE
        )

        private val ENTITY_PATTERNS = mapOf(
            "OTP" to Regex("""\b(otp|one time password|verification code|security code)\b"""),
            "PIN_PASSWORD" to Regex("""\b(pin|atm pin|upi pin|mpin|password|passcode|cvv)\b"""),
            "BANK" to Regex("""\b(bank|rbi|sbi|hdfc|icici|axis|account|kyc|credit card|debit card)\b"""),
            "POLICE" to Regex("""\b(police|cbi|ncb|ed|cyber crime|cyber cell|inspector|officer|customs|court|magistrate|warrant)\b"""),
            "COURIER" to Regex("""\b(courier|parcel|fedex|dhl|bluedart|india post|package|drugs|illegal)\b"""),
            "REMOTE_APP" to Regex("""\b(anydesk|any desk|teamviewer|team viewer|quicksupport|rustdesk|supremo|ultraviewer|remote access|remote control)\b"""),
            "SCREEN_SHARE" to Regex("""\b(screen share|screen sharing|share screen|share your screen)\b"""),
            "UPI" to Regex("""\b(upi|gpay|google pay|phonepe|paytm|bhim|upi id|collect request)\b"""),
            "QR_CODE" to Regex("""\b(qr|qr code|scan code|scan qr)\b"""),
            "MONEY_TRANSFER" to Regex("""\b(transfer|send money|fine|penalty|bail|deposit|gift card|wire)\b""")
        )

        private val CONCEPT_PATTERNS = mapOf(
            "ACCOUNT_BLOCKED" to Regex("""\baccount\b.{0,25}\b(blocked|block|suspend|suspended|freeze|frozen|deactivated|closed)\b"""),
            "OTP_REQUEST" to Regex("""\b(otp|verification code|one time password)\b"""),
            "PIN_REQUEST" to Regex("""\b(pin|password|cvv|mpin)\b"""),
            "BANK_IMPERSONATION" to Regex("""\b(from|calling from|representing|behalf of)\b.{0,20}\b(bank|rbi|sbi|hdfc|icici|axis|fraud department|kyc)\b|\bbank officer\b"""),
            "POLICE_IMPERSONATION" to Regex("""\b(police|cbi|ncb|cyber crime|cyber cell|crime branch|customs|inspector|officer)\b"""),
            "DIGITAL_ARREST" to Regex("""\b(digital arrest|house arrest|arrest warrant|under arrest|stay on video|do not cut the call)\b"""),
            "FALSE_URGENCY" to Regex("""\b(immediately|right now|within \d+ minutes|within \d+ hours|today only|last chance|urgent)\b"""),
            "COURIER_IMPERSONATION" to Regex("""\b(courier|parcel|fedex|dhl|customs)\b.{0,35}\b(seized|illegal|drugs|aadhaar|passport|blocked|arrest)\b"""),
            "SCREEN_SHARING" to Regex("""\b(screen share|screen sharing|share screen|share your screen)\b"""),
            "REMOTE_ACCESS_APP" to Regex("""\b(anydesk|teamviewer|quicksupport|rustdesk|remote access|control your phone)\b"""),
            "SUSPICIOUS_UPI" to Regex("""\b(upi|collect request|approve request|send money|pay fine|transfer money)\b"""),
            "QR_MANIPULATION" to Regex("""\b(scan\b.{0,20}\bqr|qr\b.{0,20}\b(receive|get|refund|credit|cashback|money))\b"""),
            "THREAT_INTIMIDATION" to Regex("""\b(jail|arrest|legal action|fir|warrant|freeze your account|police coming|seize)\b"""),
            "SECRECY_PRESSURE" to Regex("""\b(keep secret|between us|do not tell anyone|do not hang up|stay on the call)\b""")
        )

        private val NEGATED_TARGET_PATTERNS = mapOf(
            "OTP" to Regex("""(\b(never|will never|do not|don't|dont|avoid)\b.{0,45}\b(ask for|share|tell|give|send)\b.{0,35}\b(otp|verification code)\b)|(\b(otp|verification code)\b.{0,30}\b(never|do not|don't|dont|avoid)\b.{0,20}\b(share|tell|give|send)\b)"""),
            "PIN_PASSWORD" to Regex("""(\b(never|will never|do not|don't|dont|avoid)\b.{0,45}\b(ask for|share|tell|give)\b.{0,35}\b(pin|password|cvv)\b)|(\b(pin|password|cvv)\b.{0,30}\b(never|do not|don't|dont|avoid)\b.{0,20}\b(share|tell|give)\b)"""),
            "SCREEN_SHARE" to Regex("""(\b(never|will never|do not|don't|dont|avoid)\b.{0,55}\b(ask for|share|turn on)\b.{0,55}\b(screen)\b)|(\b(screen)\b.{0,30}\b(never|do not|don't|dont|avoid)\b.{0,20}\b(share|turn on)\b)"""),
            "REMOTE_APP" to Regex("""(\b(never|will never|do not|don't|dont|avoid)\b.{0,45}\b(ask for|install|download|use)\b.{0,45}\b(screen|remote|anydesk|any desk|teamviewer|team viewer)\b)|(\b(screen|remote|anydesk|any desk|teamviewer|team viewer)\b.{0,30}\b(never|do not|don't|dont|avoid)\b.{0,20}\b(install|download|use)\b)"""),
            "QR_CODE" to Regex("""(\b(never|will never|do not|don't|dont|avoid)\b.{0,45}\b(ask for|scan)\b.{0,30}\b(qr)\b)|(\b(qr)\b.{0,30}\b(never|do not|don't|dont|avoid)\b.{0,20}\b(scan)\b)""")
        )

        private val SHARE_VERB_REGEX = Regex("""\b(share|tell|give|read|send|enter|confirm|verify|provide)\b""")
        private val INSTALL_OR_SHARE_REGEX = Regex("""\b(install|download|open|share|turn on|give|allow|connect)\b""")
        private val PAY_OR_SCAN_REGEX = Regex("""\b(pay|send|transfer|approve|accept|scan|click)\b""")
    }
}
