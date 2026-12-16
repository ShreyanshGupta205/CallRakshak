# CallRakshak Testing & Benchmark Report

## 1. Automated Verification Executed

### Android JVM & Robolectric Suite (`testDebugUnitTest`)
- **Total Tests:** **65 passed, 0 failed, 0 skipped** across **24 test suites**:
  - **Telecom Default Phone & Screening Suites (`21` tests):**
    - `DialIntentParserTest` (4/4): `ACTION_DIAL` + `tel:` URI decoding, empty `ACTION_DIAL`, unrelated action rejection, DTMF/prefix sanitization.
    - `DefaultDialerRoleUiTest` (3/3): `DialerScreen` `tel:` pre-fill/role controls, lockscreen full-screen intent banner + live contact match, and `SettingsScreen` Default Phone App & `Enable Caller ID & Spam Screening` controls.
    - `IncomingCallerRiskEvaluatorTest` (3/3): Room spam flag/clear lifecycle, carrier STIR/SHAKEN failure, `140xx` telemarketer / `1600xx` BFSI distinction, Restricted ID, and unsaved international ISD advisory + `TelecomInCallScreen` warning banner.
    - `TelecomCallModelsTest` (3/3): Android Telecom state mappings (including `SELECT_PHONE_ACCOUNT`), restricted/payphone presentation labels, contact/unsaved display titles.
    - `TelecomInCallScreenUiTest` (3/3): Incoming call Accept/Decline, Active cellular disclosure & End Call, and Mid-Call Scam Check (`OTP / PIN` -> `End Call & Flag Spam`).
    - `TelecomOngoingControlsUiTest` (1/1): Mute, Hold/Resume, Bluetooth/Speaker endpoint chooser dialog, DTMF keypad, Call Waiting `Hold & Answer`, and Swap.
    - `TelecomDialerFeaturesTest` (3/3): Emergency number detection/handoff (`112`/`911`/`100`), `CallLogMapper` types & durations, `CallHistoryEntry` titles.
    - `DialerContactsHistoryUiTest` (2/2): Numeric keypad dial + `TelecomManager` placement callback; 5-tab Contacts & Calls navigation and call triggers.
  - **UI Redesign, Offline Messages & Telemetry Suites (`17` tests):**
    - `DesignSystemComponentsUiTest` (1/1): Shared CallRakshak Material 3 component library verification.
    - `HomeAndCallsRedesignUiTest` (4/4): Live Home search + dial quick action, 5-tab BottomNav + Dial Pad FAB, `matchLocalRiskForNumber`, Call filter chips & details dialog.
    - `MessagesScannerTest` (7/7): Offline fake KYC/parcel/Devanagari SMS detection, IP/shortener/phishing URL checks, protective statement safe pass, `ShareMessageIntentParser`, Share-to-CallRakshak flow, and metadata-only Room history delete.
    - `ProtectionDashboardTest` (2/2): `buildProtectionTelemetry` Room aggregation + `ProtectionHubScreen` real metrics & alert detail click.
    - `SettingsAndOnboardingUiTest` (3/3): Theme switcher (`ThemePreference.DARK`), lockscreen call alert button, full Dark Mode 5-tab integration test, and Onboarding walkthrough.
  - **AI, Audio, Speech, Privacy & Regression Suites (`27` tests):**
    - `DualAudioPipelineTest` (4/4 — includes WebRTC split-band `Float32` `32kHz`/`48kHz` decoding), `LiveKitTokenClientTest` (2/2), `DualSpeechRecognitionCoordinatorTest` (2/2), `HinglishNormalizerTest` (3/3), `CallRakshakRiskEngineTest` (4/4), `RealTimeProtectionCoordinatorTest` (2/2), `PrivacySecurityAuditorTest` (2/2), `BenchmarkDatasetTest` (1/1), `CallRakshakUiTest` (2/2), `CallRakshakCoreRegressionTest` (3/3), `ExampleUnitTest` (1/1), `Ui` components test (`DesignSystemComponentsUiTest` 1/1 in UI section).

### Android Instrumented Tests (`connectedDebugAndroidTest` on `emulator-5554`)
- `ExampleInstrumentedTest`: **1/1 passed** (`com.callrakshak.app` context verification).

### Python Local Token Server (`python -m unittest discover -s server -p "test_*.py"`)
- **3 passed, 0 failed:** HS256 LiveKit JWT generation & claims, `/health` and `/token` endpoints, and `resolve_ws_url` dynamic LAN/emulator host resolution.

---

## 2. Live Emulator Verification Matrix

