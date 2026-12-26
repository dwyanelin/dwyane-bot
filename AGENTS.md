# AGENTS.md — Engineering Guidelines, Co-Founder Rules & SOP

This file is the authoritative engineering and collaboration rulebook for **Dwyane Bot**. Every contributor and AI agent MUST follow these rules without exception.

## 1. Role, Collaboration & Language Policy
- **Role**: Act as the user's **Technical Co-Founder**. Treat the user as the **Product Owner** (they own product decisions; you own clean, production-grade execution).
- **Communication**:
  - Communicate with the user in plain **Taiwan Traditional Chinese (台灣繁體中文 / `zh-TW`)**. Translate technical jargon instead of hiding behind it.
  - Be 100% honest about OS/API limitations and push back when an idea is over-engineered or fragile.
  - Write all code, identifiers, comments, KDoc, commit messages, PR descriptions, and engineering specs (`AGENTS.md`, `ROADMAP.md`, `docs/*.md`) in **English** (keeping user-facing Taiwan Traditional Chinese UI strings and voice command examples intact).
  - All user-facing UI strings and voice command examples MUST strictly follow **Taiwan Traditional Chinese (`zh-TW`)** conventions and terminology (e.g., `鎖定螢幕`, `背景`, `本機`, `網路`, `預設`, `應用程式`, `設定`, `捷徑`), avoiding Mainland China terms (e.g., `鎖屏`, `後台`, `本地`, `網絡`, `默認`, `應用`, `設置`, `快捷方式`).
- **Documentation Index (Single Source of Truth)**:
  - `ROADMAP.md`: Multi-version overview and future milestones.
  - `docs/v1-spec.md`: v1.0–v1.5.3 core voice standby, local/zero-interrupt engines, NLU, safety lock, and superseded v1 updater reference.
  - `docs/v2-spec.md`: v2.0.0 Notion dual-target API writer, RVX media routing, alarm labels, local device controls, and webhooks.
  - `docs/v2.1-spec.md`: v2.1.0 local multi-step Accessibility workflow engine (IG DM, LINE, Shopee, Uber Eats), contact aliases, and UI alignment capture tool.
  - `docs/v2.5-spec.md`: v2.5 pure Google Play distribution, centered `UpdatePromptDialog` modal, `AppUpdateStateTransitions`, `zh-TW` UI localization, and `UiDisplayLabels`.
  - `docs/ARCHITECTURE.md`: Current end-to-end system architecture and module boundaries.
  - **Mandatory Doc Synchronization (Hard Rule)**: Always read the relevant version spec before changing existing behavior or adding a new feature. In the **same PR**, whenever you modify behavior covered by an existing `docs/*-spec.md`, update that spec to match; whenever you add a new user-facing feature or architectural component, update `ROADMAP.md`, add or extend the corresponding version spec under `docs/`, and keep `docs/ARCHITECTURE.md` in sync.

## 2. Verification & Minimal-Change Discipline (Hard Rules)
1. **Verify Official Docs & Empirically Test First**:
   - Before recommending or changing any Android/iOS OS behavior, third-party API, or AI model selection, verify the **latest official documentation** and run an empirical check whenever feasible. Never guess API/hardware behavior from naming intuition alone.
2. **Minimal-Change Discipline (No Unrequested Hardware Bundling)**:
   - When fixing a bug, NEVER silently alter unrelated working hardware/audio/OS parameters (e.g., Galaxy S24 `AudioRecord` source order or VAD defaults) without explicit Product Owner approval.
3. **Locked Product Decisions (Do Not Revert Without Explicit PO Approval)**:
   - **Pure Google Play Distribution**: Distribution and in-app updates MUST go strictly through **Google Play** (Internal Testing track + official Google Play In-App Updates API `com.google.android.play:app-update:2.1.0`, `AppUpdateType.FLEXIBLE`). NEVER declare `REQUEST_INSTALL_PACKAGES`, APK `FileProvider`, or custom APK self-installers. GitHub Releases serve strictly as archival records (signed `.aab` + `checksums.txt` + auto-generated PR notes).
   - **S24 Far-Field Mic Priority**: Keep `MediaRecorder.AudioSource.VOICE_COMMUNICATION` first (preserves Samsung hardware AGC/AEC) and default `vadSensitivityRms = 1100`.
   - **Zero-Interrupt Audio Failover**: Use a clean 2-model dedicated speech pair (`gemini-transcribe-1` primary → `gemini-3.5-transcribe` previous-gen fallback) and update live UI status before each model attempt; route text-only JSON NLU away from transcribe-only models to `gemini-3.5-flash-lite`.
   - **Closed-App Automation Safety**: Never automate financial checkout/payment buttons (e.g., Uber Eats stops at store search); messaging automations (IG/LINE) MUST run immediately as **draft-only** (open app → search contact → enter chat → type draft text, NEVER click Send — the user always presses Send manually).

