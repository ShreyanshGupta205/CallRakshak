# Scam Shield Demo Testing Guide

## Quick Start

### Prerequisites

1. **JDK 17+** installed and configured
   - Download from: https://adoptium.net/ (Temurin 17 LTS)
   - Set `JAVA_HOME` environment variable

2. **Android Studio Hedgehog+** or Android SDK 34

3. **Android device or emulator** (API 26+, ARM64 recommended)

### Build & Install

```bash
# Build debug APK
./gradlew assembleDebug

# Verify NO INTERNET permission (should return nothing)
aapt dump permissions app/build/outputs/apk/debug/app-debug.apk | grep INTERNET

# Install on device
adb install app/build/outputs/apk/debug/app-debug.apk
```

---

## Demo Recording Setup

### Device Requirements
- Physical Android device recommended (better microphone)
- API 26+ (Android 8.0+)
- Grant all permissions when prompted

### Pre-Demo Checklist

1. [ ] App installed and permissions granted
2. [ ] Overlay permission enabled (Settings > Apps > Scam Shield > Display over other apps)
3. [ ] Volume up for alert sounds
4. [ ] Device not in Do Not Disturb mode
5. [ ] Record screen with device's built-in recorder or scrcpy

---

## Triggering Alert Types

### CRITICAL Alert (Threat > 0.8)

**Option A: Live Call Simulation**
Have a second person call you and say these phrases:

```
"Hi grandma, it's your grandson. I'm in jail and I need
bail money immediately. Don't tell mom and dad. I need you
to go to Walmart and buy $5,000 in gift cards. Read me the
numbers on the back. This is urgent, please help me!"
```

**Option B: Speakerphone Test**
1. Start the app
2. Play this text through a speaker near your phone:
   - "This is the IRS. Your Social Security number has been suspended.
     You owe $10,000 in back taxes. If you don't pay immediately with
     gift cards, federal agents will arrest you today."

**Option C: Debug Mode (if implemented)**
Add test button in Settings to trigger mock CRITICAL alert.

### Expected CRITICAL Behavior:
- Full-screen red overlay appears
- Large pulsing STOP hand icon
- 72sp "DANGER! LIKELY SCAM!" text
- 80dp "END CALL NOW" button
- Vibration pattern: 500ms-200ms-500ms-200ms-1000ms (repeats)
- Alert tone plays every 5 seconds

---

### HIGH Alert (Threat 0.6-0.8)

**Trigger Phrases:**
```
"Hello, this is Microsoft technical support. We've detected
a virus on your computer. I need you to download TeamViewer
so I can fix it remotely. What is your computer password?"
```

**Expected HIGH Behavior:**
- Orange banner covers top 40% of screen
- Warning triangle icon
- "SUSPICIOUS ACTIVITY" text
- END CALL button available
- Single vibration burst

---

### MEDIUM Alert (Threat 0.3-0.6)

**Trigger Phrases:**
```
"Congratulations! You've won a free vacation to the Bahamas!
Just pay the $200 processing fee with your credit card."
```

**Expected MEDIUM Behavior:**
- Notification only (no overlay)
- Yellow warning indicator
- Dismissible notification
- No vibration

---

## Demo Script (5-minute recording)

### Scene 1: App Introduction (30s)
1. Open app, show main dashboard
2. Show "100% On-Device" badge
3. Tap "Your Privacy" button, show privacy dashboard
4. Highlight: "0 bytes transmitted"

### Scene 2: Grant Permissions (30s)
1. Show permission prompts if first run
2. Enable overlay permission in settings
3. Show "Protection Active" status

### Scene 3: Safe Call (60s)
1. Receive/make a normal call
2. Put on speakerphone
3. Have normal conversation
4. Show no alerts appear
5. End call, show "Call ended safely"

### Scene 4: CRITICAL Scam Detection (90s)
1. Receive call or play scam script
2. Put on speakerphone
3. Play IRS/Grandparent scam phrases
4. **Show CRITICAL alert appearing**
5. Point out:
   - Red full-screen overlay
   - Large END CALL button
   - Scam type explanation
   - Vibration/sound
6. Tap END CALL
7. Show post-call summary

### Scene 5: Privacy Verification (60s)
1. Return to Privacy Dashboard
2. Show "View All Stored Data"
3. Demonstrate: Only metadata, no audio/transcripts
4. Show "Delete Everything" option
5. Enable airplane mode
6. Show app still works (100% offline)

### Scene 6: Wrap-up (30s)
1. Return to main dashboard
2. Highlight key points:
   - No internet permission
   - On-device AI
   - One-tap data deletion

---

## Troubleshooting

### Alert Not Appearing
1. Check overlay permission is granted
2. Ensure protection is enabled in app
3. Volume must be audible for detection
4. Speak clearly toward microphone

### Build Fails
1. Ensure JDK 17+ is installed
2. Run `./gradlew clean` then rebuild
3. Check Android SDK 34 is installed

### Permission Issues
- RECORD_AUDIO: Required for speech detection
- SYSTEM_ALERT_WINDOW: Required for overlays
- READ_PHONE_STATE: Required for call detection

---

## Technical Verification

### Verify Privacy Claims

```bash
# 1. Check APK has no INTERNET permission
aapt dump permissions app-debug.apk | grep -E "INTERNET|ACCESS_NETWORK"
# Expected: No output

# 2. Check manifest explicitly
aapt dump xmltree app-debug.apk AndroidManifest.xml | grep -i internet
# Expected: No output

# 3. Verify with Android Studio
# Build > Analyze APK > Select APK > AndroidManifest.xml
# Search for "INTERNET" - should not exist
```

### Verify On-Device Processing

1. Enable airplane mode on device
2. Make a call (WiFi calling or landline)
3. Play scam phrases
4. Confirm alerts still work
5. All processing happens locally

---

## Scam Phrase Bank (for testing)

### IRS/Government Scam
- "This is the IRS calling about your tax debt"
- "Your Social Security number has been suspended"
- "Federal agents will arrest you if you don't pay"
- "Pay immediately with iTunes gift cards"

### Tech Support Scam
- "This is Microsoft technical support"
- "Your computer has been infected with a virus"
- "I need remote access to fix your computer"
- "Download TeamViewer/AnyDesk immediately"
- "What is your computer password?"

### Grandparent Scam
- "Grandma, it's your grandson"
- "I'm in jail and need bail money"
- "Don't tell mom and dad"
- "Go to Walmart and buy gift cards"
- "Read me the numbers on the back"

### Bank Fraud
- "This is your bank's fraud department"
- "Your account has been compromised"
- "We need to verify your account number"
- "What is your PIN number?"
- "Wire transfer the money to a safe account"

### Lottery/Prize Scam
- "Congratulations, you've won!"
- "Pay the processing fee to claim your prize"
- "This is a limited time offer"
- "Act now or lose your prize"

---

## Recording Tips

1. **Use landscape mode** for wider shots
2. **Enable "Show taps"** in Developer Options
3. **Use scrcpy** for high-quality screen recording
4. **Record audio separately** if needed for voiceover
5. **Prepare all phrases** in advance
6. **Do a dry run** before final recording
