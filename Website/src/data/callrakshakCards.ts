export type Category = "Dialer" | "VoIP AI" | "Safety";

export interface CallRakshakCard {
  id: number;
  title: string;
  category: Category;
  description: string;
  width: number;
  height: number;
  src: string;
}

export interface StackLayer {
  id: string;
  name: string;
  badge: string;
  specialty: string;
  color: "lavender" | "pink" | "cream" | "yellow";
  tilt: number;
  avatarSrc: string;
  card: CallRakshakCard;
  highlights: string[];
}

const FONT = "Manrope Variable, system-ui, -apple-system, sans-serif";

function svgUri(svg: string): string {
  return `data:image/svg+xml;charset=utf-8,${encodeURIComponent(svg.trim())}`;
}

function squareScene(bg: string, gridStroke: string, accentGlow: string, inner: string): string {
  return svgUri(`
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 440 440" width="440" height="440">
      <defs>
        <pattern id="g" width="22" height="22" patternUnits="userSpaceOnUse">
          <path d="M 22 0 L 0 0 0 22" fill="none" stroke="${gridStroke}" stroke-width="0.7" opacity="0.45"/>
        </pattern>
        <radialGradient id="rg" cx="50%" cy="44%" r="54%">
          <stop offset="0%" stop-color="${accentGlow}" stop-opacity="0.24"/>
          <stop offset="100%" stop-color="${accentGlow}" stop-opacity="0"/>
        </radialGradient>
      </defs>
      <rect width="440" height="440" fill="${bg}"/>
      <rect width="440" height="440" fill="url(#g)"/>
      <circle cx="220" cy="198" r="190" fill="url(#rg)"/>
      ${inner}
    </svg>
  `);
}

function cardShell(x: number, y: number, w: number, h: number, fill: string, stroke: string, rx = 20): string {
  return `<rect x="${x}" y="${y}" width="${w}" height="${h}" rx="${rx}" fill="${fill}" stroke="${stroke}" stroke-width="1.5"/>`;
}

