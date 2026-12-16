package com.scamshield.app.messages

import android.content.Intent

data class ParsedSharedMessage(
    val isShareIntent: Boolean = false,
    val text: String = ""
)

object ShareMessageIntentParser {

    fun parse(intent: Intent?): ParsedSharedMessage {
        if (intent == null) return ParsedSharedMessage()
        if (intent.action != Intent.ACTION_SEND) return ParsedSharedMessage()

        val sharedBody = intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty().trim()
        val subject = intent.getStringExtra(Intent.EXTRA_SUBJECT).orEmpty().trim()
        val combined = when {
            sharedBody.isNotEmpty() && subject.isNotEmpty() && !sharedBody.contains(subject, ignoreCase = true) ->
                "$subject: $sharedBody"
            sharedBody.isNotEmpty() -> sharedBody
            else -> subject
        }
        return if (combined.isNotEmpty()) {
            ParsedSharedMessage(isShareIntent = true, text = combined)
        } else {
            ParsedSharedMessage()
        }
    }
}
