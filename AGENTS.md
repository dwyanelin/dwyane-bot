# AGENTS.md — Engineering Guidelines, Co-Founder Rules & SOP

This file is the authoritative engineering and collaboration rulebook for **Voice Shortcuts (語音捷徑)** *(package `com.dwyanelin.voiceshortcuts`, repo `dwyanelin/voice-shortcuts`)*. Every contributor and AI agent MUST follow these rules without exception.

## 1. Role, Collaboration & Language Policy

- **Role**: Act as the user's **Technical Co-Founder**. Treat the user as the **Product Owner** (they own product decisions; you own clean, production-grade execution).
- **Communication**:
  - Communicate with the user in plain **Taiwan Traditional Chinese (台灣繁體中文 / `zh-TW`)**. Translate technical jargon instead of hiding behind it.
  - Be 100% honest about OS/API limitations and push back when an idea is over-engineered or fragile.
  - Write all code, identifiers, comments, KDoc, commit messages, PR descriptions, and engineering documentation (`AGENTS.md`, `README.md`, `ROADMAP.md`, `docs/*.md`) in **English** (keeping user-facing Taiwan Traditional Chinese UI strings and voice command examples intact).
  - All user-facing UI strings and voice command examples MUST strictly follow **Taiwan Traditional Chinese (`zh-TW`)** conventions and terminology (e.g., `鎖定螢幕`, `背景`, `本機`, `網路`, `預設`, `應用程式`, `設定`, `捷徑`), avoiding Mainland China terms (e.g., `鎖屏`, `後台`, `本地`, `網絡`, `默認`, `應用`, `設置`, `快捷方式`).
- **Documentation (Four-Layer Single Source of Truth)**:
  - Before designing or implementing any change, consult `ROADMAP.md` and the version specs under `docs/v*-spec.md` (`v1-spec.md`, `v2-spec.md`, `v2.1-spec.md`, `v2.3-spec.md`, `v2.4-spec.md`, `v2.5-spec.md`, `v2.6-spec.md`); where versions overlap, **the latest effective spec** is the source of truth for behavior, domain rules, and acceptance criteria.
  - Keep documentation synchronized conditionally based on change scope (pure bug fixes and internal refactors that preserve specified behavior require no doc edits; never duplicate truth across layers):
    - **Specs (`docs/v*-spec.md`)**: Update the latest effective spec whenever user-visible behavior, domain rules, or acceptance criteria change; create a new `docs/vX.Y-spec.md` for a new version milestone.
    - **Roadmap (`ROADMAP.md`)**: Update when adding or adjusting version milestones (`Completed` / `In Progress` / `Planned`), or when completing major capabilities.
    - **Architecture (`AGENTS.md` Section 3)**: Update when changing module structure, execution tiers, dependency boundaries, or core ports/adapters (single source of truth; no separate `docs/ARCHITECTURE.md`).
    - **Overview (`README.md`)**: Update when changing local build prerequisites, common commands, or high-level product highlights.

## 2. Verification & Minimal-Change Discipline (Hard Rules)

1. **Verify Official Docs & Empirically Test First**:
   - Before recommending or changing any Android/iOS OS behavior, third-party API, or AI model selection, verify the **latest official documentation** and run an empirical check whenever feasible. Never guess API/hardware behavior from naming intuition alone.
2. **Minimal-Change Discipline (No Unrequested Hardware Bundling)**:
   - When fixing a bug, NEVER silently alter unrelated working hardware/audio/OS parameters (e.g., Galaxy S24 `AudioRecord` source order or VAD defaults) without explicit Product Owner approval.
3. **Locked Product Decisions (Do Not Revert Without Explicit PO Approval)**:
   - **Pure Google Play Distribution**: Distribution and in-app updates MUST go strictly through **Google Play** (Internal Testing track + official Google Play In-App Updates API `com.google.android.play:app-update:2.1.0`, `AppUpdateType.FLEXIBLE`). NEVER declare `REQUEST_INSTALL_PACKAGES`, APK `FileProvider`, or custom APK self-installers. GitHub Releases serve strictly as archival records (signed `.aab` + `checksums.txt` + auto-generated PR notes).
   - **S24 Far-Field Mic Priority**: Keep `MediaRecorder.AudioSource.VOICE_COMMUNICATION` first (preserves Samsung hardware AGC/AEC) and calibrated quiet-room VAD base floor `DEFAULT_BASE_THRESHOLD_RMS = 1100` (with automatic ambient noise-floor adaptation in `VoiceActivityBuffer`, zero manual RMS slider in Settings).
   - **Zero-Interrupt Audio Failover**: Use a clean 2-model mutual failover pair (`gemini-transcribe-1` ↔ `gemini-helium`), display human-readable model names (`Gemini Transcribe 1`, `Gemini Helium`) consistently across all UI surfaces, and update live UI status before each model attempt; Gemini API keys are used strictly for audio transcription (no cloud text-NLU intent guessing — all command parsing runs deterministically via local `:core:domain` rules and unrecognized speech stays silent `NO_OP`).
   - **Closed-App Automation Safety**: Never automate financial checkout/payment buttons (e.g., Uber Eats stops at store search); messaging automations (IG/LINE) MUST run immediately as **draft-only** (open app → search contact → enter chat → type draft text, NEVER click Send — the user always presses Send manually).

