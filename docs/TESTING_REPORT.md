# CallRakshak Testing & Benchmark Report

## 1. Automated Verification Executed

### Android JVM & Robolectric Suite (`testDebugUnitTest --rerun-tasks`)
- **Total Tests:** **42 passed, 0 failed, 0 skipped** across **18 test suites**:
  - **Telecom Default Phone & Dialer Suites (`17` tests):**
    - `DialIntentParserTest` (4/4): `ACTION_DIAL` + `tel:` URI decoding, empty `ACTION_DIAL`, unrelated action rejection, DTMF/prefix sanitization.
    - `DefaultDialerRoleUiTest` (2/2): `DialerScreen` `tel:` pre-fill/role controls + `SettingsScreen` Default Phone App section.
    - `TelecomCallModelsTest` (3/3): Android Telecom state mappings, restricted/payphone presentation labels, contact/unsaved display titles.
    - `TelecomInCallScreenUiTest` (2/2): Incoming call Accept/Decline + Active cellular disclosure & End Call.
    - `TelecomOngoingControlsUiTest` (1/1): Mute, Hold/Resume, Bluetooth/Speaker endpoint chooser dialog, DTMF keypad, Call Waiting `Hold & Answer`, and Swap.
    - `TelecomDialerFeaturesTest` (3/3): Emergency number detection/handoff (`112`/`911`/`100`), `CallLogMapper` types & durations, `CallHistoryEntry` titles.
    - `DialerContactsHistoryUiTest` (2/2): Numeric keypad dial + `TelecomManager` placement callback; Contacts & Call History navigation and call triggers.
  - **AI, Audio, Speech, Privacy & Regression Suites (`25` tests):**
    - `DualAudioPipelineTest` (3/3), `LiveKitTokenClientTest` (2/2), `DualSpeechRecognitionCoordinatorTest` (2/2), `HinglishNormalizerTest` (3/3), `CallRakshakRiskEngineTest` (4/4), `RealTimeProtectionCoordinatorTest` (2/2), `PrivacySecurityAuditorTest` (2/2), `BenchmarkDatasetTest` (1/1), `CallRakshakUiTest` (2/2), `CallRakshakCoreRegressionTest` (3/3), `ExampleUnitTest` (1/1).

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
