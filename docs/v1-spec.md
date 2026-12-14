# v1 Product & Technical Specification (v1.0.0 – v1.5.3)

> **Status**: Shipped (v1.0.0 → v1.5.3)  
> **App Name**: `Dwyane Bot`  
> **Application ID**: `com.dwyanelin.dwyanebot`  
> **Target Platforms**:
> - **Android Flagship**: Native Kotlin 2.0 + Jetpack Compose + Material 3 (`minSdk = 28`, `compileSdk = 35`, `targetSdk = 35`; primary test device: Samsung Galaxy S24 / One UI 9)
> - **Cross-Platform Web PWA & Download Hub**: React 19 + Strict TypeScript + Tailwind CSS + Vite PWA (`https://dwyanelin.github.io/dwyane-bot/`)  
> **Repository**: Public GitHub (`dwyanelin/dwyane-bot`) → Signed Release APK + GitHub Pages

---

## 1. Vision, Principles & Honest OS Boundaries

**Dwyane Bot** eliminates the daily context-switching friction of *"pick up phone → fingerprint unlock → hunt for app icon → open → type"* by keeping a voice command cockpit ready to dispatch actions in < 1 second.

### Core Principles
- **Zero Login, Zero Ads, Local-First**: Works immediately out of the box with no accounts, no analytics, and no backend servers.
- **Deterministic Speed First**: High-frequency daily actions (navigation, timers, alarms, media search, personal macros) parse locally in milliseconds with 100% predictability.
- **Honest OS Security Boundaries**:
  - No legitimate app can bypass Android/iOS hardware fingerprint locks (TEE / Secure Enclave). Hands-free lock-screen execution on Android pairs `setShowWhenLocked(true)` + `ForegroundService` with the user's Android **Extend Unlock (Smart Lock)** (e.g., home location or trusted Bluetooth car adapter/earbuds).
  - On iOS, Apple restricts background third-party microphone capture and direct app launching; the Web PWA + iOS Shortcuts provides the cleanest supported iPhone experience (Screen Wake Lock cockpit + URL Schemes).

---

## 2. In-Scope Features & Acceptance Criteria

### F1. Voice Standby Service, Modes & Entry Points
- **Listening Modes (`ListeningMode`)**:
  - `WAKE_WORD`: Filters ambient speech; activates on wake phrases (default: `嘿 dwyane`, `hey dwyane`, `嘿小助手`, `呼叫小助手`; customizable) with an 8-second follow-up window when the user says only the wake phrase.
  - `ALWAYS_ON`: Wake-word-free direct execution for driving or hands-busy cockpit use.
  - `PUSH_TO_TALK`: Single-shot capture via in-app button, Android Quick Settings Tile (`QuickVoiceTileService`), or Digital Assistant launch intent (`ACTION_ASSIST` / `ACTION_VOICE_COMMAND`).
- **Background Survival**: Runs inside a `microphone`-type Android `ForegroundService` (`VoiceStandbyService`) with persistent ongoing notification and stop action.
- **AC**: Tapping the orb starts continuous background listening with haptic + optional TTS feedback; Quick Settings Tile triggers single-shot listening from anywhere.

### F2. Dual Audio Standby Architecture (Local Native vs. Zero-Interrupt)
- **Mode A — Free Local Native Engine (Default, No API Key Required)**:
  - Uses Android's built-in `Google SpeechRecognizer` locked to `zh-TW` (highest accuracy for Taiwanese Mandarin short commands, zero cost).
  - **Media Auto-Yield Protection**: Because `Google SpeechRecognizer` forcibly grabs Android `AudioFocus` (pausing background YouTube/Spotify), the service checks `AudioManager.isMusicActive` before each cycle when `autoYieldDuringMediaPlayback = true`:
    - While Dwyane's own TTS is speaking (`AssistantRuntimeBus.isTtsSpeaking()`), pauses briefly (700ms) without falsely reporting background media playback.
    - While external media plays, pauses recognizer cycling, updates engine label to `系統語音引擎（影音播放中 · 已自動避讓）`, and shows `偵測到背景影音播放中，已自動避讓不打斷（請改點「單次收音」或下拉快捷磚觸發）`.
    - Within ~2.5s after media stops (and on `onReadyForSpeech`), immediately restores `本地語音待命中（可正常使用）— …` and normal engine label.