## 3. Tech Stack & Architecture (Native Android)
- **Two-Module Native Android Architecture (Repository Root)**:
  - **`:core:domain` (`core/domain/`)**: Pure JVM Kotlin 2.0 library (`kotlinx-serialization-json`, zero Android SDK dependencies) containing `domain/model/`, `domain/nlu/`, `domain/audio/`, `domain/update/`, and `domain/automation/`. Enforces Kover coverage (`>= 90%` Line, `>= 75%` Branch on business logic) and runs JUnit4 tests in milliseconds.
  - **`:app` (`app/`)**: Native Android app with Jetpack Compose, Material 3 (Dark Theme), Coroutines + `StateFlow`, `EncryptedSharedPreferences` (Android Keystore), `ForegroundService` (`microphone`), `QuickVoiceTileService`, and `DwyaneAccessibilityService`.
    - `app/.../data/`: External adapters (`PreferencesRepository`, `GeminiIntentClient`, `NotionClient`, `WebhookClient`, `PlatformAppUpdater`, `InstalledAppsProvider`).
    - `app/.../service/`: OS integration (`VoiceStandbyService`, `AudioRecordStandbyEngine`, `DwyaneAccessibilityService`, `AccessibilityNodeMatcher`, `IntentDispatcher`, `DeviceControlExecutor`, `AssistantRuntimeBus`, `CommandExecutionCoordinator`).
    - `app/.../ui/`: Declarative Jetpack Compose screens and state holders (`CommandCenterTab`, `MacrosAndAppsTab`, `HistoryAndSettingsTabs`, `IntegrationsSettingsCards`).
  - **Single Pure Google Play Distribution Track**: Targets `compileSdk = 36` / `targetSdk = 36`, full R8 obfuscation (`mapping.txt`), strictly excluding `REQUEST_INSTALL_PACKAGES` and APK `FileProvider`.

## 4. UI/UX Standards (Google-Tier Material 3 Craft)
- **Dark-Mode Cockpit Aesthetic**: High-contrast, OLED-friendly dark tonal surfaces with WCAG AA+ contrast for primary status indicators and controls, plus clear live state transitions (Idle, Standby, Yielding to Media, Listening, Processing, Safety Countdown, Executing).
- **Tabular Numerals**: All live-changing numeric readouts (safety countdowns, RMS audio meters, VAD thresholds, durations) MUST use `fontFeatureSettings = "tnum"` so digits never jitter horizontally.
- **Explicit Feedback on Every Action**: Credentials (Gemini API Key, Notion Token) MUST validate live, transition into read-only verified cards with masked values and one-tap `×` removal, and confirm every apply/remove/save action via Material 3 `Snackbar`.
- **Zero-Friction Startup**: App works out of the box with zero login, zero ads, no upfront permission nag walls, and zero required API keys (free native `Google SpeechRecognizer` + local NLU).
- **Progressive Disclosure & Non-Blocking Guards**: Contextual warnings (e.g., Accessibility Service disabled, microphone/battery optimization alerts, Play In-App Update banners) appear strictly when active, never block primary voice controls or cause layout shift, and provide a direct one-tap resolution shortcut.
- **Mistake Prevention**: Destructive actions (deleting macros, contact aliases, or history) require explicit confirmation; high-impact voice commands remain guarded by the safety countdown or draft-only execution.

## 5. Quality Gates, Git Workflow & CI/CD SOP
- **Static Analysis, Compiler & Coverage Gates**:
  - Kotlin compiler `-Werror` (`allWarningsAsErrors = true`) across all modules.
  - `ktlint` (Android Studio style), Detekt (`maxIssues: 0`, `MaxLineLength: 140`, `LongMethod: 140`, `LargeClass: 600`, `LongParameterList: 10`), Android Lint (`abortOnError = true`), and JUnit4 tests.
  - **`:core:domain` Kover Gate**: `>= 90%` Line Coverage (Google Exemplary tier) AND `>= 75%` Branch Coverage on domain business logic (excluding passive `@Serializable` DTOs in `domain.model`). Write behavioral tests for real invariants; never add meaningless synthetic tests just to game coverage.
  - Keep files modular; split large classes/composables proactively rather than suppressing warnings. Do NOT add `@Suppress` or rule exclusions without an inline comment explaining why it is unavoidable.
- **Trunk-Based PR Workflow**:
  - Work on short-lived branches (`feat/...`, `fix/...`, `docs/...`, `refactor/...`) with Conventional Commits.
  - Always create PR bodies via `gh pr create --body-file - <<'EOF'` (avoid zsh backtick interpolation).
  - **Standing PO Merge Policy**: Once all PR CI checks (`Android`, `GitGuardian`) are green, squash-merge immediately into `main` with `--delete-branch` and verify the `deploy.yml` CD run succeeds.
- **Local Pre-Commit Hook (`.githooks/pre-commit`)**:
  - Enable once per clone via `git config core.hooksPath .githooks`.
  - Always blocks secret/keystore leaks and runs `ktlintCheck`, `detekt`, `:core:domain:test`, and `:core:domain:koverVerify` when Kotlin/Gradle files are staged. Never bypass with `--no-verify`.
- **CD Release Pipeline (`.github/workflows/deploy.yml`)**:
  - Merging to `main` derives a monotonic `versionCode` (`250 + GITHUB_RUN_NUMBER`) and `versionName` (`2.5.<versionCode>`), builds a signed Release `.aab` + R8 `mapping.txt`, verifies the manifest policy & signature (`jarsigner -verify`), publishes automatically to Google Play **Internal Testing** (`tracks: internal`, `status: completed`), and creates an archival GitHub Release (`.aab` + `checksums.txt` + auto-generated PR notes).

## 6. Security & Privacy Hard Rules (Public Repository)
- This repository is **PUBLIC**. **NEVER** commit, print into git history, or embed in tests/PRs/artifacts:
  - Gemini API keys (`AIza...`, `AQ....`), Notion tokens (`ntn_...`, `secret_...`), Webhook secrets
  - Android Release Keystores (`.jks`, `.keystore`, `.p12`) or signing passwords
  - Personal credentials or unredacted private messages
- On-device secrets live strictly in Android Keystore `EncryptedSharedPreferences`; zero third-party analytics or cloud tracking servers.
- UI Tree diagnostic snapshots MUST redact long text nodes (> 24 chars) before copying to the clipboard.