// 0: Home Overview
const svgHomeOverview = squareScene(
  "#e6eefc",
  "#bfd2f6",
  "#2563eb",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#cbd8f0", 22)}
  <rect x="82" y="88" width="128" height="22" rx="11" fill="#eff6ff"/>
  <circle cx="95" cy="99" r="5" fill="#059669"/>
  <text x="106" y="103" font-family="${FONT}" font-size="10" font-weight="800" fill="#0f1b33">CallRakshak · Home</text>
  <rect x="292" y="88" width="66" height="22" rx="11" fill="#ecfdf5" stroke="#a7f3d0"/>
  <text x="325" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#059669">Local AI</text>

  <rect x="82" y="122" width="276" height="58" rx="14" fill="#0f1b33"/>
  <rect x="96" y="135" width="32" height="32" rx="10" fill="#2563eb"/>
  <path d="M107 146c0 6 5 11 11 11l3-3 4 2-1 4c-8 1-19-10-18-18l4-1 2 4-5 1z" fill="#ffffff"/>
  <text x="138" y="148" font-family="${FONT}" font-size="11.5" font-weight="800" fill="#ffffff">Default SIM Dialer</text>
  <text x="138" y="164" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#9fb0ce">Android Telecom · RoleManager</text>

  <rect x="82" y="190" width="276" height="58" rx="14" fill="#ecfdf5" stroke="#a7f3d0"/>
  <rect x="96" y="203" width="32" height="32" rx="10" fill="#059669"/>
  <path d="M112 209l9 3.5v6.5c0 5.5-3.8 9.8-9 11.5-5.2-1.7-9-6-9-11.5v-6.5l9-3.5z" fill="#ffffff"/>
  <text x="138" y="216" font-family="${FONT}" font-size="11.5" font-weight="800" fill="#0f1b33">VoIP Scam Protection</text>
  <text x="138" y="232" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#065f46">LiveKit + Whisper Tiny INT8 · Offline</text>

  <rect x="82" y="264" width="276" height="50" rx="14" fill="#f1f5fb" stroke="#dbe3f2"/>
  <text x="114" y="293" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="800" fill="#2563eb">Home</text>
  <text x="167" y="293" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Calls</text>
  <text x="220" y="293" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Contacts</text>
  <text x="275" y="293" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Msgs</text>
  <text x="328" y="293" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#059669">Shield</text>
  `
);

// 1: Smart Dial Pad
const svgDialPad = squareScene(
  "#0b1222",
  "#1e2d4d",
  "#3b82f6",
  `
  ${cardShell(74, 70, 292, 262, "#121d33", "#24375e", 22)}
  <rect x="92" y="84" width="122" height="22" rx="11" fill="#1b2b4b"/>
  <text x="153" y="99" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#60a5fa">SIM · Telecom</text>
  <rect x="222" y="84" width="126" height="22" rx="11" fill="#0f1b33" stroke="#24375e"/>
  <text x="285" y="99" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#9fb0ce">CallRakshak VoIP</text>

  <rect x="92" y="116" width="256" height="32" rx="10" fill="#0b1222" stroke="#24375e"/>
  <text x="220" y="136" text-anchor="middle" font-family="${FONT}" font-size="11" font-weight="600" fill="#9fb0ce">Enter number or T9 query</text>

  ${[
    ["1", "·", 104, 158], ["2", "ABC", 184, 158], ["3", "DEF", 264, 158],
    ["4", "GHI", 104, 194], ["5", "JKL", 184, 194], ["6", "MNO", 264, 194],
    ["7", "PQRS", 104, 230], ["8", "TUV", 184, 230], ["9", "WXYZ", 264, 230],
  ].map(([d, sub, x, y]) => `
    <rect x="${x}" y="${y}" width="72" height="30" rx="10" fill="#1a2947"/>
    <text x="${Number(x) + 22}" y="${Number(y) + 20}" font-family="${FONT}" font-size="13" font-weight="800" fill="#f1f5ff">${d}</text>
    <text x="${Number(x) + 38}" y="${Number(y) + 19}" font-family="${FONT}" font-size="7.5" font-weight="700" fill="#9fb0ce">${sub}</text>
  `).join("")}

  <rect x="104" y="266" width="72" height="28" rx="10" fill="#1a2947"/>
  <text x="140" y="285" text-anchor="middle" font-family="${FONT}" font-size="13" font-weight="800" fill="#9fb0ce">*</text>
  <rect x="184" y="266" width="72" height="28" rx="10" fill="#1a2947"/>
  <text x="220" y="285" text-anchor="middle" font-family="${FONT}" font-size="13" font-weight="800" fill="#f1f5ff">0</text>
  <rect x="264" y="266" width="72" height="28" rx="10" fill="#1a2947"/>
  <text x="300" y="285" text-anchor="middle" font-family="${FONT}" font-size="13" font-weight="800" fill="#9fb0ce">#</text>

  <rect x="150" y="300" width="140" height="24" rx="12" fill="#059669"/>
  <text x="220" y="316" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#ffffff">Place Telecom Call</text>
  `
);

// 2: Incoming Call UI
const svgIncomingCall = squareScene(
  "#dbeafe",
  "#93c5fd",
  "#2563eb",
  `
  ${cardShell(76, 72, 288, 258, "#0f1b33", "#1e3a8a", 24)}
  <rect x="128" y="88" width="184" height="22" rx="11" fill="#172554" stroke="#2563eb"/>
  <text x="220" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#93c5fd">Cellular SIM · InCallService</text>

  <circle cx="220" cy="158" r="34" fill="#1e293b" stroke="#60a5fa" stroke-width="2"/>
  <circle cx="220" cy="149" r="11" fill="#93c5fd"/>
  <path d="M198 179c4-11 13-16 22-16s18 5 22 16" fill="#60a5fa"/>

  <text x="220" y="214" text-anchor="middle" font-family="${FONT}" font-size="16" font-weight="800" fill="#ffffff">Incoming Call</text>
  <text x="220" y="232" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="600" fill="#9fb0ce">Managed by Android Telecom</text>

  <rect x="98" y="256" width="112" height="36" rx="18" fill="#dc2626"/>
  <text x="154" y="278" text-anchor="middle" font-family="${FONT}" font-size="11" font-weight="800" fill="#ffffff">Decline</text>

  <rect x="230" y="256" width="112" height="36" rx="18" fill="#059669"/>
  <text x="286" y="278" text-anchor="middle" font-family="${FONT}" font-size="11" font-weight="800" fill="#ffffff">Answer</text>

  <text x="220" y="314" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">Standard carrier UX · No SIM audio interception</text>
  `
);

// 3: Ongoing Call Controls
const svgOngoingCall = squareScene(
  "#e2e8f0",
  "#cbd5e1",
  "#2563eb",
  `
  ${cardShell(70, 72, 300, 258, "#ffffff", "#cbd5e1", 22)}
  <rect x="90" y="88" width="152" height="22" rx="11" fill="#eff6ff" stroke="#bfdbfe"/>
  <text x="166" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#2563eb">Telecom Active Call</text>
  <rect x="252" y="88" width="98" height="22" rx="11" fill="#f1f5f9" stroke="#cbd5e1"/>
  <text x="301" y="103" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#475569">00:42 · Live</text>

  ${[
    ["Mute", 90, 126], ["Keypad", 180, 126], ["Speaker", 270, 126],
    ["Hold", 90, 184], ["Add Call", 180, 184], ["Audio", 270, 184],
  ].map(([label, x, y]) => `
    <rect x="${x}" y="${y}" width="80" height="48" rx="12" fill="#f1f5fb" stroke="#dbe3f2"/>
    <circle cx="${Number(x) + 40}" cy="${Number(y) + 18}" r="7" fill="#2563eb" opacity="0.18"/>
    <circle cx="${Number(x) + 40}" cy="${Number(y) + 18}" r="3.5" fill="#2563eb"/>
    <text x="${Number(x) + 40}" y="${Number(y) + 38}" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#0f1b33">${label}</text>
  `).join("")}

  <rect x="90" y="244" width="260" height="26" rx="8" fill="#f8fafc" stroke="#e2e8f0"/>
  <text x="220" y="261" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Cellular mode: native controls · no live SIM recording</text>

  <rect x="150" y="282" width="140" height="32" rx="16" fill="#dc2626"/>
  <text x="220" y="302" text-anchor="middle" font-family="${FONT}" font-size="11" font-weight="800" fill="#ffffff">End Call</text>
  `
);

// 4: VoIP Live Scam Warning (Amber / Red)
const svgVoipScamWarning = squareScene(
  "#fef2f2",
  "#fecaca",
  "#dc2626",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#fecaca", 22)}
  <rect x="82" y="88" width="148" height="22" rx="11" fill="#ecfdf5" stroke="#a7f3d0"/>
  <text x="156" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#059669">LiveKit VoIP · On-Device</text>
  <text x="354" y="103" text-anchor="end" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">CALLER PCM</text>

  <rect x="82" y="122" width="276" height="74" rx="14" fill="#fffbeb" stroke="#f59e0b" stroke-width="1.5"/>
  <rect x="96" y="133" width="92" height="19" rx="9.5" fill="#d97706"/>
  <text x="142" y="146" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="800" fill="#ffffff">AMBER CAUTION</text>
  <text x="96" y="169" font-family="${FONT}" font-size="11.5" font-weight="800" fill="#78350f">Urgency &amp; fee pressure detected</text>
  <text x="96" y="185" font-family="${FONT}" font-size="9" font-weight="600" fill="#92400e">Cue: "abhi verification karo" · Caller stream only</text>

  <rect x="82" y="206" width="276" height="84" rx="14" fill="#fef2f2" stroke="#dc2626" stroke-width="1.5"/>
  <rect x="96" y="218" width="110" height="19" rx="9.5" fill="#dc2626"/>
  <text x="151" y="231" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="800" fill="#ffffff">CRITICAL WARNING</text>
  <text x="96" y="255" font-family="${FONT}" font-size="12" font-weight="800" fill="#7f1d1d">OTP / Bank impersonation pattern</text>
  <text x="96" y="272" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#991b1b">Never share OTP, PIN, or remote screen access</text>

  <text x="220" y="313" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Scored locally via sherpa-onnx · 0 B cloud upload</text>
  `
);

