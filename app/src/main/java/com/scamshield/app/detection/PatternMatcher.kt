package com.scamshield.app.detection

import com.scamshield.app.model.RiskIndicator
import com.scamshield.app.model.RiskIndicatorType
import com.scamshield.app.model.ScamType
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Rule-based pattern matcher for scam detection.
 * Provides fast, deterministic detection as backup to LLM.
 *
 * Pattern Categories:
 * - IMPERSONATION: Microsoft, Apple, IRS, SSA, FBI, bank, tech support
 * - URGENCY: "act now", "immediately", "arrest", "account suspended"
 * - FINANCIAL: gift cards, wire transfer, bitcoin, Zelle, Western Union
 * - REMOTE ACCESS: TeamViewer, AnyDesk, "remote access", "screen sharing"
 * - INFO HARVESTING: SSN, bank account, password, PIN, date of birth
 *
 * Scoring: Each category has a weight (0-0.30), matches accumulate.
 * Final score normalized to 0.0-1.0.
 */
@Singleton
class PatternMatcher @Inject constructor() {

    /**
     * Analyze transcript and return pattern match result.
     */
    fun analyze(transcript: String): PatternResult {
        val startTime = System.currentTimeMillis()

        if (transcript.isBlank()) {
            return PatternResult(
                score = 0f,
                matchedCategories = emptyList(),
                matchedPatterns = emptyList(),
                processingTimeMs = 0
            )
        }

        val normalizedText = transcript.lowercase()
        val matchedPatterns = mutableListOf<MatchedPattern>()
        val categoryScores = mutableMapOf<PatternCategory, Float>()

        // Check each pattern category
        SCAM_PATTERNS.forEach { (category, patterns) ->
            var categoryScore = 0f

            patterns.forEach { patternDef ->
                val matches = patternDef.regex.findAll(normalizedText)
                matches.forEach { match ->
                    matchedPatterns.add(
                        MatchedPattern(
                            category = category.name,
                            pattern = patternDef.description,
                            matchedText = match.value,
                            weight = patternDef.weight
                        )
                    )
                    categoryScore += patternDef.weight
                }
            }

            if (categoryScore > 0) {
                // Cap category score at its max weight
                categoryScores[category] = minOf(categoryScore, category.weight)
            }
        }

        // Calculate final score
        val rawScore = categoryScores.values.sum()
        val finalScore = minOf(rawScore, 1.0f)

        val processingTime = System.currentTimeMillis() - startTime

        return PatternResult(
            score = finalScore,
            matchedCategories = categoryScores.keys.toList(),
            matchedPatterns = matchedPatterns,
            processingTimeMs = processingTime
        )
    }

    /**
     * Find all pattern matches in transcript.
     */
    fun findPatterns(transcript: String): List<String> {
        val result = analyze(transcript)
        return result.matchedPatterns.map { it.matchedText }
    }

    /**
     * Detect the most likely scam type from patterns.
     */
    fun detectScamType(transcript: String): ScamType {
        val result = analyze(transcript)

        if (result.matchedCategories.isEmpty()) {
            return ScamType.UNKNOWN
        }

        // Find the category with highest score
        val topCategory = result.matchedPatterns
            .groupBy { it.category }
            .mapValues { (_, patterns) -> patterns.sumOf { it.weight.toDouble() } }
            .maxByOrNull { it.value }
            ?.key

        return when (topCategory) {
            "IMPERSONATION" -> detectImpersonationType(transcript)
            "FINANCIAL_REQUEST" -> ScamType.BANK_FRAUD
            "REMOTE_ACCESS" -> ScamType.TECH_SUPPORT
            "INFO_HARVESTING" -> ScamType.SOCIAL_SECURITY
            "URGENCY" -> ScamType.UNKNOWN
            "SECRECY" -> ScamType.GRANDPARENT
            "EMOTIONAL" -> ScamType.GRANDPARENT
            else -> ScamType.UNKNOWN
        }
    }

