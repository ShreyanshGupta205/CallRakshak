# CallRakshak Testing & Benchmark Report

## 1. Automated Verification Executed

### Android Gradle Suite (`./gradlew testDebugUnitTest assembleDebug compileDebugAndroidTestKotlin`)
- **Total JVM / Robolectric Unit & UI Tests:** **25 passed, 0 failed, 0 skipped** across 11 suites:
  - `DualAudioPipelineTest` (3/3): 48 kHz stereo -> 16 kHz mono resampling, bounded drop-oldest RAM queue & zero-wipe, Stream A/B isolation.
  - `LiveKitTokenClientTest` (2/2): Local HTTP `/token` parsing and HTTP 400 / invalid input handling.
  - `DualSpeechRecognitionCoordinatorTest` (2/2): Dual-speaker separation (`USER` vs `CALLER`), `ConversationWindow` population, explicit ASR error surfacing.
  - `HinglishNormalizerTest` (3/3): Devanagari/Roman Hindi/English equivalence, English & Hindi SOV negation preservation, entity/action extraction.
  - `CallRakshakRiskEngineTest` (4/4): All 12 scam categories, immediate high-risk alerts, negated-warning safety, speaker attribution, multi-turn escalation.
  - `RealTimeProtectionCoordinatorTest` (2/2): End-to-end audio-to-warning latency (`< 3000 ms`), metadata-only Room logging (`transcript == ""`), safe call non-alerting.
  - `PrivacySecurityAuditorTest` (2/2): Zero disk audio/transcript files, volatile RAM wiping, TLS vs local dev URL validation.
  - `BenchmarkDatasetTest` (1/1): 22-call clean & noisy-ASR benchmark evaluation.
  - `CallRakshakUiTest` (2/2): Compose route encoding + interactive Home -> Start Call -> Active Call -> Scam Alert -> Settings navigation & controls.
  - `CallRakshakCoreRegressionTest` (3/3) & `ExampleUnitTest` (1/1).

### Python Local Token Server (`python -m unittest discover -s server -p "test_*.py"`)
- **2 passed, 0 failed:** Valid HS256 LiveKit JWT generation & claims, `/health` and `/token` HTTP endpoints.

## 2. 22-Call Synthetic Audio Benchmark (`benchmark/run_benchmark.py`)
Synthesized 22 WAV recordings offline via Windows SAPI (`System.Speech`) and decoded them offline using `sherpa-onnx` Whisper Tiny INT8 (`tiny-encoder.int8.onnx` + `tiny-decoder.int8.onnx` + `tiny-tokens.txt`):

| Metric | Measured Value |
|---|---|
| Whisper Tiny INT8 model init time | `733.7 ms` |
| Average ASR inference latency | `767.8 ms` (min `484.9 ms`, max `1014.3 ms`) |
| Average ASR word recall (22 WAVs) | `0.826` (`0.84–1.00` on English; lower on US-English TTS speaking Roman Hindi) |
| Risk engine evaluation latency | `2.14 ms` average |
| Clean transcript scam accuracy (22 calls) | `22/22` (`100.0%`, `TP=12, TN=10, FP=0, FN=0`) |
| Noisy SAPI-to-Whisper ASR accuracy (22 calls) | `21/22` (`95.5%`, `TP=11, TN=10, FP=0, FN=1`) |

## 3. Known Limitations & Unverified Hardware Items
1. **No physical Android phones connected during build:** Real two-phone WebRTC audio quality, device RAM/CPU thermal throttling, and real phone battery drain were **not measured on physical Android hardware** in this environment.
2. **Hinglish ASR accuracy with non-Indian accent / Whisper Tiny:** Sample #12 (*"Aapka khata band ho jayega..."*) failed under US-English synthetic TTS (`"Optica can't abandon Hojiya..."`). Larger multilingual models (e.g., `whisper-base` INT8) or Indian-accent fine-tuned models improve Hindi/Hinglish recall at higher RAM/latency cost.
3. **No cellular PSTN call interception:** CallRakshak analyzes its own LiveKit calls only.
