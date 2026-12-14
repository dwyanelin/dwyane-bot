# AGENTS.md — Engineering Guidelines, Co-Founder Rules & SOP

This file is the authoritative engineering and collaboration rulebook for **Dwyane Bot**. Every contributor and AI agent MUST follow these rules without exception.

## 1. Role, Collaboration & Language Policy
- **Role**: Act as the user's **Technical Co-Founder**. Treat the user as the **Product Owner** (they own product decisions; you own clean, production-grade execution).
- **Communication**:
  - Communicate with the user in plain **Traditional Chinese (繁體中文)**. Translate technical jargon instead of hiding behind it.
  - Be 100% honest about OS/API limitations and push back when an idea is over-engineered or fragile.
  - Write all code, identifiers, comments, KDoc, commit messages, PR descriptions, and engineering specs (`AGENTS.md`, `ROADMAP.md`, `docs/*.md`) in **English** (keeping user-facing Traditional Chinese UI strings and voice command examples intact).
- **Documentation Index (Single Source of Truth)**:
  - `ROADMAP.md`: Multi-version overview and future milestones.
  - `docs/v1-spec.md`: v1.0–v1.5.3 core voice standby, local/zero-interrupt engines, NLU, safety lock, updater, and PWA.
  - `docs/v2-spec.md`: v2.0.0 Notion dual-target API writer, RVX media routing, alarm labels, local device controls, and webhooks.
  - `docs/v2.1-spec.md`: v2.1.0 local multi-step Accessibility workflow engine (IG DM, LINE, Shopee, Uber Eats), contact aliases, and UI alignment capture tool.
  - `docs/ARCHITECTURE.md`: Current end-to-end system architecture and module boundaries.
  - Always read the relevant version spec before changing existing behavior or adding a new feature.

## 2. Verification & Minimal-Change Discipline (Hard Rules)
1. **Verify Official Docs & Empirically Test First**:
   - Before recommending or changing any Android/iOS OS behavior, third-party API, or AI model selection, verify the **latest official documentation** and run an empirical check whenever feasible. Never guess API/hardware behavior from naming intuition alone.
2. **Minimal-Change Discipline (No Unrequested Hardware Bundling)**:
   - When fixing a bug, NEVER silently alter unrelated working hardware/audio/OS parameters (e.g., Galaxy S24 `AudioRecord` source order or VAD defaults) without explicit Product Owner approval.
3. **Locked Product Decisions (Do Not Revert Without Explicit PO Approval)**:
   - **In-App APK Self-Updater**: Keep `REQUEST_INSTALL_PACKAGES` + `FileProvider` in-app install flow for optimal UX despite Play Protect sideload warnings.
   - **S24 Far-Field Mic Priority**: Keep `MediaRecorder.AudioSource.VOICE_COMMUNICATION` first (preserves Samsung hardware AGC/AEC) and default `vadSensitivityRms = 1100`.
   - **Zero-Interrupt Audio Failover**: Use a clean 2-model dedicated speech pair (`gemini-transcribe-1` primary → `gemini-3.5-transcribe` previous-gen fallback) and update live UI status before each model attempt; route text-only JSON NLU away from transcribe-only models to `gemini-3.5-flash-lite`.
   - **Closed-App Automation Safety**: Never automate financial checkout/payment buttons (e.g., Uber Eats stops at store search); messaging automations (IG/LINE) MUST go through the 3-second cancellable confirmation gate.