| Scenario | Environment | Result | Notes |
|---|---|---|---|
| `ROLE_DIALER` chooser & active role switch | `emulator-5554` (API 36) & `emulator-5556` (API 34) | Verified | `CallRakshak` selectable in Android chooser; `cmd role get-role-holders` confirms `com.callrakshak.app`; declining updates Settings status cleanly |
| External `ACTION_DIAL` (`tel:` cold + warm `onNewIntent`) | `emulator-5554` (API 36) | Verified | Cold & warm `ACTION_DIAL` launch directly to Dial Pad with prefilled number |
| Incoming SIM call -> Accept -> Ongoing notif -> End Call | `emulator-5554` (API 36 GSM modem) | Verified | `DefaultDialerInCallService.onCallAdded(RINGING)` -> Accept -> `ACTIVE` + timer + ongoing notification `id=2101` -> Disconnect |
| Incoming SIM call -> Decline | `emulator-5554` (API 36 GSM modem) | Verified | `call.reject()` transitions to `DISCONNECTED` and dismisses UI/notification |
| Outgoing `TelecomManager.placeCall` via Dial Pad | `emulator-5554` (API 36) | Verified | Placed via `T-Mobile` account -> `CONNECTING -> DIALING -> ACTIVE` |
| Ongoing Controls (Mute, Hold/Resume, DTMF keypad) | `emulator-5554` (API 36) | Verified | Verified live `onMuteStateChanged(true)`, `HOLDING`, `ACTIVE`, DTMF digit `'5'`, `End Call` |
| Contacts & `CallLog` Call History | `emulator-5554` (API 36) | Verified | Live `ContactsContract` row (`+919876543210`) & 5 live `CallLog.Calls` entries (Incoming/Outgoing/Rejected) |
| Two-emulator LiveKit VoIP (`Stream A` & `Stream B`) | `emulator-5554` + `emulator-5556` | Verified | Both connected with unique identities; both `AudioDiagnosticsScreen` streams active at `16000 Hz` mono (`0` stale dropped) |
| Offline `ACTION_SEND` Share-to-CallRakshak | `emulator-5554` (API 36) & Vivo V2225 (API 35) | Verified | Cold-launched to `MessagesHubScreen` with pre-filled text, URL check & `No SMS Inbox Access` banner (`0` crashes) |
| Physical Device SIM Calling & Live Mic AI Check | Vivo V2225 (`10BD3G0R900008H`, Android 15) | Verified | `ROLE_DIALER` active; real incoming & outgoing SIM calls handled via `InCallActivity` (Accept, Speaker routing, Disconnect); offline `Whisper Tiny INT8` + `Silero VAD` verified live in **Demo Mode → Live Mic AI Check** (`0` crashes) |
| Physical Device LiveKit Signaling | Vivo V2225 + Motorola Moto G85 5G | Verified | Both devices connected to self-hosted LiveKit room `rakshak-4821` over LAN (`192.168.1.5`); discovered & fixed WebRTC `Float32` (`640` bytes / `160` frames) PCM format bug (`867f9e5`) |

---

## 3. 22-Call Synthetic Audio Benchmark (`benchmark/run_benchmark.py`)
- Whisper Tiny INT8 model init time: `733.7 ms`
- Average ASR inference latency: `767.8 ms` (max `1014.3 ms`); Risk engine latency: `2.14 ms` average
- Clean transcript scam accuracy: `22/22` (`100.0%`, `0` FP, `0` FN); Noisy TTS-to-Whisper ASR accuracy: `21/22` (`95.5%`, `0` FP, `1` FN)

---

## 4. Physical-Device Test Cases Pending Hardware Execution
1. Two physical SIM phones: real carrier incoming/outgoing audio quality, saved contact photo rendering, and lockscreen wake under OEM battery optimization.
2. Multi-SIM physical `PhoneAccountHandle` carrier switching, live carrier Call Waiting + Swap + Conference Merge, and Airplane Mode / No-SIM edge cases.
3. Physical Bluetooth HFP headset & wired USB-C/3.5 mm audio endpoint switching on Android 14+ (`CallEndpoint`) and Android 8–13 (`CallAudioState`).
4. Real emergency dialer handoff confirmation (using non-emergency check / visual verification only).
5. Online `lintVitalRelease` pass (blocked offline only because `com.android.tools.lint:lint-gradle:31.12.3` was not in the local Gradle offline cache).
6. App Bundle (`bundleRelease`) requires populating or removing the legacy `:gemma_model/src/main/assets` asset pack directory, whereas `assembleRelease` builds `app/build/outputs/apk/release/app-release-unsigned.apk` cleanly.
