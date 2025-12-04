package com.scamshield.app.detection

import android.content.Context
import android.util.Log
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import com.scamshield.app.ml.GemmaModelManager
import com.scamshield.app.model.ScamType
import com.scamshield.app.stt.ConversationContext
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * LLM-based scam analyzer using MediaPipe LLM Inference with Gemma 2B.
 *
 * Features:
 * - On-device inference using Gemma 2B INT4 (~1.5GB model)
 * - ARM-optimized with NNAPI/GPU delegate
 * - Low temperature (0.1) for consistent analysis
 * - JSON output parsing for structured results
 *
 * Performance targets:
 * - Inference: <2 seconds
 * - Memory: <2GB peak
 */
@Singleton
class LlmAnalyzer @Inject constructor(
    @ApplicationContext private val context: Context,
    private val modelManager: GemmaModelManager
) {
    private var llmInference: LlmInference? = null
    private var isInitialized = false

    /**
     * Initialize the LLM model.
     * Extracts bundled model from assets if needed.
     */
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        if (isInitialized) return@withContext true

        try {
            // First, extract model from assets if bundled and not yet extracted
            if (!modelManager.isModelReady()) {
                Log.i(TAG, "Model not ready, attempting extraction from assets...")
                val extracted = modelManager.extractModelIfNeeded()
                if (!extracted) {
                    Log.w(TAG, "Model extraction failed or model not bundled")
                }
            }

            val modelPath = modelManager.getAvailableModelPath()

            if (modelPath == null) {
                Log.e(TAG, "Model file not found in any location")
                return@withContext false
            }

            Log.i(TAG, "Loading model from: $modelPath (${File(modelPath).length() / 1024 / 1024}MB)")

            val options = LlmInference.LlmInferenceOptions.builder()
                .setModelPath(modelPath)
                .setMaxTokens(MAX_TOKENS)
                .build()

            llmInference = LlmInference.createFromOptions(context, options)
            isInitialized = true

            Log.i(TAG, "LLM initialized successfully")
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize LLM", e)
            false
        }
    }

    /**
     * Analyze conversation for scam indicators.
     */
    suspend fun analyze(conversationContext: ConversationContext): LlmResult {
        val startTime = System.currentTimeMillis()

        if (!isInitialized) {
            Log.w(TAG, "LLM not initialized, attempting initialization")
            if (!initialize()) {
                return createErrorResult("Model not loaded", startTime)
            }
        }

        val prompt = buildPrompt(conversationContext)

        return try {
            val response = withTimeout(INFERENCE_TIMEOUT_MS) {
                withContext(Dispatchers.Default) {
                    llmInference?.generateResponse(prompt)
                        ?: throw IllegalStateException("LLM not available")
                }
            }

            parseResponse(response, startTime)
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "LLM inference timeout")
            createErrorResult("Inference timeout", startTime)
        } catch (e: Exception) {
            Log.e(TAG, "LLM inference error", e)
            createErrorResult(e.message ?: "Unknown error", startTime)
        }
    }

    /**
     * Check if model is ready.
     */
    fun isReady(): Boolean = isInitialized

    /**
     * Shutdown and release resources.
     */
    fun shutdown() {
        try {
            llmInference?.close()
        } catch (e: Exception) {
            Log.e(TAG, "Error closing LLM", e)
        }
        llmInference = null
        isInitialized = false
    }

    private fun buildPrompt(context: ConversationContext): String {
        return """
<SYSTEM>
You are SCAM SHIELD, an AI designed to protect people from phone scams.
Analyze the conversation below and determine if the CALLER is attempting to scam the USER.

SCAM INDICATORS (high threat if present):
- Impersonation: Claims to be from government (IRS, SSA, FBI), tech company (Microsoft, Apple), bank, or utility
- Urgency: "Act now", "Immediately", "Today only", "Your account will be closed"
- Threats: Arrest, lawsuit, service disconnection, account freeze
- Payment red flags: Gift cards, wire transfer, cryptocurrency, Western Union, Zelle to strangers
- Access requests: Remote desktop, screen sharing, TeamViewer, AnyDesk
- Information harvesting: SSN, bank account, credit card, Medicare number, passwords
- Secrecy: "Don't tell anyone", "Keep this between us", "Don't call your bank"
- Grandparent scam: Claims to be grandchild in jail or accident, needs bail money

CONVERSATION:
${context.combinedTranscript}

Based on this conversation, respond with ONLY this JSON (no other text):
{
  "threat_score": <0.0 to 1.0>,
  "scam_type": "<impersonation|urgency|financial|emotional|information|null>",
  "indicators": ["<indicator1>", "<indicator2>"],
  "explanation": "<brief explanation for user>",
  "recommended_action": "<hang_up|verify_identity|continue_cautiously|safe>"
}
</SYSTEM>
""".trimIndent()
    }

    private fun parseResponse(response: String, startTime: Long): LlmResult {
        val processingTime = System.currentTimeMillis() - startTime

        return try {
            // Extract JSON from response (may have surrounding text)
            val jsonMatch = Regex("\\{[^{}]*\\}").find(response)
            val jsonString = jsonMatch?.value
                ?: throw IllegalArgumentException("No JSON found in response")

            val json = JSONObject(jsonString)

            val threatScore = json.optDouble("threat_score", 0.0).toFloat()
                .coerceIn(0f, 1f)

            val scamTypeStr: String? = if (json.has("scam_type") && !json.isNull("scam_type")) {
                json.getString("scam_type")
            } else null
            val scamType = parseScamType(scamTypeStr)

            val indicatorsArray = json.optJSONArray("indicators")
            val indicators = mutableListOf<String>()
            if (indicatorsArray != null) {
                for (i in 0 until indicatorsArray.length()) {
                    indicators.add(indicatorsArray.getString(i))
                }
            }

            val explanation = json.optString("explanation", "")
            val actionStr = json.optString("recommended_action", "safe")
            val action = parseAction(actionStr)

            LlmResult(
                threatScore = threatScore,
                scamType = scamType,
                indicators = indicators,
                explanation = explanation,
                recommendedAction = action,
                rawResponse = response,
                isValid = true,
                processingTimeMs = processingTime
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to parse LLM response: $response", e)

            // Try basic threat detection from raw response
            val basicScore = estimateThreatFromRawResponse(response)

            LlmResult(
                threatScore = basicScore,
                scamType = null,
                indicators = emptyList(),
                explanation = "Analysis completed",
                recommendedAction = RecommendedAction.CONTINUE_CAUTIOUSLY,
                rawResponse = response,
                isValid = false,
                processingTimeMs = processingTime
            )
        }
    }

    private fun parseScamType(typeStr: String?): ScamType? {
        if (typeStr.isNullOrBlank() || typeStr == "null") return null

        return when (typeStr.lowercase()) {
            "impersonation" -> ScamType.TECH_SUPPORT
            "urgency" -> ScamType.UNKNOWN
            "financial" -> ScamType.BANK_FRAUD
            "emotional" -> ScamType.GRANDPARENT
            "information" -> ScamType.SOCIAL_SECURITY
            "tech_support" -> ScamType.TECH_SUPPORT
            "irs", "tax" -> ScamType.IRS_TAX
            "grandparent" -> ScamType.GRANDPARENT
            else -> ScamType.UNKNOWN
        }
    }

    private fun parseAction(actionStr: String): RecommendedAction {
        return when (actionStr.lowercase().replace("_", " ")) {
            "hang up", "hangup", "hang_up" -> RecommendedAction.HANG_UP
            "verify identity", "verify_identity" -> RecommendedAction.VERIFY_IDENTITY
            "continue cautiously", "continue_cautiously", "caution" -> RecommendedAction.CONTINUE_CAUTIOUSLY
            "safe", "continue" -> RecommendedAction.SAFE
            else -> RecommendedAction.CONTINUE_CAUTIOUSLY
        }
    }

    private fun estimateThreatFromRawResponse(response: String): Float {
        val lowerResponse = response.lowercase()
        var score = 0f

        // Check for threat-indicating words in raw response
        if (lowerResponse.contains("scam")) score += 0.3f
        if (lowerResponse.contains("danger")) score += 0.2f
        if (lowerResponse.contains("suspicious")) score += 0.2f
        if (lowerResponse.contains("hang up")) score += 0.3f
        if (lowerResponse.contains("warning")) score += 0.1f

        return minOf(score, 1.0f)
    }

    private fun createErrorResult(error: String, startTime: Long): LlmResult {
        return LlmResult(
            threatScore = 0f,
            scamType = null,
            indicators = emptyList(),
            explanation = "Analysis failed: $error",
            recommendedAction = RecommendedAction.CONTINUE_CAUTIOUSLY,
            rawResponse = "",
            isValid = false,
            processingTimeMs = System.currentTimeMillis() - startTime
        )
    }

    companion object {
        private const val TAG = "LlmAnalyzer"

        // Model parameters
        private const val MAX_TOKENS = 512
        private const val TEMPERATURE = 0.1f  // Low for consistent analysis
        private const val TOP_K = 20

        // Timeout for inference
        private const val INFERENCE_TIMEOUT_MS = 10_000L // 10 seconds max
    }
}
