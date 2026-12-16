# CallRakshak System Architecture

## 1. Module Overview

| Package | Responsibility | Key Files |
|---|---|---|
| `calling` | LiveKit WebRTC room lifecycle, token fetch, mute/speaker, E2EE | [LiveKitCallManager.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/calling/LiveKitCallManager.kt), [LiveKitTokenClient.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/calling/LiveKitTokenClient.kt) |
| `audio` | Independent Stream A (mic) & Stream B (remote) PCM capture, 16 kHz resampling, bounded drop-oldest queues | [DualAudioPipeline.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/audio/DualAudioPipeline.kt), [PcmResampler.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/audio/PcmResampler.kt), [BoundedAudioQueue.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/audio/BoundedAudioQueue.kt) |
| `speech` | Dual offline Silero VAD + `sherpa-onnx` Whisper Tiny INT8 workers with partial & final updates | [DualSpeechRecognitionCoordinator.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/speech/DualSpeechRecognitionCoordinator.kt), [SherpaOnnxSpeechAdapters.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/speech/SherpaOnnxSpeechAdapters.kt) |
| `language` | Local Devanagari/Hinglish/English normalization preserving original text, speaker, entities, negations, and intent | [HinglishNormalizer.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/language/HinglishNormalizer.kt) |
| `detection` | 12-category speaker- & negation-aware scoring, multi-turn escalation, real-time warning orchestration | [CallRakshakRiskEngine.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/detection/CallRakshakRiskEngine.kt), [RealTimeProtectionCoordinator.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/detection/RealTimeProtectionCoordinator.kt) |
| `privacy` & `data` | Volatile buffer wiping, Room metadata-only DB, DataStore preferences, network/privacy audit | [PrivacySecurityAuditor.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/privacy/PrivacySecurityAuditor.kt), [DataLifecycleManager.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/privacy/DataLifecycleManager.kt) |
| `ui` | Compose screens: Home, Start Call, Active Call, Scam Alert, Privacy Centre, Detection History, Demo Mode, Audio Diagnostics | [MainActivity.kt](file:///c:/Users/Shreyansh%20Gupta/Downloads/CallRakshak/app/src/main/java/com/scamshield/app/MainActivity.kt) |

## 2. Privacy & Network Boundary

- **Signalling (`ws://` local dev / `wss://` production + `/token` HTTP):** LiveKit server sees room name, participant identity, and connection IPs.
- **Media (WebRTC DTLS-SRTP + optional LiveKit E2EE):** Live audio necessarily traverses the network between participants. When an E2EE passphrase is set, client-side AES-GCM frame encryption prevents the LiveKit SFU and any TURN relay from decoding audio payloads.
- **AI Processing (100% On-Device):** Silero VAD, Whisper Tiny INT8, `HinglishNormalizer`, and `CallRakshakRiskEngine` make zero external network requests.
- **Storage:** Raw audio stays in bounded RAM queues (`BoundedAudioQueue`, cleared & zeroed on call end). Room persists only alert metadata (`transcript = ""`).
