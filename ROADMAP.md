# Roadmap

High-level version plan for **Voice Shortcuts (語音捷徑)** *(`com.dwyanelin.voiceshortcuts`)*. Every milestone uses a standardized status (`Completed`, `In Progress`, or `Planned`) aligned identically with its corresponding specification header under `docs/v*-spec.md`.

## v1 (v1.0.0 – v1.5.3) — Voice Command Cockpit & Dual-Engine Foundation (Completed)
- **Spec**: [docs/v1-spec.md](docs/v1-spec.md)
- **Focus**:
  - Zero-login, zero-ad, dark-mode Material 3 Native Android flagship app.
  - Continuous background voice standby (`ForegroundService`, Quick Settings Tile, Lock-Screen Assist) with Wake-Word and Always-On modes.
  - Zero-latency Traditional Chinese Local NLU + multi-command chaining (`CompoundCommandPlanner`) + 3-second safety lock + custom Voice Macros.
  - Dual audio standby architecture: free native `Google SpeechRecognizer` (with media playback auto-yield & TTS guard) + optional zero-interrupt `AudioRecord` / VAD engine (`gemini-transcribe-1` primary → `gemini-3.5-transcribe` fallback with live UI status, S24 `VOICE_COMMUNICATION` far-field tuning).
  - Material 3 verified API key credential card UX + in-app auto-updater *(GitHub Releases APK in v1; migrated to Google Play Flexible In-App Updates + centered modal in v2.5)* + full CI/CD signed release pipeline.

## v2.0.0 — Personal Workflows, Notion API, RVX Routing & Device Controls (Completed)
- **Spec**: [docs/v2-spec.md](docs/v2-spec.md)
- **Focus**:
  - Custom alarm reminder label extraction (`AlarmClock.EXTRA_MESSAGE`).
  - Official Notion REST API dual-target auto-adaptive background writer (To-Do & Ideas; auto-detects Page vs Database from pasted share URL).
  - RVX / RVX Music / ReVanced auto-detection + Settings default Video & Music app selector with voice override.
  - Native local device controls (volume/mute/%, flashlight, Do Not Disturb, hotspot/Wi-Fi/Bluetooth/airplane panels) + generic Smart Home Webhook shortcuts.

## v2.1.0 — Local Multi-Step Accessibility Automation Engine (Completed)
- **Spec**: [docs/v2.1-spec.md](docs/v2.1-spec.md)
- **Focus**:
  - 100% on-device multi-step Accessibility workflow state machine (zero cloud cost, private screens never leave the device).
  - Contact alias mapping table (`Stacy` → exact IG handle / LINE display name).
  - Deterministic multi-step recipes for Instagram DM, LINE messaging, Shopee search + monthly top-sales sort (`最熱銷`), and Uber Eats store search (no auto-checkout).
  - One-tap 5-second privacy-redacted UI tree snapshot tool for rapid selector alignment after third-party app UI updates.

