package com.scamshield.app.stt

/**
 * Text preprocessing for LLM analysis.
 *
 * Cleans up raw speech-to-text output:
 * - Removes filler words (um, uh, er, like)
 * - Normalizes case for proper sentences
 * - Fixes common STT errors
 * - Adds basic punctuation
 *
 * Produces cleaner text that's easier for the LLM to analyze.
 */
class TextProcessor {

    /**
     * Process raw STT output into clean text.
     */
    fun process(rawText: String): String {
        if (rawText.isBlank()) return ""

        var text = rawText

        // 1. Remove filler words
        text = removeFillers(text)

        // 2. Fix common STT errors
        text = fixCommonErrors(text)

        // 3. Normalize whitespace
        text = normalizeWhitespace(text)

        // 4. Capitalize sentences
        text = capitalizeSentences(text)

        // 5. Clean up repeated words
        text = removeRepeatedWords(text)

        return text.trim()
    }

    /**
     * Process text and return with metadata.
     */
    fun processWithMetadata(rawText: String): ProcessedText {
        val original = rawText.trim()
        val cleaned = process(rawText)

        val fillerCount = countFillers(original)
        val wasModified = original != cleaned

        return ProcessedText(
            original = original,
            cleaned = cleaned,
            fillerCount = fillerCount,
            wasModified = wasModified
        )
    }

    /**
     * Remove filler words (um, uh, er, like, you know, etc).
     */
    fun removeFillers(text: String): String {
        var result = text.lowercase()

        // Remove fillers with word boundaries
        FILLER_WORDS.forEach { filler ->
            // Match filler at word boundaries
            val pattern = "\\b${Regex.escape(filler)}\\b"
            result = result.replace(Regex(pattern, RegexOption.IGNORE_CASE), " ")
        }

        return result
    }

    /**
     * Fix common speech-to-text errors.
     */
    fun fixCommonErrors(text: String): String {
        var result = text

        // Apply common corrections
        COMMON_CORRECTIONS.forEach { (wrong, correct) ->
            result = result.replace(wrong, correct, ignoreCase = true)
        }

        return result
    }

    /**
     * Normalize whitespace (remove extra spaces, newlines, etc).
     */
    fun normalizeWhitespace(text: String): String {
        return text
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Capitalize first letter of sentences.
     */
    fun capitalizeSentences(text: String): String {
        if (text.isEmpty()) return text

        val sentences = text.split(Regex("(?<=[.!?])\\s+"))
        return sentences.joinToString(" ") { sentence ->
            sentence.trim().replaceFirstChar {
                if (it.isLowerCase()) it.titlecase() else it.toString()
            }
        }
    }

    /**
     * Remove repeated words (stuttering from STT).
     */
    fun removeRepeatedWords(text: String): String {
        val words = text.split(" ")
        if (words.size <= 1) return text

        val result = mutableListOf<String>()
        var lastWord = ""

        for (word in words) {
            if (word.lowercase() != lastWord.lowercase() || word.length > 3) {
                result.add(word)
            }
            lastWord = word
        }

        return result.joinToString(" ")
    }

    /**
     * Add basic punctuation to text.
     */
    fun addPunctuation(text: String): String {
        var result = text.trim()

        // Ensure text ends with punctuation
        if (result.isNotEmpty() && !result.last().let { it == '.' || it == '!' || it == '?' }) {
            result += "."
        }

        // Add periods after obvious sentence endings
        SENTENCE_ENDING_PATTERNS.forEach { pattern ->
            result = result.replace(Regex("($pattern)\\s+(?=[A-Z])")) { match ->
                "${match.groupValues[1]}. "
            }
        }

        return result
    }

    /**
     * Extract key phrases for quick analysis.
     */
    fun extractKeyPhrases(text: String): List<String> {
        val phrases = mutableListOf<String>()
        val lowerText = text.lowercase()

        // Look for scam-related key phrases
        SCAM_KEY_PHRASES.forEach { phrase ->
            if (lowerText.contains(phrase)) {
                phrases.add(phrase)
            }
        }

        return phrases
    }

    /**
     * Count filler words in text.
     */
    fun countFillers(text: String): Int {
        var count = 0
        val lowerText = text.lowercase()

        FILLER_WORDS.forEach { filler ->
            val pattern = "\\b${Regex.escape(filler)}\\b"
            count += Regex(pattern).findAll(lowerText).count()
        }

        return count
    }

    /**
     * Check if text is mostly unintelligible.
     */
    fun isMostlyNoise(text: String): Boolean {
        val cleaned = process(text)
        val words = cleaned.split(" ").filter { it.length > 2 }
        return words.size < 2
    }

    companion object {
        private val FILLER_WORDS = listOf(
            "um", "uh", "er", "ah", "like",
            "you know", "i mean", "basically",
            "actually", "literally", "honestly",
            "so yeah", "right", "okay so",
            "well", "hmm", "huh"
        )

        private val COMMON_CORRECTIONS = mapOf(
            "gonna" to "going to",
            "wanna" to "want to",
            "gotta" to "got to",
            "kinda" to "kind of",
            "sorta" to "sort of",
            "dunno" to "don't know",
            "coulda" to "could have",
            "shoulda" to "should have",
            "woulda" to "would have",
            "lemme" to "let me",
            "gimme" to "give me"
        )

        private val SENTENCE_ENDING_PATTERNS = listOf(
            "thank you",
            "goodbye",
            "okay",
            "all right",
            "got it"
        )

        // Key phrases that might indicate a scam
        private val SCAM_KEY_PHRASES = listOf(
            "social security",
            "irs",
            "tax refund",
            "warrant",
            "arrest",
            "microsoft",
            "apple support",
            "virus",
            "computer",
            "gift card",
            "wire transfer",
            "western union",
            "bitcoin",
            "remote access",
            "teamviewer",
            "anydesk",
            "urgent",
            "immediately",
            "don't tell anyone",
            "keep this secret",
            "your grandson",
            "your granddaughter",
            "in jail",
            "bail money",
            "accident"
        )
    }
}

/**
 * Result of text processing with metadata.
 */
data class ProcessedText(
    val original: String,
    val cleaned: String,
    val fillerCount: Int,
    val wasModified: Boolean
)
