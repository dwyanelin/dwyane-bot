# v1 (v1.0.0 – v1.5.3) — Voice Command Cockpit & Dual-Engine Foundation

> **Status**: Completed  
> **Releases**: `v1.0.0` → `v1.5.3`  
> **App Name**: `Voice Shortcuts (語音捷徑)`  
> **Application ID**: `com.dwyanelin.voiceshortcuts`  
> **Target Platform**: Native Android (Kotlin 2.0 + Jetpack Compose + Material 3; `minSdk = 28`; originally `compileSdk = 35` in v1, upgraded to `compileSdk = 36` / `targetSdk = 36` in v2.5; primary test device: Samsung Galaxy S24 / One UI 9)  
> **Repository**: Public GitHub (`dwyanelin/voice-shortcuts`) → Distributed via Google Play Internal Testing (superseded v1 GitHub APK distribution in [docs/v2.5-spec.md](v2.5-spec.md))

---

## 1. Vision, Principles & Honest OS Boundaries

**Voice Shortcuts (語音捷徑)** eliminates the daily context-switching friction of *"pick up phone → fingerprint unlock → hunt for app icon → open → type"* by keeping a voice command cockpit ready to dispatch actions in < 1 second.

### Core Principles
- **Zero Login, Zero Ads, Local-First**: Works immediately out of the box with no accounts, no analytics, and no backend servers.
- **Deterministic Speed First**: High-frequency daily actions (navigation, timers, alarms, media search, personal macros) parse locally in milliseconds with 100% predictability.
- **Honest OS Security Boundaries**:
  - No legitimate app can bypass Android hardware fingerprint locks (TEE). Hands-free lock-screen execution pairs `setShowWhenLocked(true)` + `ForegroundService` with Android **Extend Unlock (Smart Lock)** (e.g., home location or trusted Bluetooth car adapter/earbuds).
  - *Historical note*: An initial Web PWA companion was retired after v2.1.0 because browser sandboxes on iOS cannot replicate background standby, native alarms, hardware controls, CORS-free Notion API writes, or Accessibility automation.

---

## 2. In-Scope Features & Acceptance Criteria

### F1. Voice Standby Service, Modes & Entry Points
- **Listening Modes (`ListeningMode`)**:
  - `WAKE_WORD`: Filters ambient speech; activates on wake phrases (default: `嘿語音捷徑`, `呼叫語音捷徑`, `嘿小助手`, `呼叫小助手`; customizable) with an 8-second follow-up window when the user says only the wake phrase.
  - `ALWAYS_ON`: Wake-word-free direct execution for driving or hands-busy cockpit use.
  - `PUSH_TO_TALK`: Single-shot capture via in-app button, Android Quick Settings Tile (`QuickVoiceTileService`), or Digital Assistant launch intent (`ACTION_ASSIST` / `ACTION_VOICE_COMMAND`).
- **Background Survival**: Runs inside a `microphone`-type Android `ForegroundService` (`VoiceStandbyService`) with persistent ongoing notification and stop action.
- **AC**: Tapping the orb starts continuous background listening with haptic + optional TTS feedback; Quick Settings Tile triggers single-shot listening from anywhere.

### F2. Dual Audio Standby Architecture (Local Native vs. Zero-Interrupt)
- **Mode A — Free Local Native Engine (Default, No API Key Required)**:
  - Uses Android's built-in `Google SpeechRecognizer` locked to `zh-TW` (highest accuracy for Taiwanese Mandarin short commands, zero cost).
  - **Media Auto-Yield Protection**: Because `Google SpeechRecognizer` forcibly grabs Android `AudioFocus` (pausing background YouTube/Spotify), the service checks `AudioManager.isMusicActive` before each cycle when `autoYieldDuringMediaPlayback = true`:
    - While Voice Shortcuts' own TTS is speaking (`AssistantRuntimeBus.isTtsSpeaking()`), pauses briefly (700ms) without falsely reporting background media playback.
    - While external media plays, pauses recognizer cycling, updates engine label to `系統語音引擎（影音播放中 · 已自動避讓）`, and shows `偵測到背景影音播放中，已自動避讓不打斷（請改點「單次收音」或下拉快速設定磚觸發）` *(wording refined to `zh-TW` in v2.5)*.
    - Within ~2.5s after media stops (and on `onReadyForSpeech`), immediately restores `本機語音待命中（可正常使用）— …` and normal engine label.
