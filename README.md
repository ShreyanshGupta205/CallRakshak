# Scam Shield

**100% On-Device AI Scam Call Protection for Android**

Protect elderly users from phone scams using Gemma 2B AI running entirely on-device. **No data ever leaves your phone.**

## Quick Install (For Judges)

### Option 1: Pre-built APK (Recommended)
1. Download the APK from [Releases](../../releases)
2. Transfer to your Android phone
3. Enable "Install from unknown sources" when prompted
4. Install and open Scam Shield
5. Grant permissions when asked
6. Make a test call and say scam phrases like "I'm from the IRS" or "buy gift cards"

### Option 2: Build from Source
```bash
# Clone repository
git clone https://github.com/YOUR_USERNAME/scamshield.git
cd scamshield

# Download Gemma 2B model (1.3GB)
# From: https://www.kaggle.com/models/google/gemma/tfLite/gemma-2b-it-gpu-int4
# Place in: gemma_model/src/main/assets/gemma-2b-it-gpu-int4.bin

# Build the app bundle
./gradlew bundleDebug

# Generate universal APK
java -jar bundletool.jar build-apks --bundle=app/build/outputs/bundle/debug/app-debug.aab --output=scamshield.apks --mode=universal

# Extract and install
unzip scamshield.apks -d output
adb install output/universal.apk
```

## Features

- **On-Device Gemma 2B AI** - Advanced scam detection using Google's Gemma LLM via MediaPipe
- **Real-Time Speech Analysis** - Instant transcription and threat detection during calls
- **Zero Internet Permission** - Impossible to send data anywhere
- **Instant Alerts** - Full-screen warnings when scams detected
- **Privacy First** - All processing on-device, audio never saved

## How It Works

```
Phone Call → Microphone → Speech-to-Text → Gemma 2B Analysis → Scam Alert
                         (all on-device)
```

1. **Listen**: Captures audio during unknown caller calls
2. **Transcribe**: Converts speech to text using Android's SpeechRecognizer
3. **Analyze**: Gemma 2B AI evaluates conversation for scam indicators
4. **Alert**: Shows full-screen warning if threat detected

## Scam Types Detected

| Category | Example Phrases |
|----------|----------------|
| Tech Support | "Microsoft support", "virus on your computer" |
| IRS/Government | "IRS calling", "warrant for your arrest" |
| Gift Card Scams | "pay with gift cards", "wire transfer" |
| Grandparent Scams | "grandson in jail", "need bail money" |
| Remote Access | "install TeamViewer", "give me remote access" |

## Tech Stack

- **Kotlin** + Jetpack Compose (Material3)
- **MediaPipe LLM Inference** - On-device Gemma 2B
- **Android SpeechRecognizer** - On-device speech-to-text
- **Hilt** - Dependency injection
- **Room** - Local database
- **Play AI Packs** - Bundle 1.3GB model in APK

## Requirements

- Android 8.0+ (API 26+)
- ARM64 device recommended
- 2GB+ RAM for AI inference
- 1.5GB storage (with Gemma model)

## Privacy Guarantee

```
NO INTERNET PERMISSION = NO DATA EXFILTRATION POSSIBLE
```

- Audio analyzed in real-time, immediately discarded
- No servers, no cloud, no data transmission
- Open source - verify the code yourself
- All data deletable with one tap

## Permissions Used

| Permission | Purpose |
|------------|---------|
| RECORD_AUDIO | Listen for scam patterns (never saved) |
| READ_PHONE_STATE | Detect when calls start/end |
| READ_CONTACTS | Skip alerts for trusted contacts |
| SYSTEM_ALERT_WINDOW | Show warning overlays |
| POST_NOTIFICATIONS | Alert notifications |

**NOT REQUESTED**: INTERNET, CAMERA, LOCATION

## Project Structure

```
app/src/main/java/com/scamshield/app/
├── detection/       # Scam detection engine + Gemma LLM
├── service/         # Call monitoring foreground service
├── stt/             # Speech-to-text processing
├── ui/              # Compose UI screens
└── ml/              # Model management

gemma_model/         # AI Pack for Gemma 2B model
```

## License

MIT License - See [LICENSE](LICENSE)

## Acknowledgments

- [Google Gemma](https://ai.google.dev/gemma) - Open-source LLM
- [MediaPipe](https://developers.google.com/mediapipe) - On-device ML inference
- [Arm AI Hackathon](https://arm.devpost.com/) - Hackathon host

---

**When in doubt, hang up! Scam Shield has your back.**
