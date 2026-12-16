# CallRakshak

**Default Android Phone / Dialer + Real-Time On-Device Scam Protection for Two-Way LiveKit VoIP Calls (English, Hindi & Hinglish)**

CallRakshak combines a genuine Android Telecom Default Phone / Dialer application (`RoleManager.ROLE_DIALER`, `InCallService`, `TelecomManager.placeCall`, Contacts, and `CallLog`) with the open-source [ScamShield](https://github.com/MuddySheep/scamshield) foundation (MIT License), two-person **LiveKit WebRTC** calling, **independent dual-stream PCM capture**, **offline `sherpa-onnx` speech recognition** (`Silero VAD` + `Whisper Tiny INT8`), **local Hindi/English/Hinglish normalization**, and a **12-category speaker- and negation-aware scam risk engine**.

> **Scope & Honesty Note (Android Privacy Boundary):**
> - **Ordinary Cellular / SIM Calls (`InCallService`):** Android does not grant ordinary third-party apps `CAPTURE_AUDIO_OUTPUT` to tap raw cellular call downlink audio. During cellular calls, CallRakshak explicitly displays `CELLULAR CALL ACTIVE / LIVE CONVERSATION ANALYSIS UNAVAILABLE / NUMBER-BASED OR OTHER SUPPORTED PROTECTION ONLY` and never simulates or fakes live cellular speech analysis.
> - **Protected LiveKit VoIP Calls:** On-device dual-stream `sherpa-onnx` transcription and scam warnings operate strictly inside CallRakshak's own LiveKit WebRTC calls, where local mic (`Stream A`) and remote decoded audio (`Stream B`) are legitimately accessible.

---

## System Architecture

```mermaid
flowchart TB
    UI["Jetpack Compose UI (Dashboard, Dial Pad, Contacts, Call History, Active VoIP, Privacy)"]

    subgraph TELECOM["Android Default Phone App (Cellular SIM)"]
        ROLE["RoleManager.ROLE_DIALER + ACTION_DIAL (tel:)"]
        OUT["TelecomOutgoingCallManager (TelecomManager.placeCall + Emergency Handoff)"]
        ICS["DefaultDialerInCallService (@AndroidEntryPoint InCallService)"]
        REPO["TelecomCallRepository + TelecomNotificationManager (CallStyle / API 34+ CallEndpoint)"]
        INUI["InCallActivity (Accept/Reject, Mute, Keypad DTMF, Speaker/BT, Hold, Waiting, Swap/Merge)"]
        ICS --> REPO --> INUI
    end

    subgraph VOIP["Protected Two-Way LiveKit VoIP + Local AI"]
        LK["LiveKitCallManager (WebRTC + E2EE)"]
        PIP["DualAudioPipeline (Stream A Mic + Stream B Remote PCM 16 kHz)"]
        ASR["DualSpeechRecognitionCoordinator (Silero VAD + sherpa-onnx Whisper Tiny INT8)"]
        NORM["HinglishNormalizer + CallRakshakRiskEngine (12 Categories)"]
        PROT["RealTimeProtectionCoordinator -> ScamAlertScreen / Metadata-Only Room DB"]
        LK --> PIP --> ASR --> NORM --> PROT
    end

    UI --> TELECOM
    UI --> VOIP
```

Detailed module & privacy boundary breakdown: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md).

---

## Key Features

