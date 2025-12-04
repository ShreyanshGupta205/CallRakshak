# Scam Shield

**100% On-Device AI Scam Call Protection for Android**

Scam Shield protects elderly users from phone scams using on-device AI. No data ever leaves your phone.

## Privacy Guarantee

```
██████╗ ██████╗ ██╗██╗   ██╗ █████╗  ██████╗██╗   ██╗
██╔══██╗██╔══██╗██║██║   ██║██╔══██╗██╔════╝╚██╗ ██╔╝
██████╔╝██████╔╝██║██║   ██║███████║██║      ╚████╔╝
██╔═══╝ ██╔══██╗██║╚██╗ ██╔╝██╔══██║██║       ╚██╔╝
██║     ██║  ██║██║ ╚████╔╝ ██║  ██║╚██████╗   ██║
╚═╝     ╚═╝  ╚═╝╚═╝  ╚═══╝  ╚═╝  ╚═╝ ╚═════╝   ╚═╝

NO INTERNET PERMISSION = NO DATA EXFILTRATION POSSIBLE
```

### Our Privacy Promise

- **We NEVER record your calls** — Audio analyzed in real-time, immediately deleted
- **We NEVER send data anywhere** — No servers, no cloud, no internet permission
- **We CANNOT see your conversations** — Everything on YOUR phone, we have no access
- **You can delete everything anytime** — One tap removes all data
- **Our code is open source** — Verify yourself

## Features

### Real-Time Scam Detection
- On-device speech-to-text with Google ML Kit
- On-device LLM analysis with MediaPipe + Gemma 2B
- Pattern matching for known scam phrases
- Detects: Tech Support, IRS/Government, Grandparent, Bank, Lottery scams

### Instant Alerts
- Full-screen DANGER overlay for critical threats
- Banner alerts for suspicious calls
- Vibration patterns and sound alerts
- One-tap END CALL button

### Accessibility First
- 24sp+ body text, 72sp headers
- 7:1 contrast ratio minimum
- 80dp touch targets
- Simple 5th-grade language
- No time pressure

## Architecture

```
┌─────────────────────────────────────────────────────────────┐
│                    SCAM SHIELD APP                          │
├─────────────────────────────────────────────────────────────┤
│  Layer 1: Audio Capture (Microphone → RAM buffer)           │
│  Layer 2: Speech-to-Text (ML Kit on-device)                 │
│  Layer 3: Speaker Diarization (Identify caller vs user)     │
│  Layer 4: Scam Detection (LLM + Pattern matching)           │
│  Layer 5: Alert System (Overlays, sounds, vibration)        │
│  Layer 6: Privacy (Zero data leaves device)                 │
├─────────────────────────────────────────────────────────────┤
│                    NO INTERNET                              │
└─────────────────────────────────────────────────────────────┘
```

## Data Lifecycle

| Data Type | Storage | Retention |
|-----------|---------|-----------|
| Audio chunks | RAM only | 5 seconds |
| Transcripts | RAM only | 60 seconds (rolling) |
| Detection logs | Local DB | User-deletable |
| Preferences | Local | User-deletable |

## Requirements

- Android 8.0+ (API 26+)
- ARM64 processor recommended
- ~2GB RAM for LLM inference
- ~100MB storage (app + model)

## Permissions

**We Request:**
- `RECORD_AUDIO` — Listen for scam patterns (never saved)
- `READ_PHONE_STATE` — Know when calls happen
- `READ_CONTACTS` — Skip trusted callers (names not stored)
- `SYSTEM_ALERT_WINDOW` — Show warning overlays
- `POST_NOTIFICATIONS` — Alert notifications

**We DO NOT Request:**
- `INTERNET` — Cannot connect to any server
- `READ_CALL_LOG` — Don't need call history
- `ACCESS_FINE_LOCATION` — Not needed
- `CAMERA` — Not needed

## Build Instructions

### Prerequisites
- Android Studio Hedgehog or later
- JDK 17+
- Android SDK 34

### Build Steps

```bash
# Clone the repository
git clone https://github.com/scamshield/app.git
cd app

# Build debug APK
./gradlew assembleDebug

# Install on connected device
./gradlew installDebug
```

### Verify No Internet Permission
```bash
# After building, verify the APK has no INTERNET permission
aapt dump permissions app/build/outputs/apk/debug/app-debug.apk | grep INTERNET
# (should return nothing)
```

## Model Setup

The Gemma 2B model must be downloaded separately:

1. Download `gemma-2b-it-gpu-int4.bin` (~1.5GB)
2. Push to device: `adb push gemma-2b-it-gpu-int4.bin /data/local/tmp/`
3. Or place in app's files directory

*Note: ML Kit models are downloaded automatically on first launch.*

## Two-Party Consent States

Some states require all parties to consent to call recording. Enable the **"Recording Notification Beep"** setting if you're in:

California, Connecticut, Florida, Illinois, Maryland, Massachusetts, Michigan, Montana, New Hampshire, Pennsylvania, Washington

This plays a brief tone every 30 seconds during monitored calls.

## Scam Types Detected

| Category | Examples |
|----------|----------|
| Tech Support | "This is Microsoft", "virus detected" |
| Government | IRS, Social Security, FBI impersonation |
| Financial | Gift card payments, wire transfers |
| Grandparent | "Grandson in jail", bail money requests |
| Remote Access | TeamViewer, AnyDesk requests |
| Info Harvesting | SSN, bank account, password requests |

## Project Structure

```
app/src/main/java/com/scamshield/app/
├── audio/           # Audio buffer management
├── data/            # Room database, preferences
├── detection/       # Scam detection engine
├── di/              # Hilt dependency injection
├── model/           # Data models
├── permission/      # Permission management
├── privacy/         # Data lifecycle, privacy tools
├── receiver/        # Phone state, boot receivers
├── service/         # Foreground service, overlays
├── stt/             # Speech-to-text processing
└── ui/              # Compose UI screens
```

## Contributing

1. Fork the repository
2. Create a feature branch
3. Ensure no internet-related code is added
4. Submit a pull request

## Security

Found a security issue? Please email security@scamshield.app

We take privacy seriously. Any vulnerability that could expose user data will be treated as critical.

## License

MIT License - See LICENSE file

## Acknowledgments

- [Google ML Kit](https://developers.google.com/ml-kit) - On-device speech recognition
- [MediaPipe](https://developers.google.com/mediapipe) - LLM inference
- [Gemma](https://ai.google.dev/gemma) - Open-source LLM
- The elderly community members who helped design the UX

---

**Remember: If it sounds too good to be true, it probably is. When in doubt, hang up!**
