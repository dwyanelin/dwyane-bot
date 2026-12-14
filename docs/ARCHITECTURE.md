# Architecture Overview (v2.1.0)

**Dwyane Bot** is a modular monorepo delivering a **Native Android Flagship App (`android/`)** and a **Cross-Platform Web PWA & Download Hub (`web/`)**.

```mermaid
flowchart TD
    User(["Voice Command / Quick Tile / Text"]) --> Audio{"Audio Engine Mode"}
    Audio -- "No API Key (Default)" --> LocalSTT["Android Google SpeechRecognizer (zh-TW)\nMedia Auto-Yield + TTS Guard"]
    Audio -- "Gemini Key Present" --> ZeroInt["Zero-Interrupt AudioRecord + VAD\n(VOICE_COMMUNICATION · 1100 RMS)\ngemini-transcribe-1 -> gemini-3.5-transcribe"]
    LocalSTT --> Wake["WakeWordDetector\n(Wake-Word / Always-On / Single-Shot)"]
    ZeroInt --> Wake
    Wake --> Planner["CompoundCommandPlanner\n(Macros + Multi-Command Splitting + Priority Order)"]
    Planner --> NLU["LocalIntentParser + ExtendedIntentMatchers\n(Zero-Latency zh-TW Rules + Contact Aliases)"]
    NLU --> Conf{"Confidence >= 0.80\nor Offline?"}
    Conf -- Yes --> Safety
    Conf -- "Low Confidence +\nGemini Key" --> GeminiNLU["Gemini Text NLU\n(gemini-3.5-flash-lite JSON Mode)"]
    GeminiNLU --> Safety{"SafetyGatePolicy\n(Call / IG / LINE?)"}
    Safety -- "Safe" --> Coord["CommandExecutionCoordinator"]
    Safety -- "High Impact" --> Gate["3s Cancellable Voice/Touch Countdown"]
    Gate --> Coord
    Coord --> T1["Tier 1: Native OS Intents & Device Controls\n(Maps Nav, Labeled Alarm/Timer, Volume, Torch, DND)"]
    Coord --> T2["Tier 2: Official Cloud REST APIs\n(Notion Page/DB Auto-Writer, Smart Home Webhooks)"]
    Coord --> T3["Tier 3: Media & App Routing\n(RVX / RVX Music / YouTube / Spotify / Installed Apps)"]
    Coord --> T4["Tier 4: Local Multi-Step Accessibility Engine\n(IG DM, LINE, Shopee Top Sales, Uber Eats + 5s UI Inspector)"]
```

## Repository Structure

```text
dwyane-bot/
├── AGENTS.md                        # Authoritative engineering & Co-Founder rulebook
├── ROADMAP.md                       # Cross-version overview and future milestones
├── .editorconfig                    # Shared formatting defaults
├── .githooks/pre-commit             # Smart path-filtered secret & quality gate
├── .github/workflows/
│   ├── ci.yml                       # PR CI Gate (Web + Android Detekt/Lint/Tests/APK)
│   └── deploy.yml                   # CD Release (GitHub Pages + Signed APK + SHA256SUMS)
├── docs/
│   ├── ARCHITECTURE.md              # This file
│   ├── v1-spec.md                   # v1.0.0–v1.5.3 foundation specification
│   ├── v2-spec.md                   # v2.0.0 Notion, RVX, Alarm labels, Device Control, Webhooks
│   └── v2.1-spec.md                 # v2.1.0 Multi-Step Accessibility Engine & Contact Aliases
├── android/                         # Native Kotlin + Jetpack Compose + Material 3 app
│   └── app/src/main/java/com/dwyanelin/dwyanebot/
│       ├── domain/                  # Pure models, NLU parsers, VAD, SemVer, UI workflow recipes
│       ├── data/                    # Keystore prefs, Gemini, Notion, Webhook, Updater, App scanner
│       ├── service/                 # Standby, AudioRecord, Accessibility engine, Dispatcher, Bus
│       └── ui/                      # Jetpack Compose Material 3 cockpit & settings screens
└── web/                             # React 19 + Strict TypeScript + Tailwind + Vite PWA
```

## Key Architectural Boundaries

1. **Zero-Dependency Domain Logic (`domain/`)**: NLU rules (`LocalIntentParser`, `ExtendedIntentMatchers`, `CompoundCommandPlanner`, `WakeWordDetector`, `ChineseNumberParser`), VAD/WAV framing (`VoiceActivityBuffer`), update comparison (`AppUpdateChecker`), and Accessibility step definitions (`AppWorkflowRecipes`) stay decoupled from Compose UI so unit tests run deterministically in milliseconds.
2. **State & Execution Separation**: `AssistantRuntimeBus` owns reactive `StateFlow` UI state, while `CommandExecutionCoordinator` handles workflow construction and asynchronous cloud/local dispatch.
3. **Privacy-First Credential Storage**: Gemini API keys and Notion Integration Tokens are encrypted via Android Keystore (`EncryptedSharedPreferences`) and validated live before persisting.
4. **On-Device Closed-App Automation**: `DwyaneAccessibilityService` + `AccessibilityNodeMatcher` run multi-step workflows entirely on-device with a 28-second TTL, mandatory 3-second confirmation for IG/LINE messages, and privacy-redacted UI tree snapshots (> 24 chars masked).