// 5: Real Call History
const svgCallHistory = squareScene(
  "#eff6ff",
  "#bfdbfe",
  "#2563eb",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#cbd8f0", 22)}
  <text x="84" y="102" font-family="${FONT}" font-size="13" font-weight="800" fill="#0f1b33">Real Call History</text>
  <rect x="242" y="86" width="116" height="22" rx="11" fill="#eff6ff" stroke="#bfdbfe"/>
  <text x="300" y="101" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="800" fill="#2563eb">Android CallLog</text>

  <rect x="84" y="118" width="44" height="22" rx="11" fill="#0f1b33"/>
  <text x="106" y="133" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#ffffff">All</text>
  <rect x="134" y="118" width="60" height="22" rx="11" fill="#f1f5fb"/>
  <text x="164" y="133" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Missed</text>
  <rect x="200" y="118" width="68" height="22" rx="11" fill="#f1f5fb"/>
  <text x="234" y="133" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Outgoing</text>
  <rect x="274" y="118" width="68" height="22" rx="11" fill="#f1f5fb"/>
  <text x="308" y="133" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">Incoming</text>

  ${[
    [152, "#2563eb", "Device CallLog Entry", "Type · Timestamp · Duration"],
    [200, "#059669", "Permission-Gated Query", "READ_CALL_LOG · On-device only"],
    [248, "#4b5b78", "Zero Fabricated Rows", "Displays only authentic device logs"],
  ].map(([y, dot, title, sub]) => `
    <rect x="84" y="${y}" width="274" height="40" rx="11" fill="#f8fafc" stroke="#e2e8f0"/>
    <circle cx="104" cy="${Number(y) + 20}" r="8" fill="${dot}" opacity="0.16"/>
    <circle cx="104" cy="${Number(y) + 20}" r="3.5" fill="${dot}"/>
    <text x="122" y="${Number(y) + 17}" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#0f1b33">${title}</text>
    <text x="122" y="${Number(y) + 31}" font-family="${FONT}" font-size="9" font-weight="600" fill="#4b5b78">${sub}</text>
  `).join("")}

  <text x="220" y="313" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#4b5b78">No synthetic call history or cloud sync</text>
  `
);

// 6: Contact Lookup
const svgContacts = squareScene(
  "#ecfdf5",
  "#a7f3d0",
  "#059669",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#bbf7d0", 22)}
  <rect x="82" y="88" width="276" height="32" rx="16" fill="#f1f5fb" stroke="#dbe3f2"/>
  <circle cx="101" cy="104" r="6" fill="none" stroke="#2563eb" stroke-width="2"/>
  <path d="M106 109l4 4" stroke="#2563eb" stroke-width="2" stroke-linecap="round"/>
  <text x="118" y="108" font-family="${FONT}" font-size="10.5" font-weight="700" fill="#4b5b78">Search device ContactsContract</text>

  <rect x="82" y="132" width="276" height="58" rx="14" fill="#f8fafc" stroke="#dbe3f2"/>
  <circle cx="110" cy="161" r="16" fill="#dbeafe"/>
  <text x="110" y="165" text-anchor="middle" font-family="${FONT}" font-size="11" font-weight="800" fill="#2563eb">C</text>
  <text x="136" y="156" font-family="${FONT}" font-size="11" font-weight="800" fill="#0f1b33">Local Contact Provider</text>
  <text x="136" y="172" font-family="${FONT}" font-size="9" font-weight="600" fill="#4b5b78">Number match &amp; quick dial on device</text>

  <rect x="82" y="200" width="276" height="52" rx="14" fill="#ecfdf5" stroke="#a7f3d0"/>
  <text x="98" y="222" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#065f46">Directory Privacy Guarantee</text>
  <text x="98" y="238" font-family="${FONT}" font-size="9" font-weight="600" fill="#047857">Contacts are never uploaded to build crowdsourced lists</text>

  <rect x="82" y="264" width="132" height="42" rx="12" fill="#eff6ff" stroke="#bfdbfe"/>
  <text x="148" y="289" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#2563eb">SIM Call Action</text>
  <rect x="226" y="264" width="132" height="42" rx="12" fill="#059669"/>
  <text x="292" y="289" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#ffffff">VoIP Call Action</text>
  `
);