### 1. Android Default Phone / Dialer (`com.callrakshak.app`)
- **Default Dialer Role (`RoleManager.ROLE_DIALER` / API 26–28 fallback):** Explains capabilities and privacy limits before prompting, refreshes status on resume, handles user decline gracefully, and falls back to Android Default Apps settings.
- **`ACTION_DIAL` & `tel:` Deep Links:** Cold-start and warm `onNewIntent` (`singleTop`) parsing pre-populates numbers into the numeric dial pad cleanly.
- **Full Outgoing Dial Pad:** Formatted number entry, 12-key keypad (`+` long-press on `0`, long-press backspace clear), country-code helper chips (`+91`, `+1`, `+44`), multi-SIM `PhoneAccountHandle` selector, Airplane Mode & missing-SIM checks, lazy `CALL_PHONE` request, and safe handoff of emergency codes (`112`, `911`, `100`, etc.) to Android's native emergency handler.
- **Incoming & Ongoing Call Experience (`DefaultDialerInCallService` + `InCallActivity`):**
  - Lockscreen incoming screen (`USE_FULL_SCREEN_INTENT`, `setShowWhenLocked`, `setTurnScreenOn`) and `CallStyle` notification actions.
  - Real `ContactsContract.PhoneLookup` caller name & photo resolution.
  - Ongoing controls: **Mute/Unmute**, **Speaker / Earpiece / Bluetooth / Wired Headset** routing (Android 14+ `CallEndpoint` + Android 8–13 `CallAudioState`), **Hold / Resume**, **DTMF keypad** (`playDtmfTone`/`stopDtmfTone`), **Call Waiting** (`Hold & Answer` / `Decline`), **Add Call**, **Swap**, and **Merge/Conference**.
- **Local Contacts, Call History & Offline Message Scanner (`ui/screens/`):**
  - Single-contact `ACTION_PICK` fallback (works without granting full address book read) + searchable phonebook when `READ_CONTACTS` is granted, with **Call via SIM**, **Open in Dial Pad**, **Message (`smsto:`)**, and **Invite to CallRakshak VoIP**.
  - Lazy-permission `CallLog.Calls` reader with All / Missed / Incoming / Outgoing / Spam & Blocked filters, Call Details dialog, and 1-tap return call.
  - **Offline SMS & Phishing Link Scanner (`MessagesHubScreen` + `SmsScamAnalyzer`):** Supports pasted text and Android **Share → Scan with CallRakshak** (`ACTION_SEND text/plain`), inspects URLs locally (`Malformed`, `IP-Address`, `Shortened Link`, `Suspicious Phishing / APK Pattern`, `Unverified External Link`), stores privacy-preserving scan metadata in Room v2 (`MessageScanEntity`, zero raw SMS text saved), and honestly discloses **No SMS Inbox Access** without requesting `READ_SMS`/`RECEIVE_SMS`/`SEND_SMS`.

### 2. LiveKit Protected VoIP & Offline Scam Guard
- **Two-Way LiveKit Calling (`io.livekit:livekit-android:2.32.0`):** Room creation/joining, local Python token service (`server/token_server.py` with dynamic LAN WebSocket resolution), optional E2EE, mute/unmute, speaker routing, reconnect handling.
- **Independent Dual-Stream PCM + Offline `sherpa-onnx 2.0.4`:** `Silero VAD` (`0.21 MB`) + `Whisper Tiny INT8` (`~103 MB` bundled offline ONNX models), capturing `Stream A` (`USER`) and `Stream B` (`CALLER`) independently.
- **Local Hinglish Normalizer & 12-Category Risk Engine:** Understands Devanagari Hindi, Roman Hindi, and English with speaker/negation awareness under 3 seconds.

---

## Screenshots (Captured on Android Emulator API 36)

| Dashboard | Dial Pad | Ongoing SIM Call | DTMF Keypad | Contacts | Call History |
|---|---|---|---|---|---|
| ![Dashboard](docs/screenshots/dashboard.png) | ![Dial Pad](docs/screenshots/dial_pad.png) | ![Ongoing Call](docs/screenshots/ongoing_call.png) | ![DTMF](docs/screenshots/ongoing_dtmf.png) | ![Contacts](docs/screenshots/contacts.png) | ![Call History](docs/screenshots/call_history.png) |

---

## Default Dialer Setup & Permissions Guide

