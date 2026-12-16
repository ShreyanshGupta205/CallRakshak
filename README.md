# CallRakshak

**Real-Time On-Device Scam Call Protection for Two-Way LiveKit Calls (English, Hindi & Hinglish)**

CallRakshak transforms and extends the open-source [ScamShield](https://github.com/MuddySheep/scamshield) Android application (MIT License) with two-person **LiveKit WebRTC** calling, **independent dual-stream PCM capture**, **offline `sherpa-onnx` speech recognition** (`Silero VAD` + `Whisper Tiny INT8`), **local Hindi/English/Hinglish normalization**, and a **12-category speaker- and negation-aware scam risk engine**.

> **Scope & Honesty Note:** CallRakshak monitors **its own LiveKit WebRTC calls** where both local microphone audio and remote incoming WebRTC audio are accessible independently. It does **not** claim to intercept or monitor ordinary cellular carrier calls.

---

## System Architecture

```mermaid
flowchart LR
    A["Local Mic (Stream A)"] -->|AudioProcessorInterface capturePostProcessor| Q1["Bounded RAM Queue A (16 kHz Mono)"]
    B["Remote WebRTC Audio (Stream B)"] -->|AudioProcessorInterface renderPreProcessor| Q2["Bounded RAM Queue B (16 kHz Mono)"]
    Q1 --> V1["Silero VAD + sherpa-onnx Whisper Tiny INT8 (USER)"]
    Q2 --> V2["Silero VAD + sherpa-onnx Whisper Tiny INT8 (CALLER)"]
    V1 --> N["Local HinglishNormalizer (Devanagari / Roman Hindi / English)"]
    V2 --> N
    N --> E["CallRakshakRiskEngine (12 Scam Categories, Speaker & Negation Aware)"]
    E --> C["RealTimeProtectionCoordinator"]
    C --> UI["ScamAlertScreen / ActiveCall Banner + Haptics + Metadata-Only Room DB"]
```

Detailed module breakdown: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Key Features

- **Two-Way LiveKit Calling (`io.livekit:livekit-android:2.32.0`):** Room creation/joining, local Python token service (`server/token_server.py`), microphone publish, remote audio subscribe, mute/unmute, speakerphone, reconnect handling, and optional client-side E2EE (`BaseKeyProvider` / `E2EEOptions`).
- **Independent Dual-Stream PCM Capture:** Captures `Stream A` (local mic) via `capturePostProcessor` and `Stream B` (remote WebRTC render audio) via `renderPreProcessor`, resampling to `16 kHz` mono into bounded drop-oldest RAM queues (`BoundedAudioQueue`).
- **100% Offline Speech Recognition (`sherpa-onnx 2.0.4`):** Bundled `silero_vad.int8.onnx` (0.21 MB) + `whisper-tiny` INT8 (`tiny-encoder.int8.onnx` 12.9 MB, `tiny-decoder.int8.onnx` 89.9 MB, `tiny-tokens.txt` 0.82 MB) running completely on-device with zero cloud STT calls.
- **Hindi, English & Hinglish Normalization:** Maps Devanagari Hindi, Roman Hindi, and English expressions (e.g., *"आपका अकाउंट ब्लॉक हो जाएगा"*, *"Aapka account block ho jayega"*, *"Your account will be blocked"*) to shared concepts while preserving original transcripts, speaker identity, and negations (including Hindi SOV order such as *"OTP kisi ko mat batana"*).
- **12-Category Context-Aware Risk Engine:** Detects OTP requests, PIN/password requests, bank impersonation, police impersonation, digital arrest threats, false urgency, courier/customs impersonation, screen-sharing instructions, remote-access app requests, suspicious UPI payments, QR-code payment manipulation, and threats/intimidation.
- **Privacy Centre & Security Audit:** Verifies zero audio/transcript persistence, enforces `wss://`/`https://` in release builds, and accurately documents what LiveKit SFU/TURN signalling vs. E2EE media observes.

---

## Setup & Installation

### 1. Build & Install the Android APK

Prerequisites: JDK 17/21 and Android SDK (API 36, Build-Tools 35/36, Platform-Tools).

```powershell
# Build debug APK and run all unit/UI tests
.\gradlew.bat testDebugUnitTest assembleDebug

# Install on connected Android 8.0+ (API 26+) device
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

### 2. Start Self-Hosted LiveKit & Local Token Server (For Two-Device Live Calls)

```powershell
# Terminal 1: Start local LiveKit SFU (requires Docker)
cd server
docker compose up

# Terminal 2: Start local Python token server (uses Python stdlib only)
$env:LIVEKIT_WS_URL = "ws://<YOUR_PC_LAN_IP>:7880"
python token_server.py
```

On two Android phones on the same Wi-Fi, open **CallRakshak -> Start / Join Protected Call -> Self-Hosted Server & E2EE Options**:
- **LiveKit WebSocket URL:** `ws://<YOUR_PC_LAN_IP>:7880`
- **Local Token Server URL:** `http://<YOUR_PC_LAN_IP>:8080`
- Enter the same **Room Name** (and optional shared **E2EE Passphrase**) on both phones.

---

## Testing & Benchmark Summary

See [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md) and [docs/DEMO_GUIDE.md](docs/DEMO_GUIDE.md) for full details:
- **Android Automated Suite:** 25/25 unit, Robolectric Compose UI, audio pipeline, privacy auditor, and dataset benchmark tests passing; `assembleDebug` and `compileDebugAndroidTestKotlin` passing.
- **Python Token Server Suite:** 2/2 tests passing (`server/test_token_server.py`).
- **22-Call Synthetic Audio Benchmark (`sherpa-onnx` Whisper Tiny INT8 + Risk Engine):**
  - ASR init: `733.7 ms`; ASR latency: avg `767.8 ms`, max `1014.3 ms`
  - Risk engine latency: avg `2.14 ms`
  - Clean transcript accuracy: `22/22` (`100.0%`, `0` FP, `0` FN)
  - Noisy SAPI-to-Whisper ASR accuracy: `21/22` (`95.5%`, `0` FP, `1` FN on US-English TTS mispronunciation of pure Roman Hindi)

---

## Open-Source Attributions & Licenses

- **ScamShield** (`MuddySheep/scamshield`) — MIT License ([LICENSE](LICENSE))
- **LiveKit Android SDK** (`livekit/client-sdk-android`) — Apache-2.0 License
- **sherpa-onnx** (`k2-fsa/sherpa-onnx`) — Apache-2.0 License
- **OpenAI Whisper Tiny (ONNX INT8 via sherpa-onnx)** — MIT License
- **Silero VAD (`silero_vad.int8.onnx`)** — MIT License