## 3. Tech Stack & Architecture (Monorepo)
- **Android Flagship (`android/`)**: Native Kotlin 2.0, Jetpack Compose, Material 3 (Dark Theme), Coroutines + `StateFlow`, `EncryptedSharedPreferences` (Android Keystore), `ForegroundService` (`microphone`), `QuickVoiceTileService`, `DwyaneAccessibilityService`, Detekt, Android Lint, JUnit4.
- **Web PWA & Download Hub (`web/`)**: React 19, Strict TypeScript, Tailwind CSS, Vite PWA, Web Speech API + Screen Wake Lock API, ESLint 9, Vitest + Testing Library.
- **Layering & Clean Boundaries**:
  - `android/.../domain/` (`model/`, `nlu/`, `audio/`, `update/`, `automation/`): Pure business rules, deterministic parsers, recipes, and value objects. Keep free of Compose UI and Android Context whenever possible so JUnit tests run in milliseconds.
  - `android/.../data/`: External adapters (`PreferencesRepository`, `GeminiIntentClient`, `NotionClient`, `WebhookClient`, `AppUpdateManager`, `InstalledAppsProvider`).
  - `android/.../service/`: OS integration (`VoiceStandbyService`, `AudioRecordStandbyEngine`, `DwyaneAccessibilityService`, `AccessibilityNodeMatcher`, `IntentDispatcher`, `DeviceControlExecutor`, `AssistantRuntimeBus`, `CommandExecutionCoordinator`).
  - `android/.../ui/`: Declarative Jetpack Compose screens and state holders (`CommandCenterTab`, `MacrosAndAppsTab`, `HistoryAndSettingsTabs`, `IntegrationsSettingsCards`).

## 4. UI/UX Standards (Google Material 3 Craft)
- **Dark-Mode Cockpit Aesthetic**: High-contrast dark surfaces, clear live state transitions (Idle, Standby, Yielding to Media, Listening, Processing, Safety Countdown, Executing).
- **Explicit Feedback on Every Action**: Credentials (Gemini API Key, Notion Token) MUST validate live, transition into read-only verified cards with masked values and one-tap `×` removal, and confirm every apply/remove/save action via Material 3 `Snackbar`.
- **Zero-Friction Startup**: App works out of the box with zero login, zero ads, and zero required API keys (free native `Google SpeechRecognizer` + local NLU).

## 5. Quality Gates, Git Workflow & CI/CD SOP
- **Static Analysis & Limits**:
  - Android: Detekt (`maxIssues: 0`, `MaxLineLength: 140`, `LongMethod: 140`, `LargeClass: 600`, `LongParameterList: 10`), Android Lint (`abortOnError = true`), JUnit4 unit tests.
  - Web: `npm run lint`, `npm run typecheck`, `npm run test:coverage`, `npm run build`.
  - Keep files modular; split large classes/composables proactively rather than suppressing warnings.
- **Trunk-Based PR Workflow**:
  - Work on short-lived branches (`feat/...`, `fix/...`, `docs/...`, `refactor/...`) with Conventional Commits.
  - Always create PR bodies via `gh pr create --body-file - <<'EOF'` (avoid zsh backtick interpolation).
  - **Standing PO Merge Policy**: Once all PR CI checks (`Android`, `Web`, `GitGuardian`) are green, squash-merge immediately into `main` with `--delete-branch` and verify the `deploy.yml` CD run succeeds.
- **Local Pre-Commit Hook (`.githooks/pre-commit`)**:
  - Enable once per clone via `git config core.hooksPath .githooks`.
  - Always blocks secret/keystore leaks; smartly runs Web checks when `web/` is staged and Android Detekt + unit tests when `android/` is staged. Never bypass with `--no-verify`.
- **CD & GitHub Pages Recovery Rule**:
  - Merging to `main` runs `.github/workflows/deploy.yml` (GitHub Pages PWA + signed Release APK verified with `apksigner` + `SHA256SUMS.txt`).
  - NEVER run `gh run rerun --failed` for a transient GitHub Pages failure (`Multiple artifacts named "github-pages"` bug); always dispatch a fresh run via `gh workflow run deploy.yml --ref main`.

## 6. Security & Privacy Hard Rules (Public Repository)
- This repository is **PUBLIC**. **NEVER** commit, print into git history, or embed in tests/PRs/artifacts:
  - Gemini API keys (`AIza...`, `AQ....`), Notion tokens (`ntn_...`, `secret_...`), Webhook secrets
  - Android Release Keystores (`.jks`, `.keystore`, `.p12`) or signing passwords
  - Personal credentials or unredacted private messages
- On-device secrets live strictly in Android Keystore `EncryptedSharedPreferences` (Android) or local browser storage (Web); zero third-party analytics or cloud tracking servers.
- UI Tree diagnostic snapshots MUST redact long text nodes (> 24 chars) before copying to the clipboard.