1. Install [app-debug.apk](app/build/outputs/apk/debug/app-debug.apk) (`adb install -r app/build/outputs/apk/debug/app-debug.apk`) on Android 8.0+ (API 26+).
2. Complete initial onboarding and grant required protection permissions (`READ_PHONE_STATE`, `RECORD_AUDIO`, `POST_NOTIFICATIONS`).
3. Open **Settings → Default Phone App** (or **Phone Dialer & Default App**) → tap **Set as Default Phone App** and approve CallRakshak in the Android system chooser.
4. *(Optional, requested only when opened)*:
   - **`CALL_PHONE`:** Outgoing calls via `TelecomManager.placeCall`.
   - **`READ_CONTACTS`:** Full searchable phonebook and caller name/photo lookup (single-contact picker works without it).
   - **`READ_CALL_LOG`:** Recent Incoming/Outgoing/Missed/Rejected cellular history.

### Build Commands
```powershell
# Run full JVM & Robolectric UI test suite + Debug APK
.\gradlew.bat testDebugUnitTest assembleDebug

# Build R8-minified Release APK & AAB (requires Android lint cache or online Gradle)
.\gradlew.bat assembleRelease bundleRelease
```

---

## Testing Summary & Known Limitations

See [docs/TESTING_REPORT.md](docs/TESTING_REPORT.md) for full metrics:
- **Android Automated Suite:** **60/60** JVM & Robolectric Compose UI tests passed across **23 suites**; **1/1** instrumented test passed on `emulator-5554`.
- **Python Token Server:** **3/3** unit tests passed.
- **UI/UX Redesign & Device Checks:** Implemented Material 3 Expressive 5-section navigation (`Home`, `Calls`, `Contacts`, `Messages`, `Protection`) + global Dial Pad FAB, Light/Dark/System theme persistence, Offline Message Scanner (`ACTION_SEND`), real-telemetry Protection Dashboard, redesigned Dialer & In-Call screens, and verified cold launch of `MainActivity`, `ACTION_DIAL`, and `ACTION_SEND` on both `emulator-5554` and Vivo V2225 (`Android 15`, `gsm.sim.state = LOADED,ABSENT`, `0` crashes).
- **Live Emulator Verification:** Verified `ROLE_DIALER`, cold/warm `ACTION_DIAL` `tel:` intents, cold `ACTION_SEND` Share-to-CallRakshak, simulated GSM incoming Accept/Decline, outgoing `TelecomManager.placeCall` (`CONNECTING -> DIALING -> ACTIVE`), Mute, Hold/Resume, DTMF keypad, real `CallLog.Calls` display, and two-emulator LiveKit VoIP (`Stream A` + `Stream B`).
- **Known Limitations (Honest Scope):**
  1. **Physical Hardware Verification Pending:** Real carrier SIM audio across two physical phones, user acceptance of the `ROLE_DIALER` prompt on Vivo V2225, dual-SIM hardware cards, and physical Bluetooth HFP headset switching require interactive hands-on testing on physical phones.
  2. **Cellular Conversation AI Boundary:** Live AI transcription stays disabled on carrier SIM calls due to Android platform `CAPTURE_AUDIO_OUTPUT` restrictions.
  3. **Release Lint Offline Cache:** Offline R8 `assembleRelease` & `bundleRelease` require `-x lintVital*` when `com.android.tools.lint:lint-gradle:31.12.3` is not in the local offline cache.

---

## Open-Source Attributions & Licenses

- **ScamShield** (`MuddySheep/scamshield`) — MIT License ([LICENSE](LICENSE))
- **LiveKit Android SDK** (`livekit/client-sdk-android`) — Apache-2.0 License
- **sherpa-onnx** (`k2-fsa/sherpa-onnx`) — Apache-2.0 License
- **OpenAI Whisper Tiny (ONNX INT8 via sherpa-onnx)** — MIT License
- **Silero VAD (`silero_vad.int8.onnx`)** — MIT License