- **Mode B — Zero-Interrupt Cockpit Engine (Optional, Gemini API Key Configured)**:
  - Uses low-level `AudioRecord` (16kHz mono 16-bit PCM) + hardware `AcousticEchoCanceler` + `NoiseSuppressor` + pure-Kotlin `VoiceActivityBuffer` (VAD + 44-byte WAV encoder). Never requests Android `AudioFocus`, so background YouTube/Spotify playback never pauses.
  - **Galaxy S24 Mic Priority (Locked)**: `AudioSource.VOICE_COMMUNICATION` MUST be attempted first (preserves Samsung hardware AGC/AEC for far-field speech), falling back to `VOICE_RECOGNITION` and `MIC`; default `vadSensitivityRms = 1100` (slider `400..2500`).
  - **Official Dedicated 2-Model Speech Failover**:
    - Primary: `gemini-transcribe-1` (Google official dedicated speech-to-text model).
    - Fallback: `gemini-3.5-transcribe` (Google official previous-generation dedicated speech model).
    - Invokes `onModelAttempt(activeModel, isFallback)` before each HTTP attempt so UI immediately displays `收到語音，正在使用 ${activeModel} 辨識（高負載將自動備援）` and switches live to the fallback model name if failover occurs.
    - Filters `thought: true` response parts, removes spaces between CJK characters and digits, normalizes Simplified → Traditional command terms (`导航` → `導航`, etc.), and treats `NONE` sentinel as ignored background noise.
- **AC**: Local mode never stays stuck on the media-yield banner after YouTube stops; zero-interrupt mode captures speech without pausing background YouTube and visibly reflects fallback model switches in the UI.

### F3. Dual-Core NLU, Multi-Command Chaining & Voice Macros
- **Local Deterministic NLU (`LocalIntentParser` + `ChineseNumberParser` + `AppAliasCatalog`)**:
  - Supports navigation (`導航到台北101`, `附近美食`), timers (`設定3分鐘計時器`, `一個半小時`), alarms (`設明天早上七點半的鬧鐘`), media search (YouTube, YouTube Music, Spotify), phone dial, LINE/SMS drafts, camera, system settings, AI app launch, installed app discovery with Taiwanese aliases (`賴` → LINE, `哀居` → Instagram, `脆` → Threads, `熊貓` → foodpanda), and fallback web search.
- **Multi-Command Chaining (`CompoundCommandPlanner`)**:
  - Splits compound utterances or Voice Macros on conjunctions (`並`, `並且`, `然後`, `接著`, `順便`, `同時`, `+`, `and`, `then`).
  - Orders steps so background/fast actions (timers/alarms) execute first, media playback executes with a 2.8s launch buffer, and foreground-dominant navigation (Google Maps) launches last.
- **Voice Macros (`VoiceMacro`)**:
  - User-editable personal trigger phrases (e.g., `下班模式` → `導航去台北車站並開啟 YouTube Music 排行榜音樂`).
- **Gemini Text NLU Fallback (`GeminiIntentClient.resolveWithGemini`)**:
  - Triggered only for single utterances with local confidence `< 0.80` when a Gemini API key is configured.
  - Automatically routes transcribe-only models (`*transcribe*`) to `gemini-3.5-flash-lite` (fallback `gemini-4-hydrogen`) for JSON-mode text intent parsing.
- **AC**: `導航去租屋並開啟 YouTube Music 排行榜音樂` launches YouTube Music first and Google Maps navigation last; macros expand deterministically in < 10ms.

### F4. 3-Second Anti-Mistake Safety Gate (`SafetyGatePolicy`)
- High-impact actions (`CALL_PHONE`, `SEND_MESSAGE`, or `CONFIRM_REQUIRED`) trigger a 3-second visual + spoken countdown when `safetyConfirmationEnabled = true`.
- Saying `取消` / `不要` / `停` / `cancel` or tapping Cancel aborts immediately; tapping Confirm executes right away.
- **AC**: Accidental background chatter cannot dial a phone number or fire a message without the 3-second abort window.

