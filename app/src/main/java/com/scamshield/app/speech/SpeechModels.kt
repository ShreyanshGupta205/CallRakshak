package com.scamshield.app.speech

import com.scamshield.app.audio.SpeakerIdentity

data class LiveTranscriptSegment(
    val id: Long,
    val speaker: SpeakerIdentity,
    val text: String,
    val isPartial: Boolean,
    val audioTimestampMs: Long,
    val emittedTimestampMs: Long,
    val inferenceLatencyMs: Long,
    val detectedLanguage: String = ""
)

data class SpeechEngineStatus(
    val isInitialized: Boolean = false,
    val activeModelName: String = "sherpa-onnx Whisper Tiny INT8 + Silero VAD",
    val errorMessage: String? = null,
    val userUtteranceCount: Int = 0,
    val callerUtteranceCount: Int = 0,
    val lastInferenceLatencyMs: Long = 0L
)

data class DecodedSpeechResult(
    val text: String,
    val detectedLanguage: String,
    val inferenceLatencyMs: Long
)

data class AsrModelBenchmarkNote(
    val modelId: String,
    val architecture: String,
    val streamingMode: String,
    val approxSizeMb: Int,
    val license: String,
    val hindiHinglishNotes: String
)

object EvaluatedAsrModels {
    val candidates = listOf(
        AsrModelBenchmarkNote(
            modelId = "sherpa-onnx-whisper-tiny (int8)",
            architecture = "Encoder-Decoder Transformer (ONNX INT8)",
            streamingMode = "Simulated streaming via Silero VAD + periodic partial decoding",
            approxSizeMb = 104,
            license = "MIT (OpenAI Whisper) + Apache-2.0 (sherpa-onnx)",
            hindiHinglishNotes = "Selected default: supports English, Hindi, and Hinglish code-switching offline (<850ms on test phrases)."
        ),
        AsrModelBenchmarkNote(
            modelId = "sherpa-onnx-dolphin-base-ctc-multi-lang-int8",
            architecture = "CTC Multi-Language (ONNX INT8)",
            streamingMode = "Non-streaming / VAD-segmented",
            approxSizeMb = 77,
            license = "DataoceanAI upstream terms + Apache-2.0 wrapper",
            hindiHinglishNotes = "Covers Hindi and Indic languages cleanly; English/Hinglish code-switching needs Phase 5 normalization."
        ),
        AsrModelBenchmarkNote(
            modelId = "sherpa-onnx-streaming-zipformer-en-20M",
            architecture = "Streaming Zipformer Transducer",
            streamingMode = "Native chunked streaming (OnlineRecognizer)",
            approxSizeMb = 103,
            license = "Apache-2.0",
            hindiHinglishNotes = "Ultra-low latency for English, but does not support Hindi script or Hindi vocabulary."
        ),
        AsrModelBenchmarkNote(
            modelId = "AI4Bharat/IndicConformerASR",
            architecture = "NeMo Conformer (~600M params)",
            streamingMode = "Server/Python PyTorch (no official streaming Android ONNX package)",
            approxSizeMb = 470,
            license = "MIT",
            hindiHinglishNotes = "Too heavy for dual simultaneous on-device mobile streams without custom quantization/export."
        )
    )
}