## v2.2.0 — Google-Standard Architecture, Guardrails & Play Distribution Flavors (Completed)
- **Architecture**: [AGENTS.md (Section 3)](AGENTS.md#3-tech-stack--architecture-native-android)
- **Focus**:
  - Flattened pure Native Android project to repository root (retiring the legacy `android/` subfolder).
  - Extracted zero-Android-dependency pure JVM module `:core:domain` (models, NLU, VAD, SemVer updater, Accessibility recipes) for millisecond test runs and strict architectural boundaries.
  - Upgraded engineering guardrails: Kotlin `-Werror`, `ktlint` (Android style), `Detekt` (`maxIssues: 0`), Android Lint, and `:core:domain` Kover coverage gate (`>= 90%` Line, `>= 75%` Branch on business logic).
  - Introduced `github` and `play` product flavors (`distribution` dimension) as an interim step before consolidating to the single pure Google Play track in v2.5.

## v2.3.0 — Deep-Link-First Routing & State-Aware Accessibility Recovery (Completed)
- **Spec**: [docs/v2.3-spec.md](docs/v2.3-spec.md)
- **Focus**:
  - Upgraded closed-app routing to Deep-Link-First (`shopee.tw/search?sortBy=sales` paired with a 2-step structural DRE sort overlay workflow, `ubereats.com/search?q=`, `youtube.com/results?search_query=`, and `ig.me/m/{handle}` for mapped Instagram handles) so commands work reliably regardless of which screen the target app was previously on.
  - Upgraded `UiAutomationAccessibilityService` with state-aware ready-input shortcuts (overwrite open search bars directly) and bounded `GLOBAL_ACTION_BACK` auto-recovery (up to 3 safe back presses + single clean relaunch if exited) for LINE and unmapped IG flows.
  - Switched Instagram DM & LINE messaging to immediate `SafetyRiskLevel.SAFE` draft-only execution (never auto-clicks Send).

## v2.4 (v2.4.0 – v2.4.2) — Unified Media Deep-Links, Top-Prepended Notion & Silent NO_OP (Completed)
- **Spec**: [docs/v2.4-spec.md](docs/v2.4-spec.md)
- **Focus**:
  - Unified YouTube / RVX / ReVanced Music & Video deep-link playback flow with single-step mini-player-safe Accessibility triggers and simplified `觀看` / `我想看` / `播放` / `我想聽` voice routing.
  - Upgraded Notion Page writes (`Notion-Version: 2026-03-11`, `position.type = "start"`) to prepend To-Do and Idea blocks directly to the top of the page.
  - Changed unrecognized speech handling across both Local NLU and Gemini fallback to stay silent (`NO_OP`) instead of defaulting to unsolicited Google Web Search.

## v2.5 (v2.5.0+) — Pure Google Play Distribution, Centered Update Modal & `zh-TW` UI Craft (Completed)
- **Spec**: [docs/v2.5-spec.md](docs/v2.5-spec.md)
- **Focus**:
  - Consolidated to a single pure Google Play distribution track (`compileSdk / targetSdk = 36`, automatic monotonic `versionCode`, Google Play Flexible In-App Updates, bilingual privacy policy, Internal Testing CD + archival GitHub Releases, zero `REQUEST_INSTALL_PACKAGES` / APK `FileProvider`).
  - Replaced the home-screen top update banner with a top-level centered Material 3 `AlertDialog` modal (`UpdatePromptDialog` + `AppUpdateStateTransitions`) with dismissal persistence across silent resumes and live download-complete prompts.
  - Standardized all UI copy and AI spoken replies to strict Taiwan Traditional Chinese (`zh-TW`) conventions and added `UiDisplayLabels` to eliminate raw enum/engine identifiers from the UI.
  - Added context-aware automatic audio output routing (`ZeroInterruptRoutingPolicy` + `MediaAudioRouteMonitor`) so the Zero-Interrupt engine stays continuously active on Bluetooth/wired headsets and car audio while automatically yielding during phone built-in speaker playback (zero manual toggles, no API quota burn) and muting VAD during own TTS replies.
  - Added voice playback speed control (`PlaybackSpeedIntentParser` + `PlaybackSpeedNodeHelper`) for the YouTube / RVX Video and YouTube Music / RVX Music families with absolute & smart relative `±0.25x` commands, foreground-first + smart background wakeup routing, and dual-path Accessibility automation.
  - Removed Gemini cloud text-NLU fallback so command parsing is strictly 100% deterministic local NLU (3ms, zero hallucinated actions on ambient speech, Gemini API key dedicated solely to Zero-Interrupt audio transcription) and added systemic single-entry `zh-TW` transcript normalization (`AndroidTranscriptNormalizer` using Android 10+ native ICU `Hans-Hant` + `TranscriptNormalizer` Taiwan orthographic fixes).
  - Standardized user-facing app display name to `語音捷徑` (`Voice Shortcuts (語音捷徑)` in English docs & GitHub Releases), renamed bottom navigation tab 2 to `自訂捷徑`, updated default wake phrases to `嘿語音捷徑` / `呼叫語音捷徑`, removed legacy personal naming across classes/resources/prefs, and migrated `applicationId`, Kotlin package namespace, and GitHub repository to `com.dwyanelin.voiceshortcuts` / `dwyanelin/voice-shortcuts`.

## v2.6 (v2.6.0+) — Adaptive Light & Dark Material 3 Theme & Optional Dynamic Color (Completed)
- **Spec**: [docs/v2.6-spec.md](docs/v2.6-spec.md)
- **Focus**:
  - Added complete 36-role Google Material 3 (`GM3`) Light Color Scheme (`#FFFFFF` base + 5-step neutral/blue-tinted surface containers + Google Blue `#0B57D0` primary) alongside dual-mode WCAG AA+ semantic status and warm-gold brand tokens (`VoiceShortcutsBrandColors`).
  - Added a dedicated `外觀與主題` section in Settings (above `版本資訊與自動更新`) featuring a 3-way M3 `SingleChoiceSegmentedButtonRow` (`跟隨系統` default / `淺色` / `深色`) for instant non-disruptive switching and an optional Android 12+ Material You `動態色彩（跟隨桌布）` toggle (default off).
  - Tuned `GoldenFluidVoiceOrb` (AGSL shader + API 28–32 Canvas fallback) for frameless Light Mode contrast with richer honey-amber corona wisps and soft golden rim depth.
  - Added reactive edge-to-edge `SystemBarStyle.auto` icon adaptation in `MainActivity` and split launch themes (`values/themes.xml` + `values-night/themes.xml`) for zero cold-start flash.
  - Added individual command history deletion (left-swipe `SwipeToDismissBox` + `CustomAccessibilityAction` with zero trailing-icon clutter) with index-preserving Material 3 `Snackbar` Undo, and added direct external Chrome (`com.android.chrome`) token acquisition buttons on unapplied Gemini API Key (`aistudio.google.com/apikey`) and Notion Integration Token (`notion.so/profile/integrations`) cards.
  - Unified mode-aware copy across `VoiceStandbyService` foreground notifications (system standby, media auto-yield, and Zero-Interrupt states) and `CommandCenterTab` (`免喚醒詞模式（極速）`, `直接開口即可下達指令` / `說出「…」即可下達指令`), with live non-disruptive notification refresh on mode or wake-word changes.

## v2.7+ / v3 — Future Backlog (Planned)
- Real-device selector calibration patches for IG / LINE / Shopee / Uber Eats via captured UI snapshots (or remote JSON recipe updates without APK rebuild).
- Shareable Voice Macro & Webhook bundles for sharing with friends.
- Additional personal API connectors (e.g., Google Sheets expense logging, Google Calendar event creation, Home Assistant native entity discovery).