    /**
     * Find risk indicators in transcript.
     */
    fun findRiskIndicators(transcript: String): List<RiskIndicator> {
        val result = analyze(transcript)
        val indicators = mutableListOf<RiskIndicator>()

        result.matchedPatterns.forEach { match ->
            val indicatorType = when (match.category) {
                "IMPERSONATION" -> RiskIndicatorType.AUTHORITY_CLAIM
                "URGENCY" -> RiskIndicatorType.URGENCY
                "FINANCIAL_REQUEST" -> RiskIndicatorType.MONEY_REQUEST
                "REMOTE_ACCESS" -> RiskIndicatorType.PERSONAL_INFO
                "INFO_HARVESTING" -> RiskIndicatorType.PERSONAL_INFO
                "SECRECY" -> RiskIndicatorType.SECRECY
                "EMOTIONAL" -> RiskIndicatorType.THREAT
                else -> RiskIndicatorType.URGENCY
            }

            indicators.add(
                RiskIndicator(
                    type = indicatorType,
                    phrase = match.matchedText,
                    weight = match.weight
                )
            )
        }

        return indicators.distinctBy { it.phrase }
    }

    /**
     * Quick check if transcript contains any scam patterns.
     */
    fun containsScamPatterns(transcript: String): Boolean {
        val normalizedText = transcript.lowercase()

        return QUICK_CHECK_PATTERNS.any { pattern ->
            pattern.containsMatchIn(normalizedText)
        }
    }

    /**
     * Get explanation of matched patterns for user.
     */
    fun getExplanation(result: PatternResult): String {
        if (result.matchedPatterns.isEmpty()) {
            return "No suspicious patterns detected."
        }

        val categoryDescriptions = result.matchedCategories.map { category ->
            when (category) {
                PatternCategory.IMPERSONATION -> "The caller claims to be from an official organization"
                PatternCategory.URGENCY -> "The caller is pressuring you to act quickly"
                PatternCategory.FINANCIAL_REQUEST -> "The caller is asking for money or payment"
                PatternCategory.REMOTE_ACCESS -> "The caller wants access to your computer"
                PatternCategory.INFO_HARVESTING -> "The caller is asking for personal information"
                PatternCategory.SECRECY -> "The caller wants you to keep this secret"
                PatternCategory.EMOTIONAL -> "The caller is trying to scare or worry you"
            }
        }

        return categoryDescriptions.joinToString(". ") + "."
    }