### F5. Material 3 Verified API Key Credential UX (Android & Web)
- Pasting a Gemini API key (`AIza...` or `AQ....`) and tapping **"驗證並套用金鑰"** validates live against `GET /v1beta/models?pageSize=1` before saving.
- On success: stores encrypted via Android Keystore (`EncryptedSharedPreferences`) / local browser storage, transitions smoothly via `AnimatedContent` into a read-only emerald verified card showing the masked key (`AQ.Ab8••••••••9012`), and shows a Material 3 `Snackbar` confirmation.
- Tapping the trailing `×` icon removes the key, restores the input form, switches back to the free local engine, and displays a cancellation `Snackbar`.
- **AC**: Invalid keys show inline error feedback without saving; valid keys lock into a non-editable card with one-tap removal.

### F6. In-App GitHub Releases Auto-Updater (Locked Product Decision)
- `MainActivity.onCreate` (forced) and `onResume` (60s throttled) check GitHub Releases via API + 302 `/releases/latest` redirect fallback (`AppUpdateManager` + `AppUpdateChecker`).
- When a newer SemVer exists, displays an update banner on the home screen; tapping downloads the signed APK to `cacheDir` with progress indicator and triggers Android package install via `FileProvider` + `REQUEST_INSTALL_PACKAGES`.
- **Locked Decision**: Retain in-app APK installation for best UX even though sideloaded APKs show a Google Play Protect prompt until published on Google Play.
- **AC**: Returning to foreground on an older version displays the update banner and installs the latest signed APK without losing local preferences or history.

### F7. Cross-Platform Web PWA & Download Hub (`web/`)
- Deployed on GitHub Pages (`https://dwyanelin.github.io/dwyane-bot/`).
- Provides direct Android APK download button, desktop QR Code scanner modal, iPhone Safari "Add to Home Screen" guide, Screen Wake Lock cockpit, Web Speech API standby, local NLU parity, Macros, History, and verified Gemini API Key card.

---

## 3. Out of Scope (Deferred Beyond v1)

- Direct third-party cloud productivity writers (Notion API) — added in [docs/v2-spec.md](v2-spec.md).
- Custom alarm reminder label extraction & RVX media routing — added in [docs/v2-spec.md](v2-spec.md).
- Multi-step closed-app Accessibility workflows (IG DM, LINE, Shopee sort, Uber Eats) — added in [docs/v2.1-spec.md](v2.1-spec.md).
- Cloud user accounts, cross-device sync, or Play Store publishing.

---

## 4. Core Domain Model Reference

| Concept | Location | Responsibility |
| :--- | :--- | :--- |
| `AppSettings` / `ListeningMode` | `domain/model/VoiceModels.kt` | Persisted listening, audio engine, VAD (`1100` RMS), model, and safety preferences |
| `ParsedCommand` / `CommandActionType` | `domain/model/VoiceModels.kt` | Structured intent output with confidence, risk level, spoken reply, and optional UI task |
| `WakeWordDetector` | `domain/nlu/WakeWordDetector.kt` | Wake-word detection with fuzzy Mandarin tolerance and payload stripping |
| `LocalIntentParser` / `ChineseNumberParser` | `domain/nlu/` | Zero-latency Traditional Chinese rule parser and clock/duration extractor |
| `CompoundCommandPlanner` | `domain/nlu/CompoundCommandPlanner.kt` | Conjunction splitting, macro expansion, and foreground-safe step ordering |
| `SafetyGatePolicy` | `domain/nlu/SafetyGatePolicy.kt` | Determines whether a command requires the 3-second confirmation gate |
| `VoiceActivityBuffer` | `domain/audio/VoiceActivityBuffer.kt` | Pure-Kotlin RMS VAD framer with pre-roll and 44-byte WAV encoder |
| `AppUpdateChecker` | `domain/update/AppUpdateChecker.kt` | SemVer comparison and release update decision logic |

---

## 5. Non-Functional Requirements

- **Latency**: Local NLU parsing < 10ms; dedicated cloud transcription (`gemini-transcribe-1` / `gemini-3.5-transcribe`) ~1s on healthy network.
- **Privacy & Security**: API keys stored exclusively in Android Keystore `EncryptedSharedPreferences`; zero telemetry; zero secrets in git history.
- **Quality Gates**: Android Detekt (`maxIssues = 0`), Android Lint (`abortOnError = true`), JUnit4 tests, Web ESLint + strict TypeScript + Vitest coverage + production build, and `apksigner` verification on Release CD.