- **Mode B — Zero-Interrupt Cockpit Engine (Optional, Gemini API Key Configured)**:
  - Uses low-level `AudioRecord` (16kHz mono 16-bit PCM) + hardware `AcousticEchoCanceler` + `NoiseSuppressor` + pure-Kotlin `VoiceActivityBuffer` (VAD + 44-byte WAV encoder). Never requests Android `AudioFocus`, so background YouTube/Spotify playback never pauses.
  - **Context-Aware Output Routing (Added in v2.5, see [docs/v2.5-spec.md](v2.5-spec.md))**: Automatically stays continuously active for Bluetooth earbuds, wired/USB headsets, and car Bluetooth while auto-yielding when media plays through the phone's built-in speaker (preventing acoustic loopback and Gemini API quota burn), and mutes VAD frames during own TTS playback.
  - **Galaxy S24 Mic Priority (Locked)**: `AudioSource.VOICE_COMMUNICATION` MUST be attempted first (preserves Samsung hardware AGC/AEC for far-field speech), falling back to `VOICE_RECOGNITION` and `MIC`; default `vadSensitivityRms = 1100` (slider `400..2500`).
  - **Official Dedicated 2-Model Speech Failover**:
    - Primary: `gemini-transcribe-1` (Google official dedicated speech-to-text model).
    - Fallback: `gemini-3.5-transcribe` (Google official previous-generation dedicated speech model).
    - Invokes `onModelAttempt(activeModel, isFallback)` before each HTTP attempt so UI immediately displays `收到語音，正在使用 ${activeModel} 辨識（高負載將自動備援）` and switches live to the fallback model name if failover occurs.
    - Filters `thought: true` response parts, removes spaces between CJK characters and digits, normalizes Simplified → Traditional command terms (`导航` → `導航`, etc.), and treats `NONE` sentinel as ignored background noise.
- **AC**: Local mode never stays stuck on the media-yield banner after YouTube stops; zero-interrupt mode captures speech without pausing background YouTube and visibly reflects fallback model switches in the UI.

### F3. Dual-Core NLU, Multi-Command Chaining & Voice Macros
- **Local Deterministic NLU (`LocalIntentParser` + `ChineseNumberParser` + `AppAliasCatalog`)**:
  - Supports navigation (`導航到台北 101`, `附近美食`), timers (`設定 3 分鐘計時器`, `一個半小時`), alarms (`設明天早上七點半的鬧鐘`), media search (YouTube, YouTube Music, Spotify), phone dial, LINE/SMS drafts, camera, system settings, AI app launch, installed app discovery with Taiwanese aliases (`賴` → LINE, `哀居` → Instagram, `脆` → Threads, `熊貓` → foodpanda), and explicit web search *(unrecognized casual speech returns silent `NO_OP` since v2.4.2; see [docs/v2.4-spec.md](v2.4-spec.md))*.
- **Multi-Command Chaining (`CompoundCommandPlanner`)**:
  - Splits compound utterances or Voice Macros on conjunctions (`並`, `並且`, `然後`, `接著`, `順便`, `同時`, `+`, `and`, `then`).
  - Orders steps so background/fast actions (timers/alarms) execute first, media playback executes with a 2.8s launch buffer, and foreground-dominant navigation (Google Maps) launches last.
- **Voice Macros (`VoiceMacro`)**:
  - User-editable personal trigger phrases (e.g., `下班模式` → `導航去台北車站並開啟 YouTube Music 排行榜音樂`).