    private fun detectImpersonationType(transcript: String): ScamType {
        val lowerText = transcript.lowercase()
        return when {
            lowerText.containsAny("irs", "tax", "internal revenue") -> ScamType.IRS_TAX
            lowerText.containsAny("social security", "ssa", "medicare") -> ScamType.SOCIAL_SECURITY
            lowerText.containsAny("microsoft", "windows", "apple", "tech support") -> ScamType.TECH_SUPPORT
            lowerText.containsAny("bank", "credit card", "fraud department") -> ScamType.BANK_FRAUD
            lowerText.containsAny("grandson", "granddaughter", "grandchild", "nephew", "niece") -> ScamType.GRANDPARENT
            lowerText.containsAny("electric", "gas", "utility", "power company") -> ScamType.UTILITY
            lowerText.containsAny("lottery", "prize", "winner", "sweepstakes") -> ScamType.LOTTERY_PRIZE
            else -> ScamType.UNKNOWN
        }
    }

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it) }

    companion object {
        /**
         * Pattern definition with regex, description, and weight.
         */
        data class PatternDef(
            val regex: Regex,
            val description: String,
            val weight: Float
        )

        /**
         * All scam patterns organized by category.
         */
        val SCAM_PATTERNS: Map<PatternCategory, List<PatternDef>> = mapOf(
            PatternCategory.IMPERSONATION to listOf(
                PatternDef(
                    Regex("this is (microsoft|apple|amazon|google|irs|social security|fbi|police)", RegexOption.IGNORE_CASE),
                    "Claims to be from known organization",
                    0.15f
                ),
                PatternDef(
                    Regex("calling from (your bank|the government|tech support|customer service)", RegexOption.IGNORE_CASE),
                    "Claims official affiliation",
                    0.12f
                ),
                PatternDef(
                    Regex("(official|urgent) (notice|warning|alert|message)", RegexOption.IGNORE_CASE),
                    "Uses official-sounding language",
                    0.08f
                ),
                PatternDef(
                    Regex("(officer|agent|inspector|investigator) (\\w+)", RegexOption.IGNORE_CASE),
                    "Claims authority title",
                    0.10f
                ),
                PatternDef(
                    Regex("(internal revenue|social security administration|federal bureau)", RegexOption.IGNORE_CASE),
                    "Mentions government agency",
                    0.12f
                )
            ),

            PatternCategory.URGENCY to listOf(
                PatternDef(
                    Regex("(act|do it|pay|send|respond).{0,15}(now|immediately|today|right away)", RegexOption.IGNORE_CASE),
                    "Demands immediate action",
                    0.12f
                ),
                PatternDef(
                    Regex("(arrest|warrant|police|jail).{0,20}(today|coming|on the way|immediately)", RegexOption.IGNORE_CASE),
                    "Threatens arrest",
                    0.15f
                ),
                PatternDef(
                    Regex("account.{0,15}(suspend|clos|freez|terminat|cancel)", RegexOption.IGNORE_CASE),
                    "Threatens account action",
                    0.10f
                ),
                PatternDef(
                    Regex("(last|final|only) (chance|warning|opportunity|notice)", RegexOption.IGNORE_CASE),
                    "Creates false urgency",
                    0.10f
                ),
                PatternDef(
                    Regex("(within|in).{0,5}(24|48|72) hours", RegexOption.IGNORE_CASE),
                    "Sets artificial deadline",
                    0.08f
                )
            ),

            PatternCategory.FINANCIAL_REQUEST to listOf(
                PatternDef(
                    Regex("(buy|get|purchase|go get).{0,15}gift card", RegexOption.IGNORE_CASE),
                    "Requests gift card payment",
                    0.20f
                ),
                PatternDef(
                    Regex("(wire|transfer|send).{0,15}(money|funds|payment|dollars)", RegexOption.IGNORE_CASE),
                    "Requests wire transfer",
                    0.18f
                ),
                PatternDef(
                    Regex("(bitcoin|crypto|cryptocurrency|zelle|venmo|cashapp)", RegexOption.IGNORE_CASE),
                    "Requests cryptocurrency or payment app",
                    0.15f
                ),
                PatternDef(
                    Regex("western union|moneygram", RegexOption.IGNORE_CASE),
                    "Requests money transfer service",
                    0.18f
                ),
                PatternDef(
                    Regex("read.{0,10}(numbers|code|pin).{0,10}(back|to me)", RegexOption.IGNORE_CASE),
                    "Asks for card/code numbers",
                    0.20f
                ),
                PatternDef(
                    Regex("(itunes|google play|steam|amazon).{0,10}(card|gift)", RegexOption.IGNORE_CASE),
                    "Mentions specific gift cards",
                    0.18f
                )
            ),

            PatternCategory.REMOTE_ACCESS to listOf(
                PatternDef(
                    Regex("(remote|screen).{0,10}(access|control|sharing|share)", RegexOption.IGNORE_CASE),
                    "Requests remote access",
                    0.18f
                ),
                PatternDef(
                    Regex("(teamviewer|anydesk|logmein|ultraviewer|supremo)", RegexOption.IGNORE_CASE),
                    "Mentions remote access software",
                    0.20f
                ),
                PatternDef(
                    Regex("download.{0,15}(this|software|program|app|tool)", RegexOption.IGNORE_CASE),
                    "Requests software download",
                    0.12f
                ),
                PatternDef(
                    Regex("(let me|i will|going to|need to).{0,15}(connect|access|control|fix)", RegexOption.IGNORE_CASE),
                    "Wants to connect to device",
                    0.15f
                ),
                PatternDef(
                    Regex("(virus|malware|hacker|infected).{0,20}(computer|device|system)", RegexOption.IGNORE_CASE),
                    "Claims virus/infection",
                    0.12f
                )
            ),

            PatternCategory.INFO_HARVESTING to listOf(
                PatternDef(
                    Regex("(social security|ssn|social).{0,10}number", RegexOption.IGNORE_CASE),
                    "Asks for SSN",
                    0.18f
                ),
                PatternDef(
                    Regex("(bank|account|routing).{0,10}number", RegexOption.IGNORE_CASE),
                    "Asks for bank info",
                    0.15f
                ),
                PatternDef(
                    Regex("(verify|confirm|validate).{0,15}(identity|account|information)", RegexOption.IGNORE_CASE),
                    "Requests identity verification",
                    0.10f
                ),
                PatternDef(
                    Regex("(password|pin|security).{0,10}(code|number)", RegexOption.IGNORE_CASE),
                    "Asks for password/PIN",
                    0.15f
                ),
                PatternDef(
                    Regex("(date of birth|birthday|mother.{0,5}maiden)", RegexOption.IGNORE_CASE),
                    "Asks for personal details",
                    0.10f
                ),
                PatternDef(
                    Regex("(credit card|debit card|card number)", RegexOption.IGNORE_CASE),
                    "Asks for card info",
                    0.15f
                )
            ),

            PatternCategory.SECRECY to listOf(
                PatternDef(
                    Regex("(don't|do not).{0,10}tell (anyone|family|bank|police)", RegexOption.IGNORE_CASE),
                    "Demands secrecy",
                    0.15f
                ),
                PatternDef(
                    Regex("(keep|stay).{0,10}(secret|between us|quiet|private)", RegexOption.IGNORE_CASE),
                    "Asks to keep secret",
                    0.12f
                ),
                PatternDef(
                    Regex("(don't|do not).{0,10}(hang up|call.{0,5}back|contact)", RegexOption.IGNORE_CASE),
                    "Prevents verification",
                    0.10f
                )
            ),

            PatternCategory.EMOTIONAL to listOf(
                PatternDef(
                    Regex("(grandson|granddaughter|grandchild|nephew|niece).{0,20}(jail|accident|trouble|hospital)", RegexOption.IGNORE_CASE),
                    "Grandparent scam pattern",
                    0.18f
                ),
                PatternDef(
                    Regex("(bail|bond).{0,10}(money|payment|cash)", RegexOption.IGNORE_CASE),
                    "Bail money request",
                    0.15f
                ),
                PatternDef(
                    Regex("(don't|do not).{0,10}tell (mom|dad|parents|mother|father)", RegexOption.IGNORE_CASE),
                    "Family secrecy request",
                    0.12f
                ),
                PatternDef(
                    Regex("(help|save|rescue).{0,10}(me|him|her|them)", RegexOption.IGNORE_CASE),
                    "Emergency appeal",
                    0.08f
                )
            )
        )

        /**
         * Quick check patterns for fast screening.
         */
        val QUICK_CHECK_PATTERNS = listOf(
            Regex("gift card", RegexOption.IGNORE_CASE),
            Regex("wire transfer", RegexOption.IGNORE_CASE),
            Regex("social security", RegexOption.IGNORE_CASE),
            Regex("(irs|internal revenue)", RegexOption.IGNORE_CASE),
            Regex("arrest warrant", RegexOption.IGNORE_CASE),
            Regex("(teamviewer|anydesk|remote access)", RegexOption.IGNORE_CASE),
            Regex("(bitcoin|cryptocurrency)", RegexOption.IGNORE_CASE),
            Regex("don't tell anyone", RegexOption.IGNORE_CASE),
            Regex("act (now|immediately)", RegexOption.IGNORE_CASE)
        )
    }
}