// 7: Hinglish Normalizer & 12-Category Risk Engine
const svgHinglishRisk = squareScene(
  "#0f1b33",
  "#23355c",
  "#60a5fa",
  `
  ${cardShell(64, 72, 312, 260, "#152340", "#2a4170", 22)}
  <rect x="82" y="88" width="136" height="22" rx="11" fill="#1e3a8a"/>
  <text x="150" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#93c5fd">Hinglish Normalizer</text>
  <rect x="226" y="88" width="132" height="22" rx="11" fill="#064e3b"/>
  <text x="292" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#34d399">12 Risk Categories</text>

  <rect x="82" y="122" width="276" height="52" rx="12" fill="#0b1222" stroke="#24375e"/>
  <text x="96" y="142" font-family="${FONT}" font-size="10" font-weight="800" fill="#f1f5ff">Caller Stream · Hindi / English / Hinglish</text>
  <text x="96" y="160" font-family="${FONT}" font-size="9" font-weight="600" fill="#9fb0ce">Negation guard avoids false flags ("don't share OTP")</text>

  ${[
    ["Impersonation", 82, 186, "#dc2626"], ["OTP / PIN Trap", 178, 186, "#dc2626"], ["KYC Freeze", 274, 186, "#d97706"],
    ["Digital Arrest", 82, 224, "#dc2626"], ["Remote App", 178, 224, "#d97706"], ["Prize / Refund", 274, 224, "#d97706"],
  ].map(([name, x, y, col]) => `
    <rect x="${x}" y="${y}" width="88" height="30" rx="9" fill="#0b1222" stroke="${col}" stroke-width="1.2"/>
    <text x="${Number(x) + 44}" y="${Number(y) + 19}" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="700" fill="#f1f5ff">${name}</text>
  `).join("")}

  <rect x="82" y="266" width="276" height="44" rx="12" fill="#1e293b"/>
  <text x="220" y="286" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#60a5fa">+6 more rules · Deterministic &amp; Explainable</text>
  <text x="220" y="301" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">Shows exact reason tag inside VoIP call card</text>
  `
);