- **Gemini Text NLU Fallback (`GeminiIntentClient.resolveWithGemini`)**:
  - Triggered only for single utterances with local confidence `< 0.80` when a Gemini API key is configured.
  - Automatically routes transcribe-only models (`*transcribe*`) to `gemini-3.5-flash-lite` (fallback `gemini-4-hydrogen`) for JSON-mode text intent parsing, enforcing `Taiwan Traditional Chinese (zh-TW)` `spokenReply` *(updated in v2.5)*.
- **Localized Display Labels (`UiDisplayLabels`, added in v2.5)**:
  - Command Center and History tabs render localized `zh-TW` engine and action labels rather than raw enum/engine identifiers.
- **AC**: `導航去租屋並開啟 YouTube Music 排行榜音樂` launches YouTube Music first and Google Maps navigation last; macros expand deterministically in < 10ms.

### F4. 3-Second Anti-Mistake Safety Gate (`SafetyGatePolicy`)
- High-impact actions (`CALL_PHONE`, `SEND_MESSAGE`, or `CONFIRM_REQUIRED`) trigger a 3-second visual + spoken countdown when `safetyConfirmationEnabled = true`.
- Saying `取消` / `不要` / `停` / `cancel` or tapping Cancel aborts immediately; tapping Confirm executes right away.
- **AC**: Accidental background chatter cannot dial a phone number or fire a message without the 3-second abort window.

### F5. Material 3 Verified API Key Credential UX
- Pasting a Gemini API key (`AIza...` or `AQ....`) and tapping **"驗證並套用金鑰"** validates live against `GET /v1beta/models?pageSize=1` before saving.
- On success: stores encrypted via Android Keystore (`EncryptedSharedPreferences`), transitions smoothly via `AnimatedContent` into a read-only emerald verified card showing the masked key (`AQ.Ab8••••••••9012`), and shows a Material 3 `Snackbar` confirmation.
- Tapping the trailing `×` icon removes the key, restores the input form, switches back to the free local engine, and displays a cancellation `Snackbar`.
- **AC**: Invalid keys show inline error feedback without saving; valid keys lock into a non-editable card with one-tap removal.

### F6. In-App Auto-Updater *(Superseded in v2.5 — see [docs/v2.5-spec.md](v2.5-spec.md))*
- *Historical v1 behavior*: `MainActivity` checked GitHub Releases via API + 302 `/releases/latest` redirect fallback, rendered a home-screen update banner, and installed signed APKs via `FileProvider` + `REQUEST_INSTALL_PACKAGES`.
- **Current Behavior (v2.5+)**: Migrated to pure Google Play distribution using the official **Google Play In-App Updates API (`AppUpdateType.FLEXIBLE`)** with zero `REQUEST_INSTALL_PACKAGES` / APK `FileProvider`, and replaced the home-screen top banner with a **top-level centered Material 3 modal (`UpdatePromptDialog`)** backed by `AppUpdateStateTransitions`. See [docs/v2.5-spec.md](v2.5-spec.md) for current contracts and acceptance criteria.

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
| `AppUpdateInfo` / `AppUpdateStateTransitions` | `domain/update/` & `app/.../data/` | Update metadata and Google Play Flexible modal state transitions *(replaced legacy v1 `AppUpdateChecker` in v2.5)* |

---

## 5. Non-Functional Requirements

- **Latency**: Local NLU parsing < 10ms; dedicated cloud transcription (`gemini-transcribe-1` / `gemini-3.5-transcribe`) ~1s on healthy network.
- **Privacy & Security**: API keys stored exclusively in Android Keystore `EncryptedSharedPreferences`; zero telemetry; zero secrets in git history.
- **Quality Gates**: Android Detekt (`maxIssues = 0`), Android Lint (`abortOnError = true`), JUnit4 tests, and `apksigner` verification on Release CD.