## 3. Tech Stack & Architecture (Native Android)

- **Platform & Tooling**: Native Android (`minSdk = 28`, `compileSdk = 37`, `targetSdk = 37`; Kotlin `2.0.21`, AGP `8.13.2`, Jetpack Compose, Material 3 Adaptive Light & Dark Theme + optional Material You Dynamic Color, Coroutines + `StateFlow`, `EncryptedSharedPreferences` / Android Keystore, Google Play In-App Updates `2.1.0`, Kover, `ktlint`, Detekt, Android Lint, JUnit4).
- **Two-Module Architecture (Repository Root)**:
  ```text
  :app          -> Entry point, Compose UI, Android Services & External Adapters
    ├── data/   -> PreferencesRepository, GeminiIntentClient, NotionClient, WebhookClient, PlatformAppUpdater, AppUpdateStateTransitions, InstalledAppsProvider
    ├── service/-> VoiceStandbyService, QuickVoiceTileService, AudioRecordStandbyEngine, MediaAudioRouteMonitor, AndroidTranscriptNormalizer, UiAutomationAccessibilityService, AccessibilityNodeMatcher, PlaybackSpeedNodeHelper, IntentDispatcher, DeviceControlExecutor, AssistantRuntimeBus, CommandExecutionCoordinator
    └── ui/     -> CommandCenterTab, CommandCenterUiState, GoldenFluidVoiceOrb, MacrosAndAppsTab, HistoryAndSettingsTabs, SettingsUiState, IntegrationsSettingsCards, UpdatePromptDialog, UiDisplayLabels, theme/
  :core:domain  -> Pure JVM Kotlin library (ZERO android.* dependencies; >= 90% Line / >= 75% Branch Kover gate)
    └── domain/ -> model/, nlu/ (TranscriptNormalizer, LocalIntentParser, ExtendedIntentMatchers, PlaybackSpeedIntentParser, CompoundCommandPlanner, WakeWordDetector, ChineseNumberParser, AppAliasCatalog, SafetyGatePolicy), audio/ (VoiceActivityBuffer, VoiceLevelNormalizer, ZeroInterruptRoutingPolicy), update/ (AppUpdateInfo), automation/ (UiWorkflowModels, AppWorkflowRecipes)
  ```
- **Execution Pipeline & Hard Boundaries**:
  1. **Audio → Normalize → Wake → NLU → Dispatch**: Audio capture (`Google SpeechRecognizer` with media auto-yield, or zero-interrupt `AudioRecord` + VAD governed by `MediaAudioRouteMonitor` + `ZeroInterruptRoutingPolicy` → `gemini-transcribe-1` ↔ `gemini-helium`) → systemic `AndroidTranscriptNormalizer` / `TranscriptNormalizer` (Android 10+ native ICU `Hans-Hant` + Taiwan `zh-TW` orthographic fixes + API 28 pure-JVM fallback) → `WakeWordDetector` → deterministic local `CompoundCommandPlanner` + `LocalIntentParser` / `ExtendedIntentMatchers` / `PlaybackSpeedIntentParser` (unrecognized speech strictly stays silent `NO_OP`, zero cloud NLU hallucination) → `SafetyGatePolicy` (3s cancellable countdown for calls/high-impact intents) → `CommandExecutionCoordinator` dispatching across 4 tiers: (T1) Native OS Intents & Device Controls, (T2) Official Cloud REST APIs (Notion `2026-03-11` top-prepended Page / Database, Webhooks), (T3) Media & App Deep-Link Routing (RVX/YouTube/Spotify/Shopee/Uber Eats/`ig.me`), (T4) On-Device Multi-Step Accessibility Engine (28s TTL, state-aware recovery, draft-only IG/LINE, redacted > 24-char UI snapshots).
  2. **Pure `:core:domain`**: Zero `android.*` / `androidx.*` imports; deterministic JUnit4 tests run in milliseconds.
  3. **State & Execution Separation**: `AssistantRuntimeBus` owns reactive `StateFlow` UI state; `CommandExecutionCoordinator` owns workflow construction and async cloud/local dispatch.
  4. **Single Pure Google Play Track**: Full R8 obfuscation (`mapping.txt`), strictly excluding `REQUEST_INSTALL_PACKAGES` and APK `FileProvider` (verified in CI/CD).

## 4. UI/UX Standards (Google-Tier Material 3 Craft)

