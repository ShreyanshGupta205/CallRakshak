package com.scamshield.app.speech

import android.content.Context
import android.util.Log
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import com.k2fsa.sherpa.onnx.SileroVadModelConfig
import com.k2fsa.sherpa.onnx.Vad
import com.k2fsa.sherpa.onnx.VadModelConfig
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

interface VadSegmenter {
    fun acceptSamples(samples16k: FloatArray): List<FloatArray>
    fun isSpeechActive(): Boolean
    fun flush(): List<FloatArray>
    fun reset()
    fun release()
}

interface OfflineSpeechBackend {
    suspend fun initialize(): Result<Unit>
    fun createVadSegmenter(): VadSegmenter
    suspend fun transcribe(samples16k: FloatArray): Result<DecodedSpeechResult>
    fun release()
}

/**
 * Production sherpa-onnx backend using bundled Silero VAD (MIT) and
 * multilingual Whisper Tiny INT8 (MIT) completely offline on-device.
 */
@Singleton
class SherpaOnnxSpeechBackend @Inject constructor(
    @ApplicationContext private val context: Context
) : OfflineSpeechBackend {

    private val decodeMutex = Mutex()
    private var recognizer: OfflineRecognizer? = null

    override suspend fun initialize(): Result<Unit> {
        if (recognizer != null) return Result.success(Unit)
        return try {
            val whisperConfig = OfflineWhisperModelConfig(
                encoder = WHISPER_ENCODER_ASSET,
                decoder = WHISPER_DECODER_ASSET,
                language = "",
                task = "transcribe",
                tailPaddings = 1000
            )
            val modelConfig = OfflineModelConfig(
                whisper = whisperConfig,
                tokens = WHISPER_TOKENS_ASSET,
                numThreads = 2,
                debug = false,
                provider = "cpu",
                modelType = "whisper"
            )
            val recognizerConfig = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = modelConfig,
                decodingMethod = "greedy_search"
            )
            recognizer = OfflineRecognizer(context.assets, recognizerConfig)
            Log.i(TAG, "sherpa-onnx Whisper Tiny INT8 initialized offline")
            Result.success(Unit)
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to initialize sherpa-onnx recognizer", t)
            Result.failure(IllegalStateException("Offline ASR init failed: ${t.message}", t))
        }
    }

    override fun createVadSegmenter(): VadSegmenter {
        val sileroConfig = SileroVadModelConfig(
            model = SILERO_VAD_ASSET,
            threshold = 0.45f,
            minSilenceDuration = 0.35f,
            minSpeechDuration = 0.25f,
            windowSize = 512,
            maxSpeechDuration = 4.5f
        )
        val vadConfig = VadModelConfig(
            sileroVadModelConfig = sileroConfig,
            sampleRate = SAMPLE_RATE,
            numThreads = 1,
            provider = "cpu",
            debug = false
        )
        val vad = Vad(context.assets, vadConfig)
        return SherpaSileroVadSegmenter(vad)
    }

    override suspend fun transcribe(samples16k: FloatArray): Result<DecodedSpeechResult> {
        val rec = recognizer
            ?: return Result.failure(IllegalStateException("Speech recognizer not initialized"))
        if (samples16k.isEmpty()) {
            return Result.success(DecodedSpeechResult("", "", 0L))
        }

        return decodeMutex.withLock {
            try {
                val startMs = System.currentTimeMillis()
                val stream = rec.createStream()
                try {
                    stream.acceptWaveform(samples16k, SAMPLE_RATE)
                    rec.decode(stream)
                    val res = rec.getResult(stream)
                    val latencyMs = System.currentTimeMillis() - startMs
                    Result.success(
                        DecodedSpeechResult(
                            text = res.text.trim(),
                            detectedLanguage = res.lang.trim(),
                            inferenceLatencyMs = latencyMs
                        )
                    )
                } finally {
                    stream.release()
                }
            } catch (t: Throwable) {
                Log.e(TAG, "sherpa-onnx decode error", t)
                Result.failure(IllegalStateException("ASR decode error: ${t.message}", t))
            }
        }
    }

    override fun release() {
        try {
            recognizer?.release()
        } catch (e: Exception) {
            Log.e(TAG, "Error releasing sherpa-onnx recognizer", e)
        }
        recognizer = null
    }

    private class SherpaSileroVadSegmenter(
        private val vad: Vad
    ) : VadSegmenter {
        private val pending = ArrayList<Float>(1024)

        override fun acceptSamples(samples16k: FloatArray): List<FloatArray> {
            for (s in samples16k) pending.add(s)
            val segments = mutableListOf<FloatArray>()
            while (pending.size >= WINDOW_SIZE) {
                val window = FloatArray(WINDOW_SIZE) { idx -> pending[idx] }
                pending.subList(0, WINDOW_SIZE).clear()
                vad.acceptWaveform(window)
                while (!vad.empty()) {
                    segments.add(vad.front().samples)
                    vad.pop()
                }
            }
            return segments
        }

        override fun isSpeechActive(): Boolean = vad.isSpeechDetected()

        override fun flush(): List<FloatArray> {
            vad.flush()
            val segments = mutableListOf<FloatArray>()
            while (!vad.empty()) {
                segments.add(vad.front().samples)
                vad.pop()
            }
            return segments
        }

        override fun reset() {
            pending.clear()
            vad.reset()
        }

        override fun release() {
            pending.clear()
            vad.release()
        }

        companion object {
            private const val WINDOW_SIZE = 512
        }
    }

    companion object {
        private const val TAG = "SherpaOnnxBackend"
        const val SAMPLE_RATE = 16_000
        const val SILERO_VAD_ASSET = "models/silero_vad.int8.onnx"
        const val WHISPER_ENCODER_ASSET = "models/whisper-tiny/tiny-encoder.int8.onnx"
        const val WHISPER_DECODER_ASSET = "models/whisper-tiny/tiny-decoder.int8.onnx"
        const val WHISPER_TOKENS_ASSET = "models/whisper-tiny/tiny-tokens.txt"
    }
}
