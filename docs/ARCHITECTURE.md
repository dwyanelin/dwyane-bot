# Architecture Overview

Dwyane Bot is architected as a clean, modular monorepo delivering both a **Native Android Flagship Application (`android/`)** and an **Installable Progressive Web App & Download Hub (`web/`)**.

```mermaid
flowchart TD
    User(["User Voice Command\n'嘿 Dwyane, 導航去台北101'"]) --> Wake["Wake-Word & Standby Engine\n(ForegroundService / Web Speech + WakeLock)"]
    Wake --> Macro{"Custom Voice Macro\nExact/Fuzzy Match?"}
    Macro -- Yes --> Safety
    Macro -- No --> NLU["Zero-Latency Local NLU Parser\n(zh-TW & en Deterministic Rules)"]
    NLU --> Confident{"High Confidence\nor Offline?"}
    Confident -- Yes --> Safety
    Confident -- "Low Confidence +\nGemini Key Present" --> Gemini["Gemini 2.5 Flash Structured Output\n(JSON Schema Intent Resolver)"]
    Gemini --> Safety{"Safety Gate Policy\n(Call / Send Message?)"}
    Safety -- "Safe Action" --> Dispatch["3-Tier Task Dispatcher"]
    Safety -- "High-Impact Action" --> Countdown["3s Cancellable Voice/Touch Gate"]
    Countdown --> Dispatch
    Dispatch --> Tier1["Tier 1: Deep-Link & System Intent\n(Maps Nav, Alarm/Timer, YouTube/Spotify Search)"]
    Dispatch --> Tier2["Tier 2: Installed App Catalog\n(PackageManager + Mandarin Alias Graph)"]
    Dispatch --> Tier3["Tier 3: Accessibility UI Automation\n(Optional Search/Input Field Autofill)"]
```

## Directory Structure

- `android/` — Native Android app (Kotlin 2.0, Jetpack Compose, Material 3, Foreground Microphone Standby Service, Quick Settings Tile, Lock-screen Assistant Activity, Accessibility Automation Service, Detekt, JUnit4).
- `web/` — Progressive Web App & Download Portal (React 19, Strict TypeScript, Tailwind CSS, Vite PWA, Web Speech + Screen Wake Lock API, Vitest test suite).
- `docs/` — Technical Co-Founder Playbook (`COFOUNDER_PLAYBOOK.md`) and Architecture guides.
- `.github/workflows/` — Continuous Integration (`ci.yml`) and Continuous Deployment + Signed APK Release (`deploy.yml`).
