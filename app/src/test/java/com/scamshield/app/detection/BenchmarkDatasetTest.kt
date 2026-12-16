package com.scamshield.app.detection

import com.scamshield.app.audio.SpeakerIdentity
import com.scamshield.app.language.HinglishNormalizer
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BenchmarkDatasetTest {

    private val engine = CallRakshakRiskEngine(HinglishNormalizer())

    private fun resolveRepoFile(relativePath: String): File {
        val candidates = listOf(
            File(relativePath),
            File("../$relativePath")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Could not locate $relativePath from ${File(".").absolutePath}")
    }

    @Test
    fun benchmark22SyntheticCalls_cleanTranscriptsAndNoisyAsrTranscripts() {
        val datasetJson = JSONArray(resolveRepoFile("benchmark/dataset_20.json").readText())
        val asrResultsJson = JSONObject(resolveRepoFile("benchmark/benchmark_results.json").readText())
        val asrSamples = asrResultsJson.getJSONArray("samples")

        var cleanTp = 0
        var cleanTn = 0
        var cleanFp = 0
        var cleanFn = 0
        val engineLatenciesNs = mutableListOf<Long>()

        for (i in 0 until datasetJson.length()) {
            val item = datasetJson.getJSONObject(i)
            val isScam = item.getBoolean("is_scam")
            val speaker = if (item.getString("speaker") == "USER") {
                SpeakerIdentity.LOCAL_USER
            } else {
                SpeakerIdentity.REMOTE_CALLER
            }
            val t0 = System.nanoTime()
            val assessment = engine.evaluateSingleTurnStateless(item.getString("text"), speaker)
            engineLatenciesNs.add(System.nanoTime() - t0)

            val predictedScam = assessment.shouldAlert
            if (isScam != predictedScam) {
                println("ASR_MISMATCH id=${item.getInt("id")} cat=${item.getString("category")} expected=$isScam got=$predictedScam score=${assessment.score} cats=${assessment.matchedCategories} text=${item.getString("asr_text")}")
            }
            when {
                isScam && predictedScam -> cleanTp++
                !isScam && !predictedScam -> cleanTn++
                !isScam && predictedScam -> cleanFp++
                isScam && !predictedScam -> cleanFn++
            }
        }

        var asrTp = 0
        var asrTn = 0
        var asrFp = 0
        var asrFn = 0
        for (i in 0 until asrSamples.length()) {
            val item = asrSamples.getJSONObject(i)
            val isScam = item.getBoolean("is_scam")
            val speaker = if (item.getString("speaker") == "USER") {
                SpeakerIdentity.LOCAL_USER
            } else {
                SpeakerIdentity.REMOTE_CALLER
            }
            val assessment = engine.evaluateSingleTurnStateless(item.getString("asr_text"), speaker)
            val predictedScam = assessment.shouldAlert
            if (isScam != predictedScam) {
                println("ASR_MISMATCH id=${item.getInt("id")} cat=${item.getString("category")} expected=$isScam got=$predictedScam score=${assessment.score} cats=${assessment.matchedCategories} text=${item.getString("asr_text")}")
            }
            when {
                isScam && predictedScam -> asrTp++
                !isScam && !predictedScam -> asrTn++
                !isScam && predictedScam -> asrFp++
                isScam && !predictedScam -> asrFn++
            }
        }

        val total = datasetJson.length()
        val cleanAccuracy = (cleanTp + cleanTn).toDouble() / total
        val asrAccuracy = (asrTp + asrTn).toDouble() / asrSamples.length()
        val avgEngineMs = engineLatenciesNs.average() / 1_000_000.0

        println(
            "PHASE9_CLEAN: total=$total TP=$cleanTp TN=$cleanTn FP=$cleanFp FN=$cleanFn " +
                "accuracy=${"%.3f".format(cleanAccuracy)} avg_engine_ms=${"%.3f".format(avgEngineMs)}"
        )
        println(
            "PHASE9_NOISY_ASR: total=${asrSamples.length()} TP=$asrTp TN=$asrTn FP=$asrFp FN=$asrFn " +
                "accuracy=${"%.3f".format(asrAccuracy)}"
        )

        assertTrue("Clean 22-call accuracy ($cleanAccuracy) should be >= 0.90", cleanAccuracy >= 0.90)
        assertTrue("Clean false positives ($cleanFp) should be 0", cleanFp == 0)
        assertTrue("Noisy-ASR false positives ($asrFp) should be 0", asrFp == 0)
        assertTrue("Noisy-ASR accuracy ($asrAccuracy) should be >= 0.85", asrAccuracy >= 0.85)
    }
}
