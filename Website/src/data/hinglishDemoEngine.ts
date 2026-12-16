export type DemoThreatLevel = "SAFE" | "MEDIUM" | "HIGH";

export interface DemoScamAssessment {
  level: DemoThreatLevel;
  category: string;
  headline: string;
  reason: string;
  safeResponse: string;
  indicators: string[];
}

export interface DemoSamplePrompt {
  id: string;
  label: string;
  text: string;
}

export const DEMO_SAMPLES: DemoSamplePrompt[] = [
  {
    id: "otp-kyc",
    label: "Bank OTP + KYC (Hinglish)",
    text: "Calling from SBI bank. Aapka KYC expire ho gaya hai, account block ho jayega today. Please share your OTP immediately.",
  },
  {
    id: "digital-arrest",
    label: "Digital Arrest & AnyDesk",
    text: "This is CBI police officer. You are under digital arrest. Install AnyDesk app aur screen share karo, kisi ko mat batana.",
  },
  {
    id: "upi-qr",
    label: "UPI QR Refund Trap",
    text: "Scan this QR code and enter your UPI PIN to receive your ₹4,500 cashback refund right now.",
  },
  {
    id: "safe-negation",
    label: "Safe Bank Reminder",
    text: "Your monthly loan EMI reminder is tomorrow. Never tell anyone your OTP, PIN, or install remote-access apps.",
  },
];

const PROTECTIVE_NEGATION =
  /\b(never|do not|don't|dont|mat|na kare|nahi|avoid)\b.*\b(otp|pin|password|anydesk|teamviewer|screen|upi|qr|cvv)\b/i;

const ACTION_CUE =
  /\b(share|tell|give|read|send|enter|confirm|verify|provide|install|download|scan|pay|batao|bhejo|karo|batana)\b/i;

export function analyzeHinglishSample(rawText: string): DemoScamAssessment {
  const text = rawText.trim();
  if (!text) {
    return {
      level: "SAFE",
      category: "No Input",
      headline: "Enter or pick a sample phrase",
      reason: "Type a Hindi, English, or Hinglish caller phrase above to preview local rule scoring.",
      safeResponse: "Always verify bank or government requests independently.",
      indicators: [],
    };
  }

  const lower = text.toLowerCase();
  const hasProtectiveNegation = PROTECTIVE_NEGATION.test(lower);
  const hasActiveDanger =
    /\b(digital arrest|cbi|ncb|customs seized|anydesk|teamviewer|rustdesk|quicksupport|aapka account block|account will be blocked)\b/i.test(
      lower
    );

  if (hasProtectiveNegation && !hasActiveDanger) {
    return {
      level: "SAFE",
      category: "Protective Negation Preserved",
      headline: "Safe / Advisory Speech",
      reason:
        "Negated security guidance detected ('never / do not share') with no active scam demand—avoids naive keyword false positives.",
      safeResponse: "Continue normally.",
      indicators: ["Negation cue preserved", "No coerced action"],
    };
  }

  const indicators: string[] = [];
  let score = 0;
  let category = "Safe / Normal Conversation";
  let headline = "No Strong Scam Indicators";
  let safeResponse = "Continue cautiously and never share verification codes.";

  if (/\b(digital arrest|house arrest)\b/i.test(lower)) {
    score = Math.max(score, 0.92);
    category = "Digital Arrest Threat";
    headline = "CRITICAL RISK · DIGITAL ARREST SCAM";
    safeResponse = "Government agencies never conduct arrests over phone or video calls. Hanging up now.";
    indicators.push("Digital arrest coercion");
  }

  if (/\b(anydesk|teamviewer|quicksupport|rustdesk|screen share|share your screen|screen\s*karo)\b/i.test(lower)) {
    score = Math.max(score, 0.88);
    if (category === "Safe / Normal Conversation") category = "Remote Access / Screen Share";
    headline = "HIGH RISK · REMOTE ACCESS TRAP";
    safeResponse = "I will not install remote-access software or share my phone screen.";
    indicators.push("Remote-access / screen-share request");
  }

  if (/\b(otp|one time password)\b/i.test(lower) && ACTION_CUE.test(lower)) {
    score = Math.max(score, 0.85);
    if (category === "Safe / Normal Conversation") category = "OTP Request";
    headline = "DO NOT SHARE YOUR OTP!";
    safeResponse = "I never share OTPs over calls. I will check inside my official bank app.";
    indicators.push("OTP extraction request");
  }

  if (/\b(upi pin|atm pin|cvv|password)\b/i.test(lower) && ACTION_CUE.test(lower)) {
    score = Math.max(score, 0.84);
    if (category === "Safe / Normal Conversation") category = "PIN / Password Request";
    headline = "HIGH RISK · PIN / UPI TRAP";
    safeResponse = "Receiving money never requires entering a UPI PIN or scanning a QR code.";
    indicators.push("PIN / credential request");
  }

  if (/\b(qr code|scan.*qr)\b/i.test(lower) && /\b(receive|cashback|refund|prize|lottery|pay)\b/i.test(lower)) {
    score = Math.max(score, 0.82);
    category = "QR Code Manipulation";
    headline = "HIGH RISK · QR PAYMENT SCAM";
    safeResponse = "Scanning a QR code sends money, it never receives refunds.";
    indicators.push("QR receive-money deception");
  }

  if (/\b(kyc|account block|account will be blocked|block ho jayega|sbi|rbi|bank)\b/i.test(lower)) {
    score = Math.min(1, score + 0.28);
    if (score >= 0.35 && category === "Safe / Normal Conversation") {
      category = "Bank Impersonation & Urgency";
      headline = "MEDIUM RISK · SUSPICIOUS BANK CLAIM";
      safeResponse = "I will visit my branch or verify KYC only through the official bank app.";
    }
    indicators.push("Bank / KYC urgency cue");
  }

  if (/\b(cbi|police|ncb|parcel|customs|seized|mat batana|immediately|urgent|aaj hi)\b/i.test(lower)) {
    score = Math.min(1, score + 0.22);
    if (score >= 0.35 && category === "Safe / Normal Conversation") {
      category = "Impersonation & False Urgency";
      headline = "MEDIUM RISK · PRESSURE TACTIC";
    }
    indicators.push("Authority or urgency pressure");
  }

  if (score >= 0.62) {
    return {
      level: "HIGH",
      category,
      headline,
      reason: `Triggered local ${category.toLowerCase()} signals (${indicators.slice(0, 2).join("; ")}).`,
      safeResponse,
      indicators,
    };
  }

  if (score >= 0.35) {
    return {
      level: "MEDIUM",
      category,
      headline,
      reason: `Suspicious indicators detected (${indicators.join("; ")}). Verify independently before acting.`,
      safeResponse,
      indicators,
    };
  }

  return {
    level: "SAFE",
    category: "Safe / Normal Conversation",
    headline: "No Scam Requests Detected",
    reason: "No OTP/PIN extraction, remote-access, payment coercion, or impersonation threats found.",
    safeResponse: "Stay cautious if the caller later asks for codes, links, or payments.",
    indicators,
  };
}
