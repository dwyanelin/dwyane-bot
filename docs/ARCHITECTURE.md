# Architecture Overview (v2.5+)

**Dwyane Bot** is a modular two-module **Native Android** voice command cockpit (`:core:domain` + `:app`) built with Kotlin 2.0, Jetpack Compose, and Material 3.

```mermaid
flowchart TD
    User(["Voice Command / Quick Tile / Text"]) --> Audio{"Audio Engine Mode"}
    Audio -- "No API Key (Default)" --> LocalSTT["Android Google SpeechRecognizer (zh-TW)\nMedia Auto-Yield + TTS Guard"]
    Audio -- "Gemini Key Present" --> ZeroInt["Zero-Interrupt AudioRecord + VAD\n(Context-Aware Route · 1100 RMS)\ngemini-transcribe-1 -> gemini-3.5-transcribe"]
    LocalSTT --> Wake["WakeWordDetector\n(Wake-Word / Always-On / Single-Shot)"]
    ZeroInt --> Wake
    Wake --> Planner["CompoundCommandPlanner\n(Macros + Multi-Command Splitting + Priority Order)"]
    Planner --> NLU["LocalIntentParser + ExtendedIntentMatchers\n(Zero-Latency zh-TW Rules + Contact Aliases)"]
    NLU --> Conf{"Confidence >= 0.80\nor Offline?"}
    Conf -- Yes --> Safety
    Conf -- "Low Confidence +\nGemini Key" --> GeminiNLU["Gemini Text NLU\n(gemini-3.5-flash-lite JSON Mode)"]
    GeminiNLU --> Safety{"SafetyGatePolicy\n(Call / High-Impact?)"}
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
├── .editorconfig                    # Shared Android Kotlin formatting defaults
├── .githooks/pre-commit             # Smart secret, ktlint, Detekt & Kover quality gate
├── build.gradle.kts                 # Root plugins, Kotlin -Werror, ktlint & Detekt config
├── settings.gradle.kts              # Two-module graph: :core:domain + :app
├── config/detekt/detekt.yml         # Zero-issue static analysis rules
├── .github/workflows/
│   ├── ci.yml                       # PR CI Gate (ktlint, Detekt, Kover, Lint, Release AAB, Policy)
│   └── deploy.yml                   # CD Release (Signed AAB -> Google Play Internal + Archival GitHub Release)
├── docs/
│   ├── ARCHITECTURE.md              # This file
│   ├── privacy-policy.html          # Bilingual zh-TW/EN privacy policy (GitHub Pages)
│   ├── v1-spec.md                   # v1.0.0–v1.5.3 foundation specification
│   ├── v2-spec.md                   # v2.0.0 Notion, RVX, Alarm labels, Device Control, Webhooks
│   ├── v2.1-spec.md                 # v2.1.0 Multi-Step Accessibility Engine & Contact Aliases
│   └── v2.5-spec.md                 # v2.5 Pure Google Play, Centered Update Modal & zh-TW UI Craft
├── core/domain/                     # Pure JVM Kotlin module (zero Android dependencies)
│   └── src/main/kotlin/com/dwyanelin/dwyanebot/domain/
│       ├── model/                   # Command models, presets, settings, contact aliases
│       ├── nlu/                     # LocalIntentParser, ExtendedIntentMatchers, CompoundPlanner, WakeWord
│       ├── audio/                   # VoiceActivityBuffer (VAD + WAV framing), ZeroInterruptRoutingPolicy
│       ├── update/                  # AppUpdateInfo
│       └── automation/              # UiWorkflowModels, AppWorkflowRecipes
└── app/                             # Native Android Jetpack Compose + Material 3 app (Pure Google Play)
    └── src/main/java/com/dwyanelin/dwyanebot/
        ├── data/                    # Keystore prefs, Gemini, Notion, Webhook, Play In-App Updates & State Transitions, App scanner
        ├── service/                 # Standby, AudioRecord, MediaAudioRouteMonitor, Accessibility engine, Dispatcher, Bus
        └── ui/                      # Jetpack Compose Material 3 cockpit, UpdatePromptDialog, UiDisplayLabels & settings screens
```

## Key Architectural Boundaries

1. **Zero-Dependency Pure JVM Domain Module (`:core:domain`)**: NLU rules (`LocalIntentParser`, `ExtendedIntentMatchers`, `CompoundCommandPlanner`, `WakeWordDetector`, `ChineseNumberParser`), VAD/WAV framing & routing policy (`VoiceActivityBuffer`, `ZeroInterruptRoutingPolicy`), and Accessibility step definitions (`AppWorkflowRecipes`) compile on pure JVM with zero `android.*` imports, running deterministic JUnit4 tests in milliseconds under a strict Kover gate (`>= 90%` Line, `>= 75%` Branch on business logic).
2. **Pure Google Play Distribution**: Single release track (`compileSdk / targetSdk = 36`, full R8 obfuscation + `mapping.txt`, official Google Play In-App Updates `AppUpdateType.FLEXIBLE`), verified in CI to exclude `REQUEST_INSTALL_PACKAGES` and APK `FileProvider`.
3. **State & Execution Separation**: `AssistantRuntimeBus` owns reactive `StateFlow` UI state, while `CommandExecutionCoordinator` handles workflow construction and asynchronous cloud/local dispatch.
4. **Privacy-First Credential Storage**: Gemini API keys and Notion Integration Tokens are encrypted via Android Keystore (`EncryptedSharedPreferences`) and validated live before persisting.
5. **On-Device Closed-App Automation**: `DwyaneAccessibilityService` + `AccessibilityNodeMatcher` run multi-step workflows entirely on-device with a 28-second TTL, immediate draft-only execution for IG/LINE messages (never auto-clicks Send), and privacy-redacted UI tree snapshots (> 24 chars masked).