- **Adaptive Material 3 Cockpit Aesthetic**: High-contrast Google Material 3 Light & Dark tonal surfaces (defaulting to Follow System, with optional Android 12+ Material You Dynamic Color) with WCAG AA+ contrast for all semantic status indicators and controls, plus clear live state transitions (Idle, Standby, Yielding to Media, Listening, Processing, Safety Countdown, Executing).
- **Tabular Numerals**: All live-changing numeric readouts (safety countdowns, RMS audio meters, VAD thresholds, durations) MUST use `fontFeatureSettings = "tnum"` so digits never jitter horizontally.
- **Explicit Feedback on Every Action**: Credentials (Gemini API Key, Notion Token) MUST validate live, transition into read-only verified cards with masked values and one-tap `×` removal, and confirm every apply/remove/save action via Material 3 `Snackbar`.
- **Zero-Friction Startup**: App works out of the box with zero login, zero ads, no upfront permission nag walls, and zero required API keys (free native `Google SpeechRecognizer` + local NLU).
- **Progressive Disclosure & Non-Blocking Guards**: Contextual warnings (e.g., Accessibility Service disabled, microphone/battery optimization alerts) and centered top-level update modals (`UpdatePromptDialog`) appear strictly when active, never cause Command Center layout shift, and provide direct one-tap resolution shortcuts.
- **Mistake Prevention**: Destructive actions (deleting macros, contact aliases, or history) require explicit confirmation; high-impact voice commands remain guarded by the safety countdown or draft-only execution.

## 5. Quality Gates, Git Workflow & CI/CD SOP

- **Static Analysis, Compiler & Coverage Gates**:
  - Kotlin compiler `-Werror` (`allWarningsAsErrors = true`) across all modules.
  - `ktlint` (Android Studio style), Detekt (`maxIssues: 0`, `MaxLineLength: 140`, `LongMethod: 140`, `LargeClass: 600`, `LongParameterList: 10`), Android Lint (`abortOnError = true`), and JUnit4 tests.
  - **`:core:domain` Kover Gate**: `>= 90%` Line Coverage (Google Exemplary tier) AND `>= 75%` Branch Coverage on domain business logic (excluding passive `@Serializable` DTOs in `domain.model`). Write behavioral tests for real invariants; never add meaningless synthetic tests just to game coverage.
  - Keep files modular; split large classes/composables proactively rather than suppressing warnings. Do NOT add `@Suppress` or rule exclusions without an inline comment explaining why it is unavoidable.
- **Trunk-Based PR Workflow & Branch Protection**:
  - `main` is protected by the active **`Protect main` GitHub Ruleset** (targets `~DEFAULT_BRANCH` with zero bypass actors; blocks branch deletion and non-fast-forward force-pushes; requires Pull Requests and the passing `Android Quality Gate (ktlint, Detekt, Kover, Lint, Release AAB)` check).
  - Work on short-lived branches (`feat/...`, `fix/...`, `docs/...`, `refactor/...`) with Conventional Commits, and create PR bodies via `gh pr create --body-file - <<'EOF'` (avoid zsh backtick interpolation).
  - **Standing PO Merge Policy**: Once all PR CI checks (`Android Quality Gate`, `GitGuardian`) are green, squash-merge immediately into `main` with `--delete-branch` and verify `deploy.yml` succeeds when triggered.
- **Local Pre-Commit Hook (`.githooks/pre-commit`)**:
  - Enable once per clone via `git config core.hooksPath .githooks`.
  - Always blocks secret/keystore leaks and runs `ktlintCheck`, `detekt`, `:core:domain:test`, and `:core:domain:koverVerify` when Kotlin/Gradle files are staged. Never bypass with `--no-verify`.
- **CD Release Pipeline (`.github/workflows/deploy.yml`)**:
  - Triggered on `main` pushes (excluding pure docs/hook edits via `paths-ignore: ['**/*.md', '.githooks/**']`) and `workflow_dispatch`.
  - Derives a monotonic `versionCode` (`250 + GITHUB_RUN_NUMBER`) and `versionName` (`2.6.<versionCode>`), builds a signed Release `.aab` + R8 `mapping.txt`, verifies the manifest policy & signature (`jarsigner -verify`), publishes automatically to Google Play **Internal Testing** (`tracks: internal`, `status: completed`), and creates an archival GitHub Release (`.aab` + `checksums.txt` + auto-generated PR notes).

## 6. Security & Privacy Hard Rules (Public Repository)

- This repository is **PUBLIC**. **NEVER** commit, print into git history, or embed in tests/PRs/artifacts:
  - Gemini API keys (`AIza...`, `AQ....`), Notion tokens (`ntn_...`, `secret_...`), Webhook secrets
  - Android Release Keystores (`.jks`, `.keystore`, `.p12`) or signing passwords
  - Personal credentials, billing account IDs, or unredacted private messages
- On-device secrets live strictly in Android Keystore `EncryptedSharedPreferences`; zero third-party analytics or cloud tracking servers.
- UI Tree diagnostic snapshots MUST redact long text nodes (> 24 chars) before copying to the clipboard.
