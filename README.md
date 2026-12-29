# Voice Shortcuts (語音捷徑) (`v2.6`)

[![CI Quality Gate](https://github.com/dwyanelin/voice-shortcuts/actions/workflows/ci.yml/badge.svg)](https://github.com/dwyanelin/voice-shortcuts/actions/workflows/ci.yml)
[![CD Release](https://github.com/dwyanelin/voice-shortcuts/actions/workflows/deploy.yml/badge.svg)](https://github.com/dwyanelin/voice-shortcuts/actions/workflows/deploy.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-4285F4.svg)](./LICENSE)

**Voice Shortcuts (語音捷徑)** *(package `com.dwyanelin.voiceshortcuts`)* is a zero-login, local-first Native Android voice command cockpit for Taiwan Mandarin (`zh-TW`) that dispatches system actions, background Notion writes, RVX/YouTube media playback, device controls, Smart Home Webhooks, and on-device multi-step Accessibility workflows in under a second.

---

## `v2.6` Highlights

- **Dual-Engine Voice Standby**: Works out of the box with Android's free built-in `Google SpeechRecognizer` (with media auto-yield), or upgrades with a personal Gemini API key to a Zero-Interrupt `AudioRecord` + VAD cockpit engine (`gemini-transcribe-1` → `gemini-3.5-transcribe` failover) with context-aware automatic earbud continuity and built-in speaker auto-yield. Unrecognized ambient speech stays silent (`NO_OP`).
- **Background Notion `2026-03-11` Writer**: Auto-detects Notion Pages vs. Databases from a pasted share URL, prepending unchecked To-Do checkboxes or Idea bullets to the top of Pages (`position.type = "start"`) or inserting Database rows in ~0.5s without leaving the foreground app.
- **Unified Media Deep-Links, Device Controls & Webhooks**: Auto-detects installed RVX, RVX Music, ReVanced, YouTube, YouTube Music, and Spotify packages for one-step search-and-play routing, alongside labeled alarms, native flashlight/volume/DND controls, and generic HTTP Webhook shortcuts (Home Assistant, IFTTT, Make, n8n).
- **Deep-Link-First & On-Device Accessibility Automation**: Pairs official deep links (`ig.me/m/`, `shopee.tw/search`, `ubereats.com/search`) with a 100% local Accessibility workflow engine featuring state-aware `GLOBAL_ACTION_BACK` recovery, immediate **draft-only** Instagram DM & LINE messaging (never auto-clicks Send), Shopee top-sales structural DRE sorting, Uber Eats store search (zero checkout automation), and a 5-second privacy-redacted UI snapshot tool.
- **Pure Google Play & Adaptive Material 3 Craft**: Adaptive Light & Dark Google Material 3 UI (`Follow System` default, optional Android 12+ Material You Dynamic Color, light-mode tuned frameless Golden Fluid Voice Orb) with strict Taiwan Traditional Chinese (`zh-TW`) terminology, top-level centered Google Play Flexible In-App Update modals (`UpdatePromptDialog`), and zero `REQUEST_INSTALL_PACKAGES` or custom APK installers.

---

## Architecture Summary & Documentation Index

Voice Shortcuts (語音捷徑) uses a strict two-module Native Android layout at the repository root:
- **`:app`**: Jetpack Compose Material 3 UI, foreground voice & Accessibility services, and external adapters (Gemini, Notion, Webhooks, Google Play In-App Updates).
- **`:core:domain`**: Pure JVM Kotlin library with **zero** `android.*` dependencies (models, Traditional Chinese NLU, compound command planner, VAD & audio routing policy, Accessibility workflow recipes), enforced by a Kover gate (`>= 90%` Line / `>= 75%` Branch coverage).

### Canonical Documentation (Four-Layer Single Source of Truth)
- **[AGENTS.md](./AGENTS.md)** — Engineering rules, canonical module tree & execution boundaries, quality gates, and security SOP.
- **[ROADMAP.md](./ROADMAP.md)** — Milestone progression (`v1` → `v2.6`) and planned backlog.
- **Version Specifications**:
  - **[docs/v1-spec.md](./docs/v1-spec.md)** — Voice command cockpit, dual standby engines, local NLU, chaining, and safety gate.
  - **[docs/v2-spec.md](./docs/v2-spec.md)** — Custom alarm labels, adaptive Notion API writer, RVX routing, device controls, and Webhooks.
  - **[docs/v2.1-spec.md](./docs/v2.1-spec.md)** — On-device multi-step Accessibility workflow engine, contact aliases, and redacted UI snapshots.
  - **[docs/v2.3-spec.md](./docs/v2.3-spec.md)** — Deep-link-first routing, Shopee DRE structural sort, `GLOBAL_ACTION_BACK` recovery, and draft-only IG/LINE.
  - **[docs/v2.4-spec.md](./docs/v2.4-spec.md)** — Unified YouTube/RVX media deep-links, Notion `2026-03-11` top-prepend, and silent `NO_OP`.
  - **[docs/v2.5-spec.md](./docs/v2.5-spec.md)** — Pure Google Play distribution, centered Flexible update modal, `zh-TW` localization, and context-aware audio routing.
  - **[docs/v2.6-spec.md](./docs/v2.6-spec.md)** — Adaptive Light & Dark Material 3 theme (`Follow System` / `Light` / `Dark`), optional Material You dynamic color, and light-mode tuned Golden Fluid Voice Orb.
- **Privacy Policy**: **[docs/privacy-policy.html](./docs/privacy-policy.html)** ([Live GitHub Pages](https://dwyanelin.github.io/voice-shortcuts/privacy-policy.html)).

---

## Local Setup & Commands

### Prerequisites
- **JDK 17** (Temurin 17 recommended)
- **Android SDK 36** (`minSdk = 28`, `compileSdk = 36`, `targetSdk = 36`)

### Enable the Local Pre-Commit Hook (Once per Clone)
```bash
git config core.hooksPath .githooks
```
Blocks accidental secret/keystore commits on every commit and automatically runs `ktlintCheck`, `detekt`, `:core:domain:test`, and `:core:domain:koverVerify` whenever Kotlin or Gradle files are staged.

### Common Verification & Build Commands
```bash
# Fast domain & static-analysis check (matches .githooks/pre-commit)
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify

# Full PR CI quality gate (unit tests, Kover, Android Lint, R8 Release AAB)
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify :app:testDebugUnitTest :app:lintDebug :app:bundleRelease --console=plain -q
```

---

## Privacy & Deployment

- **Privacy-by-Design**: Zero user accounts, zero ads, and zero developer backend or telemetry servers. Optional user-supplied credentials (Gemini API Key, Notion Token, Webhook secrets) are encrypted at rest on-device via Android Keystore (`EncryptedSharedPreferences`), and Accessibility workflows execute 100% locally.
- **CI/CD & Google Play Distribution**: Pull requests targeting `main` (protected by the `Protect main` GitHub Ruleset) must pass `.github/workflows/ci.yml` (`ktlint`, Detekt, Kover, unit tests, Android Lint, R8 Release `.aab`, Play manifest policy check, and GitGuardian). Code/config merges to `main` trigger `.github/workflows/deploy.yml` (pure `**/*.md` and `.githooks/**` pushes are ignored) to publish a signed Release `.aab` + R8 `mapping.txt` to **Google Play Internal Testing** and archive the build under **GitHub Releases**.
