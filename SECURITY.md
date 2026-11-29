# Security & Privacy Policy

Dwyane Bot follows **Google Privacy-by-Design** and **OWASP Mobile Top 10** security principles.

## Core Security Guarantees

1. **Zero Cloud Telemetry / Zero Middleman Server**
   - Voice transcripts, command history, installed app lists, and personal voice macros never leave your device.
   - If you optionally configure a Google Gemini API key, requests are sent directly from your device over TLS 1.3 (`https://generativelanguage.googleapis.com`) to Google's API.

2. **Hardware-Backed Secret Storage**
   - On Android, user-supplied API keys are encrypted at rest using Jetpack `EncryptedSharedPreferences` backed by the **Android Keystore** (`AES256_GCM`).
   - Release signing keys are stored exclusively in GitHub Actions Encrypted Secrets and never committed to source control.

3. **Safety Confirmation Gate (`SafetyPolicy`)**
   - High-impact intents (e.g., `CALL_PHONE`, `SEND_MESSAGE`, or multi-step Accessibility UI clicks that submit forms) require a 3-second cancellable confirmation window by default to prevent false-positive voice triggers from ambient audio.

4. **Strict Accessibility Scope**
   - `DwyaneAccessibilityService` is strictly opt-in, disabled by default, never logs screen contents, and only executes short-lived (< 8 seconds), user-initiated action tasks bound to the explicit target package.

## Reporting Vulnerabilities

Please open a GitHub Security Advisory on the repository if you discover any security issue.
