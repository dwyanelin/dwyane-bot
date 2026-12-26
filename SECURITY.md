# Security & Privacy Policy

Dwyane Bot follows **Google Privacy-by-Design** and **OWASP Mobile Top 10** security principles.

## Core Security Guarantees

1. **Zero Cloud Telemetry / Zero Middleman Server**
   - Voice transcripts, command history, installed app lists, and personal voice macros never leave your device.
   - If you optionally configure a Google Gemini API key, Notion Integration Token, or personal Webhook URL, requests are sent directly from your device over HTTPS to the target endpoint with zero intermediate server.

2. **Hardware-Backed Secret Storage**
   - On Android, user-supplied API keys are encrypted at rest using Jetpack `EncryptedSharedPreferences` backed by the **Android Keystore** (`AES256_GCM`).
   - Release signing keys are stored exclusively in GitHub Actions Encrypted Secrets and never committed to source control.

3. **Safety Confirmation Gate (`SafetyGatePolicy`) & Draft-Only Messaging**
   - High-impact voice intents (e.g., `CALL_PHONE`) require a 3-second cancellable confirmation window by default to prevent false-positive triggers from ambient audio.
   - Messaging automations (IG DM, LINE) run strictly in **draft-only** mode (typing the message draft without ever clicking Send), and financial checkout/payment buttons are never automated.

4. **Strict Accessibility Scope**
   - `DwyaneAccessibilityService` is strictly opt-in, disabled by default, never uploads screen contents, executes bounded user-initiated workflows (28s TTL for multi-step workflows; 8s for legacy single-step tasks) locked to the explicit target package, and redacts text longer than 24 characters in diagnostic UI snapshots.

## Reporting Vulnerabilities

Please open a GitHub Security Advisory on the repository if you discover any security issue.
