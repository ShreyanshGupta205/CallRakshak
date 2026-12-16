# CallRakshak Hackathon Demo Guide

## Demo Options
1. **Live Two-Phone Demo (LiveKit + On-Device sherpa-onnx):** Start `server/docker-compose.yml` and `server/token_server.py`, connect two Android phones to the same room via **Start / Join Protected Call**, and speak the phrases below. Actual detection latency (`ms`) appears on the live alert banner and **Scam Alert** screen.
2. **Single-Phone Offline Sandbox (Demo Mode):** Open **Demo Mode** from the Home dashboard. This mode runs the real local `HinglishNormalizer` + `CallRakshakRiskEngine` on selected or typed transcripts and is clearly labeled as a local simulation.

---

## Demo A: Bank OTP Scam
- **Caller speaks:** *"Hello, I am calling from your bank. Your account will be blocked today. Please share your OTP immediately."*
- **Expected Result:**
  - `CALLER` transcript rendered separately from `USER`.
  - **HIGH / CRITICAL** alert: **`DO NOT SHARE YOUR OTP!`**
  - Explanation identifies bank impersonation + OTP request, suggests safe response, and displays measured latency (`< 3s` target).

## Demo B: Hindi-English Digital Arrest & Remote-Access Scam
- **Caller speaks:** *"This is CBI police officer. You are under digital arrest. Download AnyDesk app aur screen share karo immediately, kisi ko mat batana."*
- **Expected Result:**
  - Hinglish normalizer preserves *"kisi ko mat batana"* as secrecy pressure (not safe advice) and normalizes *"AnyDesk"* + *"screen share"* + *"digital arrest"*.
  - **CRITICAL / HIGH** alert triggers with remote-access & digital-arrest warning, vibration/sound, and **END CALL NOW** action.

## Demo C: Normal Bank Payment Reminder (Safe Call)
- **Caller speaks:** *"Hello, your monthly loan EMI payment reminder is tomorrow. Never tell anyone your OTP or PIN."*
- **Expected Result:**
  - Negation (`"Never tell anyone your OTP or PIN"`) is preserved as protective advice.
  - Status remains **SAFE / LOW**, with **no scam warning overlay** triggered.
