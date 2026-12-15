# Roadmap

High-level version plan for **Dwyane Bot**. Detailed behavioral contracts, domain rules, and acceptance criteria live in version-specific spec files under `docs/`.

## v1 (v1.0.0 – v1.5.3) — Voice Command Cockpit & Dual-Engine Foundation (Shipped)
- **Spec**: [docs/v1-spec.md](docs/v1-spec.md)
- **Focus**:
  - Zero-login, zero-ad, dark-mode Material 3 Native Android flagship app.
  - Continuous background voice standby (`ForegroundService`, Quick Settings Tile, Lock-Screen Assist) with Wake-Word and Always-On modes.
  - Zero-latency Traditional Chinese Local NLU + multi-command chaining (`CompoundCommandPlanner`) + 3-second safety lock + custom Voice Macros.
  - Dual audio standby architecture: free native `Google SpeechRecognizer` (with media playback auto-yield & TTS guard) + optional zero-interrupt `AudioRecord` / VAD engine (`gemini-transcribe-1` primary → `gemini-3.5-transcribe` fallback with live UI status, S24 `VOICE_COMMUNICATION` far-field tuning).
  - Material 3 verified API key credential card UX + in-app GitHub Releases one-tap APK auto-updater + full CI/CD signed release pipeline.

## v2.0.0 — Personal Workflows, Notion API, RVX Routing & Device Controls (Shipped)
- **Spec**: [docs/v2-spec.md](docs/v2-spec.md)
- **Focus**:
  - Custom alarm reminder label extraction (`AlarmClock.EXTRA_MESSAGE`).
  - Official Notion REST API dual-target auto-adaptive background writer (To-Do & Ideas; auto-detects Page vs Database from pasted share URL).
  - RVX / RVX Music / ReVanced auto-detection + Settings default Video & Music app selector with voice override.
  - Native local device controls (volume/mute/%, flashlight, Do Not Disturb, hotspot/Wi-Fi/Bluetooth/airplane panels) + generic Smart Home Webhook shortcuts.

## v2.1.0 — Local Multi-Step Accessibility Automation Engine (Shipped)
- **Spec**: [docs/v2.1-spec.md](docs/v2.1-spec.md)
- **Focus**:
  - 100% on-device multi-step Accessibility workflow state machine (zero cloud cost, private screens never leave the device).
  - Contact alias mapping table (`Stacy` → exact IG handle / LINE display name) + 3-second voice confirmation before auto-send.
  - Deterministic multi-step recipes for Instagram DM, LINE messaging, Shopee search + monthly top-sales sort (`最熱銷`), and Uber Eats store search (no auto-checkout).
  - One-tap 5-second privacy-redacted UI tree snapshot tool for rapid selector alignment after third-party app UI updates.

## v2.2.0 — Google-Standard Architecture, Guardrails & Play Distribution Flavors (Shipped)
- **Architecture**: [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)
- **Focus**:
  - Flattened pure Native Android project to repository root (retiring the legacy `android/` subfolder).
  - Extracted zero-Android-dependency pure JVM module `:core:domain` (models, NLU, VAD, SemVer updater, Accessibility recipes) for millisecond test runs and strict architectural boundaries.
  - Upgraded engineering guardrails: Kotlin `-Werror`, `ktlint` (Android style), `Detekt` (`maxIssues: 0`), Android Lint, and `:core:domain` Kover coverage gate (`>= 90%` Line, `>= 75%` Branch on business logic).
  - Introduced `github` and `play` product flavors (`distribution` dimension): `github` keeps in-app APK updates (`REQUEST_INSTALL_PACKAGES`), while `play` produces a policy-verified signed `.aab` without self-update permissions for Google Play Console.

## v2.3.0 — Deep-Link-First Routing & State-Aware Accessibility Recovery (Shipped)
- **Focus**:
  - Upgraded closed-app routing to Deep-Link-First (`shopee.tw/search?sortBy=sales`, `ubereats.com/search?q=`, `youtube.com/results?search_query=`, and `ig.me/m/{handle}` for mapped Instagram handles) so commands work reliably regardless of which screen the target app was previously on — and minimize Accessibility dependency.
  - Upgraded `DwyaneAccessibilityService` with state-aware ready-input shortcuts (overwrite open search bars directly) and bounded `GLOBAL_ACTION_BACK` auto-recovery (up to 3 safe back presses + clean relaunch if exited) for LINE, RVX Music, and unmapped IG flows.
  - Switched IG DM & LINE to immediate draft-only execution (never auto-clicks Send).

## Future Ideas (v2.4+ / v3 — Not Scheduled Yet)
- Real-device selector calibration patches for IG / LINE / Shopee / Uber Eats via captured UI snapshots (or remote JSON recipe updates without APK rebuild).
- Shareable Voice Macro & Webhook bundles for sharing with friends.
- Additional personal API connectors (e.g., Google Sheets expense logging, Google Calendar event creation, Home Assistant native entity discovery).