// 8: Share-to-Scan Messages
const svgShareToScan = squareScene(
  "#fffbeb",
  "#fde68a",
  "#d97706",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#fcd34d", 22)}
  <rect x="82" y="88" width="150" height="22" rx="11" fill="#eff6ff"/>
  <text x="157" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#2563eb">Android Share / Paste</text>
  <rect x="240" y="88" width="118" height="22" rx="11" fill="#ecfdf5"/>
  <text x="299" y="103" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="800" fill="#059669">No Inbox Snooping</text>

  <rect x="82" y="122" width="276" height="62" rx="12" fill="#f8fafc" stroke="#e2e8f0"/>
  <text x="96" y="142" font-family="${FONT}" font-size="10" font-weight="800" fill="#0f1b33">User-shared message input</text>
  <text x="96" y="159" font-family="${FONT}" font-size="9" font-weight="600" fill="#4b5b78">Checks pasted or shared text only when you ask</text>
  <text x="96" y="174" font-family="${FONT}" font-size="8.5" font-weight="700" fill="#d97706">Flags: Urgency · Authority Impersonation · OTP Ask</text>

  <rect x="82" y="196" width="132" height="52" rx="12" fill="#fffbeb" stroke="#f59e0b"/>
  <text x="148" y="219" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#92400e">Amber Caution</text>
  <text x="148" y="235" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#b45309">Pressure or KYC cue</text>

  <rect x="226" y="196" width="132" height="52" rx="12" fill="#fef2f2" stroke="#dc2626"/>
  <text x="292" y="219" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#991b1b">High-Risk Trap</text>
  <text x="292" y="235" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#b91c1c">OTP + Link combination</text>

  <rect x="82" y="260" width="276" height="50" rx="12" fill="#0f1b33"/>
  <text x="220" y="283" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#ffffff">100% Offline Heuristic Analysis</text>
  <text x="220" y="299" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">Zero silent reading of SMS or chat apps</text>
  `
);

// 9: Suspicious URL Heuristics
const svgUrlRiskCheck = squareScene(
  "#e0f2fe",
  "#bae6fd",
  "#0891b2",
  `
  ${cardShell(64, 72, 312, 260, "#ffffff", "#7dd3fc", 22)}
  <rect x="82" y="88" width="136" height="22" rx="11" fill="#ecfeff" stroke="#a5f3fc"/>
  <text x="150" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#0891b2">URL Risk Heuristics</text>
  <rect x="228" y="88" width="130" height="22" rx="11" fill="#fef2f2" stroke="#fecaca"/>
  <text x="293" y="103" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="800" fill="#dc2626">Offline Inspector</text>

  <rect x="82" y="122" width="276" height="34" rx="10" fill="#0f1b33"/>
  <text x="96" y="143" font-family="${FONT}" font-size="10" font-weight="700" fill="#93c5fd">scheme://host-check/verify-token</text>

  ${[
    ["IP Literal Host", "Flags raw numeric IP links", "#dc2626", 168],
    ["Punycode / Lookalike", "Detects xn-- homograph spoofing", "#d97706", 204],
    ["Shortener / TLD", "Warns on opaque redirect hops", "#d97706", 240],
  ].map(([t, s, col, y]) => `
    <rect x="82" y="${y}" width="276" height="30" rx="9" fill="#f8fafc" stroke="#e2e8f0"/>
    <circle cx="98" cy="${Number(y) + 15}" r="4.5" fill="${col}"/>
    <text x="112" y="${Number(y) + 18}" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#0f1b33">${t}</text>
    <text x="346" y="${Number(y) + 18}" text-anchor="end" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#4b5b78">${s}</text>
  `).join("")}

  <rect x="82" y="280" width="276" height="34" rx="10" fill="#ecfdf5" stroke="#a7f3d0"/>
  <text x="220" y="301" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#065f46">Evaluated locally · No link preview fetches</text>
  `
);

// 10: On-Device Privacy Controls
const svgPrivacyShield = squareScene(
  "#052e23",
  "#065f46",
  "#34d399",
  `
  ${cardShell(64, 72, 312, 260, "#0b1e23", "#059669", 22)}
  <rect x="82" y="88" width="166" height="22" rx="11" fill="#064e3b"/>
  <text x="165" y="103" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#34d399">On-Device Privacy Shield</text>
  <text x="354" y="103" text-anchor="end" font-family="${FONT}" font-size="9" font-weight="700" fill="#a7f3d0">Zero Cloud AI</text>

  ${[
    ["On-device ASR &amp; LLM-free", "Whisper Tiny INT8 + deterministic rules", 122],
    ["Bounded RAM Audio Buffers", "0 B audio or transcript saved by default", 174],
    ["Explicit Share-to-Scan", "Never reads SMS or chat notifications", 226],
  ].map(([t, s, y]) => `
    <rect x="82" y="${y}" width="276" height="44" rx="12" fill="#0f292e" stroke="#115e59"/>
    <text x="96" y="${Number(y) + 19}" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#f0fdf4">${t}</text>
    <text x="96" y="${Number(y) + 34}" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#99f6e4">${s}</text>
    <rect x="314" y="${Number(y) + 12}" width="32" height="18" rx="9" fill="#059669"/>
    <circle cx="337" cy="${Number(y) + 21}" r="6" fill="#ffffff"/>
  `).join("")}

  <rect x="82" y="280" width="276" height="34" rx="10" fill="#064e3b"/>
  <text x="220" y="301" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="800" fill="#6ee7b7">Audio stays inside volatile device memory</text>
  `
);

// 11: Honest Mode Split
const svgHonestModeSplit = squareScene(
  "#1e293b",
  "#334155",
  "#60a5fa",
  `
  ${cardShell(64, 72, 312, 260, "#0b1222", "#334155", 22)}
  <text x="220" y="101" text-anchor="middle" font-family="${FONT}" font-size="12" font-weight="800" fill="#f1f5ff">Two Distinct Calling Modes</text>

  <rect x="80" y="116" width="134" height="156" rx="14" fill="#121d33" stroke="#2563eb" stroke-width="1.5"/>
  <rect x="92" y="128" width="84" height="18" rx="9" fill="#1e3a8a"/>
  <text x="134" y="140" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="800" fill="#93c5fd">CELLULAR SIM</text>
  <text x="92" y="164" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#ffffff">Android Telecom</text>
  <text x="92" y="182" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">· RoleManager dialer</text>
  <text x="92" y="198" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">· InCallService UI</text>
  <text x="92" y="214" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#9fb0ce">· Real CallLog</text>
  <rect x="90" y="232" width="114" height="28" rx="8" fill="#1e293b"/>
  <text x="147" y="249" text-anchor="middle" font-family="${FONT}" font-size="8" font-weight="800" fill="#93c5fd">No SIM audio capture</text>

  <rect x="226" y="116" width="134" height="156" rx="14" fill="#092221" stroke="#059669" stroke-width="1.5"/>
  <rect x="238" y="128" width="96" height="18" rx="9" fill="#064e3b"/>
  <text x="286" y="140" text-anchor="middle" font-family="${FONT}" font-size="8.5" font-weight="800" fill="#34d399">LIVEKIT VOIP</text>
  <text x="238" y="164" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#ffffff">On-Device Shield</text>
  <text x="238" y="182" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#a7f3d0">· 16 kHz dual PCM</text>
  <text x="238" y="198" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#a7f3d0">· sherpa-onnx ASR</text>
  <text x="238" y="214" font-family="${FONT}" font-size="8.5" font-weight="600" fill="#a7f3d0">· Live scam alerts</text>
  <rect x="236" y="232" width="114" height="28" rx="8" fill="#064e3b"/>
  <text x="293" y="249" text-anchor="middle" font-family="${FONT}" font-size="8" font-weight="800" fill="#6ee7b7">2-device VoIP validation</text>

  <text x="220" y="302" text-anchor="middle" font-family="${FONT}" font-size="9" font-weight="700" fill="#9fb0ce">Clear boundaries · Never overpromises SIM AI</text>
  `
);

// 12: Dual-Stream Audio Pipeline & VoIP Protection Architecture (800 x 1000 ratio -> 480 x 600)
const svgDualStreamEditorial = svgUri(`
  <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 480 600" width="480" height="600">
    <defs>
      <pattern id="eg" width="24" height="24" patternUnits="userSpaceOnUse">
        <path d="M 24 0 L 0 0 0 24" fill="none" stroke="#1e2d4d" stroke-width="0.8" opacity="0.55"/>
      </pattern>
      <radialGradient id="erg" cx="50%" cy="38%" r="55%">
        <stop offset="0%" stop-color="#2563eb" stop-opacity="0.28"/>
        <stop offset="100%" stop-color="#0b1222" stop-opacity="0"/>
      </radialGradient>
    </defs>
    <rect width="480" height="600" fill="#0b1222"/>
    <rect width="480" height="600" fill="url(#eg)"/>
    <circle cx="240" cy="230" r="240" fill="url(#erg)"/>

    <!-- Top architectural header inside safe landscape band -->
    <rect x="52" y="74" width="376" height="328" rx="24" fill="#121d33" stroke="#263b66" stroke-width="1.5"/>

    <rect x="74" y="94" width="154" height="24" rx="12" fill="#172554" stroke="#2563eb"/>
    <text x="151" y="110" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#93c5fd">LiveKit VoIP Pipeline</text>
    <rect x="274" y="94" width="132" height="24" rx="12" fill="#064e3b" stroke="#059669"/>
    <text x="340" y="110" text-anchor="middle" font-family="${FONT}" font-size="10" font-weight="800" fill="#34d399">16 kHz Mono PCM</text>

    <!-- Two separated streams -->
    <rect x="74" y="132" width="158" height="68" rx="14" fill="#0b1222" stroke="#2563eb" stroke-width="1.4"/>
    <text x="90" y="154" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#60a5fa">LOCAL (USER)</text>
    <text x="90" y="171" font-family="${FONT}" font-size="9" font-weight="600" fill="#9fb0ce">Mic capture stream</text>
    <text x="90" y="187" font-family="${FONT}" font-size="8.5" font-weight="700" fill="#34d399">Isolated from caller</text>

    <rect x="248" y="132" width="158" height="68" rx="14" fill="#0b1222" stroke="#059669" stroke-width="1.4"/>
    <text x="264" y="154" font-family="${FONT}" font-size="10.5" font-weight="800" fill="#34d399">REMOTE (CALLER)</text>
    <text x="264" y="171" font-family="${FONT}" font-size="9" font-weight="600" fill="#9fb0ce">LiveKit audio track</text>
    <text x="264" y="187" font-family="${FONT}" font-size="8.5" font-weight="700" fill="#60a5fa">Fed to scam detector</text>

    <!-- Flow connectors -->
    <path d="M153 200v18M327 200v18" stroke="#60a5fa" stroke-width="1.6" stroke-dasharray="3 3"/>

    <!-- Offline Speech Engine -->
    <rect x="74" y="218" width="332" height="58" rx="14" fill="#172554" stroke="#3b82f6"/>
    <text x="240" y="242" text-anchor="middle" font-family="${FONT}" font-size="11.5" font-weight="800" fill="#ffffff">sherpa-onnx Offline Speech Recognition</text>
    <text x="240" y="261" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#bfdbfe">Silero VAD + Whisper Tiny INT8 · On-device CPU</text>

    <path d="M240 276v16" stroke="#34d399" stroke-width="1.6"/>

    <!-- Hinglish & Risk Engine -->
    <rect x="74" y="292" width="332" height="58" rx="14" fill="#092221" stroke="#059669"/>
    <text x="240" y="316" text-anchor="middle" font-family="${FONT}" font-size="11.5" font-weight="800" fill="#6ee7b7">Hinglish Normalizer + 12-Category Risk Engine</text>
    <text x="240" y="335" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#a7f3d0">Negation-aware rules · Amber / Red live warning</text>

    <text x="240" y="382" text-anchor="middle" font-family="${FONT}" font-size="9.5" font-weight="700" fill="#9fb0ce">Bounded RAM buffers · Zero cloud ASR or LLM</text>

    <!-- Lower ambient card details visible in portrait editorial view -->
    <rect x="52" y="422" width="376" height="106" rx="18" fill="#0f1b33" stroke="#1e2d4d"/>
    <text x="76" y="452" font-family="${FONT}" font-size="11" font-weight="800" fill="#f1f5ff">Platform Boundary Guarantee</text>
    <text x="76" y="473" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#9fb0ce">Cellular SIM calls use Android Telecom (InCallService)</text>
    <text x="76" y="492" font-family="${FONT}" font-size="9.5" font-weight="600" fill="#9fb0ce">and do not capture or transcribe carrier audio.</text>
    <text x="76" y="511" font-family="${FONT}" font-size="9" font-weight="700" fill="#34d399">Two-device physical testing tracks live VoIP validation.</text>
  </svg>
`);

export const callRakshakCards: CallRakshakCard[] = [
  {
    id: 1,
    title: "Home Overview",
    category: "Dialer",
    description:
      "Material 3 home dashboard separating Default SIM Dialer status (Android Telecom) from CallRakshak VoIP protection across five clean destinations.",
    width: 440,
    height: 440,
    src: svgHomeOverview,
  },
  {
    id: 2,
    title: "Smart Dial Pad",
    category: "Dialer",
    description:
      "T9 dial pad wired to Android Telecom for genuine carrier calling alongside explicit CallRakshak VoIP call initiation.",
    width: 440,
    height: 440,
    src: svgDialPad,
  },
  {
    id: 3,
    title: "Incoming Call UI",
    category: "Dialer",
    description:
      "Native InCallService incoming call surface showing clear mode context with responsive answer and decline controls.",
    width: 440,
    height: 440,
    src: svgIncomingCall,
  },
  {
    id: 4,
    title: "Ongoing Call Controls",
    category: "Dialer",
    description:
      "Active Telecom call controls (mute, keypad, speaker, hold, add call, audio route) without misleading SIM audio capture claims.",
    width: 440,
    height: 440,
    src: svgOngoingCall,
  },
  {
    id: 5,
    title: "VoIP Live Scam Warning",
    category: "Safety",
    description:
      "Two-tier Amber caution and Red critical warning overlay inside CallRakshak LiveKit VoIP calls, surfacing clear matched scam reasons locally.",
    width: 440,
    height: 440,
    src: svgVoipScamWarning,
  },
  {
    id: 6,
    title: "Real Call History",
    category: "Dialer",
    description:
      "Permission-gated Android CallLog integration showing real device call types, timestamps, and durations with zero synthetic logs.",
    width: 440,
    height: 440,
    src: svgCallHistory,
  },
  {
    id: 7,
    title: "Contact Lookup",
    category: "Dialer",
    description:
      "Local ContactsContract lookup for instant matching and dialing without uploading your personal address book to external servers.",
    width: 440,
    height: 440,
    src: svgContacts,
  },
  {
    id: 8,
    title: "Hinglish & Risk Engine",
    category: "VoIP AI",
    description:
      "Hindi, English, and Hinglish text normalizer with negation awareness scoring 12 structured scam risk categories on device.",
    width: 440,
    height: 440,
    src: svgHinglishRisk,
  },
  {
    id: 9,
    title: "Share-to-Scan Messages",
    category: "Safety",
    description:
      "User-initiated Android Share Sheet and paste scanner evaluating suspicious messages offline for urgency, authority impersonation, and OTP/PIN traps.",
    width: 440,
    height: 440,
    src: svgShareToScan,
  },
  {
    id: 10,
    title: "Suspicious URL Heuristics",
    category: "Safety",
    description:
      "Offline link analyzer inspecting IP literal hosts, punycode lookalikes, shorteners, suspicious TLDs, and credential queries locally.",
    width: 440,
    height: 440,
    src: svgUrlRiskCheck,
  },
  {
    id: 11,
    title: "On-Device Privacy Controls",
    category: "Safety",
    description:
      "Transparent local-only controls: no cloud ASR or LLM, bounded volatile RAM buffers, zero permanent audio storage, and no silent SMS snooping.",
    width: 440,
    height: 440,
    src: svgPrivacyShield,
  },
  {
    id: 12,
    title: "Honest Mode Split",
    category: "VoIP AI",
    description:
      "Clear boundary between Android Telecom SIM calling and LiveKit VoIP calling—keeping platform capabilities accurate and verifiable.",
    width: 440,
    height: 440,
    src: svgHonestModeSplit,
  },
  {
    id: 13,
    title: "Dual-Stream 16 kHz Audio Pipeline",
    category: "VoIP AI",
    description:
      "LiveKit VoIP architecture separating LOCAL (USER) and REMOTE (CALLER) 16 kHz mono PCM streams through Silero VAD and offline Whisper Tiny INT8 via sherpa-onnx.",
    width: 800,
    height: 1000,
    src: svgDualStreamEditorial,
  },
];

function avatarBadge(bg: string, fg: string, glyph: string): string {
  return svgUri(`
    <svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 120 120" width="120" height="120">
      <rect width="120" height="120" rx="60" fill="${bg}"/>
      ${glyph.replaceAll("CURRENT", fg)}
    </svg>
  `);
}

export const stackLayers: StackLayer[] = [
  {
    id: "android-telecom",
    name: "Android Telecom",
    badge: "Core Layer",
    specialty: "RoleManager & InCallService",
    color: "lavender",
    tilt: -8,
    avatarSrc: avatarBadge(
      "#dbeafe",
      "#1d4ed8",
      `<path d="M40 38c0 24 18 42 42 42l8-8 10 5-3 11c-22 2-51-27-49-49l11-3 5 10-10 4z" fill="CURRENT"/>`
    ),
    card: callRakshakCards[2],
    highlights: [
      "Registers cleanly as the Default Phone app (ROLE_DIALER) and Caller ID & Spam app (ROLE_CALL_SCREENING).",
      "Drives incoming, ongoing, hold, mute, DTMF, and audio-route UX through Android InCallService.",
      "Screens SIM callers locally via Room spam reports, carrier STIR/SHAKEN, Restricted ID, and 140xx/1600xx rules.",
      "Includes Mid-Call Scam Check ('Check What Caller Asked' -> End Call & Flag Spam) without capturing SIM audio.",
    ],
  },
  {
    id: "livekit-voip",
    name: "LiveKit VoIP",
    badge: "Audio Transport",
    specialty: "Separate USER & CALLER streams",
    color: "pink",
    tilt: 6,
    avatarSrc: avatarBadge(
      "#d1fae5",
      "#047857",
      `<rect x="28" y="42" width="10" height="36" rx="5" fill="CURRENT"/>
       <rect x="46" y="30" width="10" height="60" rx="5" fill="CURRENT"/>
       <rect x="64" y="38" width="10" height="44" rx="5" fill="CURRENT"/>
       <rect x="82" y="26" width="10" height="68" rx="5" fill="CURRENT"/>`
    ),
    card: callRakshakCards[12],
    highlights: [
      "Powers CallRakshak VoIP calls with distinct LOCAL (USER) and REMOTE (CALLER) audio pipelines.",
      "Decodes WebRTC Float32 & split-band audio into 16 kHz mono PCM streams in bounded memory buffers.",
      "Separates caller speech from your own voice before speech recognition and risk scoring.",
      "Triggers real-time banners, sound/haptics, and heads-up Android notifications on scam triggers.",
    ],
  },
  {
    id: "sherpa-onnx",
    name: "sherpa-onnx",
    badge: "Offline ASR",
    specialty: "Whisper Tiny INT8 & Silero VAD",
    color: "cream",
    tilt: -5,
    avatarSrc: avatarBadge(
      "#e2e8f0",
      "#0f1b33",
      `<rect x="34" y="34" width="52" height="52" rx="12" fill="none" stroke="CURRENT" stroke-width="7"/>
       <rect x="48" y="48" width="24" height="24" rx="5" fill="CURRENT"/>
       <path d="M46 22v10M74 22v10M46 88v10M74 88v10M22 46h10M22 74h10M88 46h10M88 74h10" stroke="CURRENT" stroke-width="6" stroke-linecap="round"/>`
    ),
    card: callRakshakCards[10],
    highlights: [
      "Runs quantized Whisper Tiny INT8 speech recognition completely offline on Android 8.0–16 (incl. Android 12).",
      "Uses Silero VAD to gate voice activity so idle silence is ignored and RAM remains bounded.",
      "Supports single-phone Live Mic AI Check in Demo Mode as well as live two-way LiveKit VoIP calls.",
      "Zero audio chunks or call transcripts leave the device to a cloud ASR or cloud LLM.",
    ],
  },
  {
    id: "risk-engine",
    name: "Risk Engine",
    badge: "12 Categories",
    specialty: "Hindi, English & Hinglish aware",
    color: "yellow",
    tilt: 8,
    avatarSrc: avatarBadge(
      "#fef3c7",
      "#b45309",
      `<path d="M60 24l32 13v22c0 20-13 35-32 41-19-6-32-21-32-41V37l32-13z" fill="none" stroke="CURRENT" stroke-width="7" stroke-linejoin="round"/>
       <path d="M60 44v18M60 72v4" stroke="CURRENT" stroke-width="8" stroke-linecap="round"/>`
    ),
    card: callRakshakCards[7],
    highlights: [
      "Normalizes Romanized Hinglish, Hindi, and English transcripts before scoring.",
      "Applies negation checks so cautionary phrases do not trigger naive keyword false positives.",
      "Evaluates 12 structured scam categories across VoIP speech and user-shared messages.",
      "Surfaces clear Amber caution and Red critical warnings with explicit human-readable reasons.",
    ],
  },
];
