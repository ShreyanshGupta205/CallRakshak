package com.scamshield.app

import com.scamshield.app.detection.PatternMatcher
import com.scamshield.app.detection.ScoreFusion
import com.scamshield.app.detection.ThreatClassifier
import com.scamshield.app.model.ThreatLevel
import com.scamshield.app.stt.ConversationWindow
import com.scamshield.app.stt.Speaker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallRakshakCoreRegressionTest {

    @Test
    fun patternMatcher_detectsBaselineScamAndSafeTexts() {
        val matcher = PatternMatcher()
        val scam = matcher.analyze(
            "This is Microsoft tech support. Download TeamViewer immediately and buy gift cards."
        )
        assertTrue(scam.score >= 0.4f)
        assertTrue(scam.matchedPatterns.isNotEmpty())

        val safe = matcher.analyze("Hey, see you at dinner around 8 PM.")
        assertEquals(0f, safe.score, 0.001f)
        assertTrue(safe.matchedPatterns.isEmpty())
    }

    @Test
    fun scoreFusionAndClassifier_fallBackToPatternWhenLlmMissing() {
        val matcher = PatternMatcher()
        val fusion = ScoreFusion()
        val classifier = ThreatClassifier()

        val patternResult = matcher.analyze(
            "Calling from your bank. Your account will be suspended. Read the PIN code back to me."
        )
        val fused = fusion.fuse(llmResult = null, patternResult = patternResult)
        val classified = classifier.classify(fused)

        assertFalse(fused.usedLlm)
        assertTrue(fused.usedPattern)
        assertTrue(classified.level >= ThreatLevel.LOW)
    }

    @Test
    fun conversationWindow_preservesSpeakerLabels() {
        val now = System.currentTimeMillis()
        val window = ConversationWindow()
        window.addTranscription("Hello from bank", 0.9f, Speaker.CALLER, now - 1500L, now - 1000L)
        window.addTranscription("Wait why?", 0.9f, Speaker.USER, now - 800L, now - 200L)

        val context = window.getContext()
        assertEquals(1, context.callerUtterances.size)
        assertEquals(1, context.userUtterances.size)
        assertTrue(context.combinedTranscript.contains("CALLER: Hello from bank"))
        assertTrue(context.combinedTranscript.contains("USER: Wait why?"))
    }
}
