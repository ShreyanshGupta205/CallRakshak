<div align="center">

# CallRakshak

**Default Android Phone App · On-Device Scam Protection · Offline Hindi, English & Hinglish AI**

[![Platform](https://img.shields.io/badge/Android-8.0%E2%80%9316%20(API%2026%E2%80%9336)-059669?style=flat-square&logo=android&logoColor=white)](https://github.com/ShreyanshGupta205/CallRakshak)
[![UI](https://img.shields.io/badge/Jetpack%20Compose-Material%203-2563eb?style=flat-square&logo=jetpackcompose&logoColor=white)](app/src/main/java/com/scamshield/app)
[![ASR](https://img.shields.io/badge/Offline%20ASR-sherpa--onnx%20Whisper%20Tiny%20INT8-0f1b33?style=flat-square)](app/src/main/java/com/scamshield/app/speech)
[![Tests](https://img.shields.io/badge/Tests-65%2F65%20Unit%2FUI%20%C2%B7%201%2F1%20AndroidTest-059669?style=flat-square)](docs/TESTING_REPORT.md)
[![License](https://img.shields.io/badge/License-MIT-4b5b78?style=flat-square)](LICENSE)

[**Download APK (v1.0.0 · 324.66 MB)**](https://github.com/ShreyanshGupta205/CallRakshak/releases/download/v1.0.0/app-debug.apk) · [**Release Notes**](https://github.com/ShreyanshGupta205/CallRakshak/releases/tag/v1.0.0) · [**▶ Watch Demo Video (With Audio)**](https://callrakshak-one.vercel.app/#demo-video) · [**Architecture**](docs/ARCHITECTURE.md) · [**Testing Report**](docs/TESTING_REPORT.md) · [**Landing Website**](https://callrakshak-one.vercel.app/)

</div>

---

**CallRakshak** is an open-source Android communication and anti-scam application built with Kotlin and Jetpack Compose. It pairs a **genuine Android Telecom Default Phone / Dialer** (`RoleManager.ROLE_DIALER`, `ROLE_CALL_SCREENING`, `InCallService`) with **100% offline speech recognition (`sherpa-onnx` Whisper Tiny INT8 + Silero VAD)**, **two-way LiveKit VoIP calling**, **Hindi/English/Hinglish normalization**, and a **12-category speaker- and negation-aware scam risk engine** — all without uploading call audio or transcripts to cloud AI APIs.

> ### Honest Android Privacy & Audio Boundary
> - **Ordinary Cellular / SIM Calls (`InCallService`):** Android blocks third-party apps from capturing raw cellular downlink audio (`CAPTURE_AUDIO_OUTPUT` is restricted to pre-installed OEM system apps). CallRakshak **never bypasses Android permissions or fakes live cellular transcription**. Instead, SIM calls show an explicit disclosure and use **local caller-number screening (`ROLE_CALL_SCREENING` + STIR/SHAKEN + `140xx`/`1600xx` + Room reports)** and **Mid-Call Scam Check Assist**.
> - **LiveKit Protected VoIP & Single-Phone Live Mic Check:** Real-time spoken-word detection runs locally inside CallRakshak's **LiveKit VoIP** rooms (isolated `USER` and `CALLER` PCM streams) and in **Demo Mode → Live Mic AI Check**, using bounded volatile RAM buffers with zero cloud ASR/LLM calls.

---

## Demo & Walkthrough Video

A **2m 12s (1080p MP4)** walkthrough covering Android's cellular audio boundary, animated Telecom + LiveKit + offline Whisper workflow, default dialer screens, live Hinglish scam-audio playback (`sample_02.wav`) triggering the Scam Alert UI, SMS scanner, Privacy Centre, and automated test / benchmark results:

<div align="center">

[![Watch CallRakshak Demo Video (Full 1080p with Audio)](docs/demo/demo_preview.gif)](https://callrakshak-one.vercel.app/#demo-video)

[**▶ Watch Full Video with Audio (Web Player)**](https://callrakshak-one.vercel.app/#demo-video) · [**Download MP4 (1080p · 10.89 MB)**](https://github.com/ShreyanshGupta205/CallRakshak/releases/download/v1.0.0/CallRakshak_Demo.mp4) · [Local Repo File](docs/demo/CallRakshak_Demo.mp4)

</div>

---

## How CallRakshak Works

CallRakshak isolates standard carrier telephony from protected VoIP & offline analysis pipelines so every screen reports truthful protection status:

```mermaid
flowchart TB
    UI["Jetpack Compose UI (Home, Calls, Contacts, Messages, Protection, Dial Pad)"]

    subgraph TELECOM["1. Android Default Phone & Call Screening (Cellular SIM)"]
        ROLE["RoleManager: ROLE_DIALER + ROLE_CALL_SCREENING + ACTION_DIAL (tel:)"]
        SCREEN["CallRakshakCallScreeningService + IncomingCallerRiskEvaluator (Room, STIR/SHAKEN, 140xx/1600xx)"]
        ICS["DefaultDialerInCallService -> TelecomCallRepository -> InCallActivity"]
        ASSIST["Mid-Call Scam Check ('Check What Caller Asked' -> End Call & Flag Spam)"]
        ROLE --> SCREEN --> ICS --> ASSIST
    end

    subgraph VOIP["2. LiveKit Protected VoIP & Offline Voice AI"]
        LK["LiveKitCallManager (WebRTC + Optional E2EE + Python Token Server)"]
        PIP["DualAudioPipeline (WebRTC Float32/Split-Band -> 16 kHz Mono PCM in RAM)"]
        ASR["DualSpeechRecognitionCoordinator (Silero VAD + sherpa-onnx Whisper Tiny INT8)"]
        NORM["HinglishNormalizer + 12-Category CallRakshakRiskEngine"]
        PROT["RealTimeProtectionCoordinator -> Banner + Sound/Haptics + Heads-Up Notification + Room Metadata"]
        LK --> PIP --> ASR --> NORM --> PROT
    end

    subgraph TOOLS["3. Offline Single-Phone Tools"]
        MIC["Demo Mode: Live Mic AI Check (AudioRecord -> Silero VAD -> Whisper Tiny INT8)"]
        SMS["Messages Scanner: Share-to-Scan (ACTION_SEND) + Paste SMS & Phishing URL Analyzer"]
        MIC --> NORM
        SMS --> NORM
    end

    UI --> TELECOM
    UI --> VOIP
    UI --> TOOLS
```

### Under the Hood — Step by Step
1. **Default Phone & Caller Screening (`telecom/`):**
   - `DefaultDialerInCallService` tracks real system `Call` objects in `TelecomCallRepository` (`StateFlow` surviving Activity recreation) and renders `InCallActivity` on incoming, lockscreen (`USE_FULL_SCREEN_INTENT`), outgoing, and multi-call states.
   - `CallRakshakCallScreeningService` + `IncomingCallerRiskEvaluator` evaluate incoming SIM numbers locally against user-flagged Room records, Android 11+ carrier `STIR/SHAKEN` verification, Restricted/Private Caller IDs, and India `140xx` telemarketer / `1600xx` BFSI rules.
   - Inside any active SIM call, tapping **"Check What Caller Asked"** opens **Mid-Call Scam Check**, running `HinglishNormalizer` + `CallRakshakRiskEngine` on tapped tactics or typed phrases with a suggested safe reply and 1-tap **"End Call & Flag Spam"**.
2. **Two-Way Protected VoIP Audio Pipeline (`calling/` + `audio/`):**
   - `LiveKitCallManager` fetches short-lived HS256 JWT tokens from `server/token_server.py` and connects to a self-hosted LiveKit room with optional E2EE.
   - `DualAudioPipeline` taps LiveKit's `CapturePostProcessor` (`Stream A: LOCAL_USER`) and `RenderPreProcessor` (`Stream B: REMOTE_CALLER`), auto-detecting WebRTC `32-bit float` vs `16-bit short` and split-band frames (`PcmResampler`) into `16 kHz` mono PCM inside bounded in-memory queues (`BoundedAudioQueue`, never saved to disk).
3. **Offline Speech Recognition & Hinglish Scam Scoring (`speech/` + `language/` + `detection/`):**
   - `SherpaOnnxSpeechBackend` runs bundled **Silero VAD (`0.21 MB`)** and **OpenAI Whisper Tiny INT8 (`~103 MB`)** locally on CPU, emitting both partial (`~1.1s`) and finalized speaker-labeled utterances.
   - `HinglishNormalizer` maps Devanagari Hindi, Romanized Hinglish, and English phrases (e.g., *"Aapka account block ho jayega"* / *"Please share your OTP"*) while **preserving negations** (so *"Never tell anyone your OTP"* stays `SAFE`).
   - `CallRakshakRiskEngine` scores **12 scam categories**: OTP Requests, PIN/Password Requests, Bank Impersonation, Police Impersonation, Digital Arrest Threats, False Urgency, Courier Impersonation, Screen Sharing, Remote-Access Apps (`AnyDesk`/`TeamViewer`), Suspicious UPI Payments, QR Manipulation, and Threats/Intimidation.
4. **Offline SMS / Link Scanner & Single-Phone Mic Test (`messages/` + `ui/viewmodel/`):**
   - **Share → CallRakshak** (`ACTION_SEND text/plain`) or pasted text scans messages and suspicious URLs (`Malformed`, `IP-Address`, `Shortener`, `Phishing/APK`) locally without `READ_SMS`/`RECEIVE_SMS`.
   - **Demo Mode → Start Live Mic AI Check** lets you test bundled `Whisper Tiny INT8` + `Silero VAD` + notifications out loud on a single phone (safely blocked if an active SIM call owns the mic).

### User Guide — Step by Step

1. **First Launch & Permissions:**
   - Complete onboarding and grant only the permissions needed for the features you use.
   - In **Settings → Default Phone App**, tap **Set as Default Phone App** (`ROLE_DIALER`) and **Enable Caller ID & Spam Screening** (`ROLE_CALL_SCREENING`).
   - Navigate across the 5 bottom tabs — **Home**, **Calls**, **Contacts**, **Messages**, and **Protection** — or tap the floating **Dial Pad** button (`Open Dial Pad`) anytime.
2. **Making & Receiving Cellular (SIM) Calls:**
   - Dial from the **Dial Pad**, tap a contact/recent call, or open any `tel:` link (with dual-SIM account selection when supported).
   - Incoming SIM calls are screened locally before ringing against user-flagged Room entries, carrier `STIR/SHAKEN` status (Android 11+), Restricted/Private IDs, and `140xx`/`1600xx` rules, then displayed on CallRakshak's full-screen **Answer / Decline** screen (`InCallActivity`).
   - During an active SIM call, use live **Mute**, **Keypad** (DTMF), **Speaker**, Bluetooth/wired audio routing, **Hold**, **Add Call**, **Swap**, and **End Call**. Because Android blocks third-party access to raw SIM call audio, tap **"Check What Caller Asked"** to run **Mid-Call Scam Check** on suspicious requests and **End Call & Flag Spam** in one tap.
3. **Making a Protected VoIP Call (Live Two-Way Offline AI):**
   - On **Home → Start Protected Call**, one phone creates a room (e.g., `rakshak-4821`) and the second phone joins the same room using your configured LiveKit & token server URLs.
   - Both voices are processed separately in volatile RAM via `Silero VAD` + `Whisper Tiny INT8` + `HinglishNormalizer` + the 12-category risk engine — raising immediate high-risk banners, haptics/sound, heads-up notifications, explanations, and safe replies on-device without cloud AI APIs.
4. **Scanning Suspicious SMS & Links (`Messages` Tab):**
   - Open **Messages** and paste any message or URL, or use **Share → CallRakshak** from WhatsApp/SMS/browser to inspect and scan text locally without `READ_SMS` permissions.
5. **Testing Offline AI on One Phone (`Protection → Demo Mode`):**
   - Tap **Start Live Mic AI Check** and speak an English, Hindi, or Hinglish test phrase (e.g., *"Please share your OTP for KYC"*) to verify live on-device Whisper transcription, risk scoring, and notifications.
6. **Reviewing History & Clearing Data (`Calls`, `Protection`, `Privacy Centre`):**
   - Check recent calls or flag/unflag numbers in **Calls**, view model readiness and detection history in **Protection**, and inspect or wipe local Room/DataStore records anytime in **Privacy Centre**.

---

## App Screenshots

### Phone, Dialer & Active Call Controls
| Home Dashboard | Numeric Dial Pad | Ongoing SIM Call | In-Call DTMF Keypad |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/01_home.png" width="210" alt="Home Dashboard"/> | <img src="docs/screenshots/14_dial_pad.png" width="210" alt="Numeric Dial Pad"/> | <img src="docs/screenshots/ongoing_call.png" width="210" alt="Ongoing SIM Call"/> | <img src="docs/screenshots/ongoing_dtmf.png" width="210" alt="In-Call DTMF Keypad"/> |

### Scam Protection, Live Alerts, Messages & Calls
| Protection Hub | Scam Alert Banner | Live Mic & Demo Mode | Offline SMS Scanner |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/05_protection_dashboard.png" width="210" alt="Protection Hub"/> | <img src="docs/screenshots/08_scam_alert.png" width="210" alt="Scam Alert"/> | <img src="docs/screenshots/07_demo_mode.png" width="210" alt="Demo Mode"/> | <img src="docs/screenshots/04_messages_scanner.png" width="210" alt="Messages Scanner"/> |

### Calling, Contacts, Privacy & Dark Mode
| Start Protected VoIP | Privacy Centre | Calls History | Dark Mode Home |
|:---:|:---:|:---:|:---:|
| <img src="docs/screenshots/10_start_voip_call.png" width="210" alt="Start Protected VoIP Call"/> | <img src="docs/screenshots/09_privacy_centre.png" width="210" alt="Privacy Centre"/> | <img src="docs/screenshots/02_calls.png" width="210" alt="Call History"/> | <img src="docs/screenshots/13_home_dark.png" width="210" alt="Dark Mode Home"/> |

---

## Repository Layout

```text
CallRakshak/
├── app/                          # Android app (Kotlin, Jetpack Compose, Hilt, Room, DataStore)
│   ├── src/main/assets/models/   # Bundled Silero VAD + Whisper Tiny INT8 ONNX models
│   ├── src/main/java/com/scamshield/app/
│   │   ├── audio/                # DualAudioPipeline, PcmResampler (Float32/Short/Split-Band), BoundedAudioQueue
│   │   ├── calling/              # LiveKitCallManager, LiveKitTokenClient
│   │   ├── speech/               # SherpaOnnxSpeechAdapters, DualSpeechRecognitionCoordinator
│   │   ├── language/             # HinglishNormalizer (Devanagari, Roman Hindi, English, negation preservation)
│   │   ├── detection/            # 12-category CallRakshakRiskEngine, RealTimeProtectionCoordinator
│   │   ├── telecom/              # DefaultDialerInCallService, CallRakshakCallScreeningService, IncomingCallerRiskEvaluator
│   │   ├── messages/             # Offline SmsScamAnalyzer & URL phishing checks
│   │   ├── privacy/              # PrivacySecurityAuditor & local data cleanup
│   │   └── ui/                   # Material 3 Expressive screens, ViewModels, InCallActivity
│   └── src/test/                 # 65 JVM + Robolectric Compose UI unit tests
├── server/                       # Self-hosted LiveKit config (livekit.yaml) & Python JWT token_server.py
├── benchmark/                    # 22-call synthetic Hindi/English/Hinglish Whisper + risk benchmark
├── Website/                      # React + Vite + TypeScript product landing page (Vercel-ready)
├── docs/                         # ARCHITECTURE.md, TESTING_REPORT.md, DEMO_GUIDE.md, screenshots/
└── vercel.json                   # Root Vercel deployment configuration for Website/
```

---

## Getting Started

### 1. Install the Prebuilt Android APK (`v1.0.0`)
1. Download [**app-debug.apk** (`324.66 MB`)](https://github.com/ShreyanshGupta205/CallRakshak/releases/download/v1.0.0/app-debug.apk) on Android 8.0–16 (API 26–36, including Android 12).
2. Allow **Install unknown apps** and open CallRakshak.
3. Open **Settings → Default Phone App**:
   - Tap **Set as Default Phone App** (`ROLE_DIALER`).
   - Tap **Enable Caller ID & Spam Screening** (`ROLE_CALL_SCREENING`) for automatic SIM caller screening.
4. *(Optional)* Test offline speech recognition immediately on a single device via **Protection → Demo Mode → Start Live Mic AI Check**.

### 2. Run Two-Phone Protected VoIP Calls Locally
1. Start the local token server and LiveKit server on your PC:
   ```powershell
   python server/token_server.py
   livekit-server.exe --config server/livekit.yaml --node-ip <YOUR_PC_WIFI_IP>
   ```
2. On both Android phones (connected to the same Wi-Fi), open **Settings → Calling Server Defaults**:
   - **Default LiveKit WebSocket URL:** `ws://<YOUR_PC_WIFI_IP>:7880`
   - **Default Local Token Server URL:** `http://<YOUR_PC_WIFI_IP>:8080`
   - *(On a USB-connected phone with `adb reverse tcp:8080 tcp:8080` and `tcp:7880 tcp:7880`, you can use `127.0.0.1`; on an Android Emulator use `10.0.2.2`.)*
3. On Phone A: **Home → Start Protected Call → Create Room** and share the room code (e.g. `rakshak-4821`).
4. On Phone B: **Home → Start Protected Call → Join Room**, enter the same room code, and speak — both streams transcribe locally and trigger live scam warnings.

### 3. Build Android App & Landing Website from Source
```powershell
git clone https://github.com/ShreyanshGupta205/CallRakshak.git
cd CallRakshak

# Android unit/UI tests + Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug

# Python token server tests
python -m unittest discover -s server -p "test_*.py"

# Landing Website (Vite + React + TypeScript)
npm --prefix Website ci
npm --prefix Website run lint
npm --prefix Website run build
```

---

## Verification & Open-Source Attributions

See [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md) for the complete breakdown:
- **65/65** Android JVM & Robolectric Compose UI tests passed across **24 suites** (`0` failures, `0` skipped).
- **1/1** Android instrumented test passed on `emulator-5554`.
- **3/3** Python token server unit tests passed.
- **22/22** clean accuracy (`100%`) and **21/22** noisy TTS-to-Whisper accuracy (`95.5%`, `0` false positives) in `benchmark/run_benchmark.py`.
- **Website:** `oxlint` (`0` warnings/errors) + `vite build` (`dist/` production bundle ready for Vercel).

### Attributions & Licenses
- **ScamShield** (`MuddySheep/scamshield`) — MIT License ([LICENSE](LICENSE))
- **LiveKit Android SDK** (`livekit/client-sdk-android`) — Apache-2.0 License
- **sherpa-onnx** (`k2-fsa/sherpa-onnx`) — Apache-2.0 License
- **OpenAI Whisper Tiny (ONNX INT8 via sherpa-onnx)** — MIT License
- **Silero VAD (`silero_vad.int8.onnx`)** — MIT License
