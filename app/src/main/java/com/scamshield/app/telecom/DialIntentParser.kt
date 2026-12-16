package com.scamshield.app.telecom

import android.content.Intent
import android.net.Uri

/**
 * Parsed result from an incoming Android dial intent (e.g. ACTION_DIAL with tel: URI).
 */
data class ParsedDialIntent(
    val isDialIntent: Boolean = false,
    val phoneNumber: String = "",
    val rawUri: String? = null
)

/**
 * Extracts dial intent metadata and phone numbers from ACTION_DIAL / tel: URIs.
 */
object DialIntentParser {

    fun parse(intent: Intent?): ParsedDialIntent {
        if (intent == null) return ParsedDialIntent()

        val action = intent.action
        val data = intent.data
        val isDialAction = action == Intent.ACTION_DIAL
        val isTelViewAction = action == Intent.ACTION_VIEW && data?.scheme.equals("tel", ignoreCase = true)

        if (!isDialAction && !isTelViewAction) {
            return ParsedDialIntent()
        }

        val extracted = extractPhoneNumber(data)
        return ParsedDialIntent(
            isDialIntent = true,
            phoneNumber = extracted,
            rawUri = data?.toString()
        )
    }

    fun extractPhoneNumber(uri: Uri?): String {
        if (uri == null) return ""
        val schemeSpecific = if (uri.scheme.equals("tel", ignoreCase = true)) {
            Uri.decode(uri.schemeSpecificPart.orEmpty())
        } else {
            return ""
        }
        // Strip query/post-dial annotations only if needed while keeping valid dial characters.
        val beforeQuery = schemeSpecific.substringBefore('?')
        return sanitizeDialString(beforeQuery)
    }

    fun sanitizeDialString(input: String): String {
        if (input.isBlank()) return ""
        val allowed = StringBuilder(input.length)
        input.forEachIndexed { index, ch ->
            val keep = ch.isDigit() ||
                (ch == '+' && allowed.isEmpty() && index >= 0) ||
                ch == '*' ||
                ch == '#' ||
                ch == ',' ||
                ch == ';'
            if (keep) {
                allowed.append(ch)
            }
        }
        return allowed.toString()
    }
}
