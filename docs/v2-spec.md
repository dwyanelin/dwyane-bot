# v2.0.0 — Personal Workflows, Notion API, RVX Routing & Device Controls

> **Status**: Completed  
> **Releases**: `v2.0.0` (`versionCode = 200`, PR #8)  
> **Builds On**: [docs/v1-spec.md](v1-spec.md)  
> **Focus**: Personal productivity workflows & device integrations that mainstream assistants cannot easily replace out of the box (Notion official API, RVX media routing, custom alarm reminder labels, native device controls, and generic Smart Home Webhooks).

---

## 1. Vision & Strategic Rationale

Mainstream built-in assistants (Google Gemini, Samsung Routines) already cover generic phone actions well. **v2.0.0** differentiates Dwyane Bot by integrating directly with the Product Owner's **private data stores, custom third-party media apps, and extensible home automation hooks** with zero friction and sub-second execution.

---

## 2. In-Scope Features & Acceptance Criteria

### F1. Custom Alarm Reminder Labels (`SET_ALARM`)
- **NLU Extraction**: `LocalIntentParser.parseAlarmIntent()` extracts trailing reminder descriptions after cues (`提醒我`, `叫我`, `備註`, `標籤是/為`) into `ParsedCommand.query`.
  - Example: `「定個下午5點的鬧鐘提醒我要去蝦皮店到店」` → `hour = 17`, `minute = 0`, `query = "要去蝦皮店到店"`, `spokenReply = "好的，已設定 17:00 的鬧鐘：要去蝦皮店到店"`.
- **Dispatch**: `IntentDispatcher.dispatchAlarm()` passes `command.query` (falling back to `"Dwyane 語音鬧鐘"`) into `AlarmClock.EXTRA_MESSAGE`.
- **AC**: Saying `「定個下午5點的鬧鐘提醒我要去蝦皮店到店」` creates a `17:00` system alarm labeled `要去蝦皮店到店`.

### F2. Notion Official REST API Dual-Target Auto-Adaptive Writer (`NOTION_WRITE`)
- **Authentication & Security (`NotionClient.kt` + `PreferencesRepository.kt`)**:
  - User creates a free Notion Internal Integration Token (`ntn_...`) and authorizes target pages/databases via Notion's `Connections` menu.
  - Settings (`NotionIntegrationCard`) validates tokens live via `GET https://api.notion.com/v1/users/me` (`Notion-Version: 2022-06-28`), encrypts them in Android Keystore, and displays a Material 3 verified read-only card with one-tap `×` removal.
- **Dual-Target URL Configuration**:
  - Stores two Notion share URLs (or raw UUIDs) in `AppSettings`: `notionTodoTarget` and `notionIdeaTarget` (if `notionIdeaTarget` is blank, falls back to `notionTodoTarget`).
  - `NotionClient.extractNotionId()` parses canonical 36-char UUIDs (`8-4-4-4-12`) from full Notion URLs (stripping `?v=...` / `?pvs=...` / `#...`) or raw 32-char hex IDs.
- **Auto-Adaptive Page vs. Database Write**:
  - Probes `GET /v1/databases/{id}` first:
    - **Database (HTTP 2xx)**: Inspects `properties` to dynamically locate the property whose `type == "title"` (works regardless of whether the user named the title column `Name`, `名稱`, `任務`, etc.), then calls `POST /v1/pages` to insert a new row.
    - **Page (otherwise)**: Calls `PATCH /v1/blocks/{id}/children` to write an unchecked `to_do` checkbox block (for To-Do commands) or a `bulleted_list_item` block (for Idea commands) *(upgraded in v2.4.1 to top-of-page prepend via `Notion-Version: 2026-03-11`; see [docs/v2.4-spec.md](v2.4-spec.md))*.
- **Voice Patterns (`ExtendedIntentMatchers.parseNotionIntent`)**:
  - To-Do bucket (`NOTION_TODO`): `「打開 Notion 記錄我等等要去藥局的 To-Do List」`, `「記待辦 去蝦皮取貨」`, `「在 Notion 新增待辦 ...」` *(parser accepts both `記錄` and `紀錄`; UI examples strictly use verb `記錄` and `資料庫` / `由新到舊排序` since v2.5)*.
  - Idea bucket (`NOTION_IDEA`): `「存靈感進 Notion 明天寫產品提案」`, `「記靈感 ...」`.
- **UX**: Executes asynchronously in ~0.5s in the background without leaving the active foreground app (e.g., Google Maps or YouTube), reporting success/error via TTS and command history.
- **AC**: Pasting either a Notion Page URL or a Notion Database URL works seamlessly without requiring the user to restructure their Notion workspace; voice commands strip boilerplate phrases cleanly (`打開notion紀錄我等等要去藥局的toDoList` → `我等等要去藥局`).

### F3. RVX / RVX Music Auto-Detection & User-Selectable Media Routing
- **Catalog & Auto-Detection (`AppAliasCatalog.kt`)**:
  - Registers `RVX (YouTube)` (`app.rvx.android.youtube`), `ReVanced YouTube` (`app.revanced.android.youtube`), `RVX Music` (`app.rvx.android.apps.youtube.music`), `ReVanced Music` (`app.revanced.android.apps.youtube.music`), and `Notion` (`notion.id`).
  - `detectInstalledVideoApps()` and `detectInstalledMusicApps()` scan installed device packages so Settings (`MediaDefaultsCard`) displays actual installed options as Material 3 `FilterChip`s.
- **Routing Priority (`ExtendedIntentMatchers.parseMediaIntent` + `IntentDispatcher`)**:
  1. Explicit voice override (`「用 RVX 播放周杰倫晴天」`, `「打開 RVX Music 播排行榜」`) routes directly to the matching installed RVX/ReVanced package.
  2. Generic commands (`「我想聽告五人的歌」`, `「播放...」`) route to `settings.defaultMusicPackage` or `settings.defaultVideoPackage`.
  3. `IntentDispatcher.dispatchMediaSearch()` supports direct `MEDIA_PLAY_FROM_SEARCH` and deep-link search across all YouTube/RVX/ReVanced/Spotify packages *(unified with single-step mini-player-safe Accessibility playback across the YouTube/RVX Music & Video families in [docs/v2.4-spec.md](v2.4-spec.md))*.
- **AC**: Selecting RVX / RVX Music in Settings causes generic media commands to launch RVX / RVX Music by default, while explicit voice commands can override at any time.

### F4. Native Local Device Controls (`DEVICE_CONTROL`) & Generic Smart Home Webhooks (`WEBHOOK`)
- **Direct Instant Native Controls (`DeviceControlExecutor.kt`)**:
  - Media volume up (`大聲一點` / `音量調高`), volume down (`小聲一點` / `音量調低`), mute (`靜音`), unmute (`解除靜音`), exact percentage (`音量調到 60%`) via `AudioManager`.
  - Back-camera flashlight on/off (`開手電筒` / `關手電筒`) via `CameraManager.setTorchMode`.
  - Do Not Disturb on/off (`開勿擾模式` / `關勿擾模式`) via `NotificationManager` (declares `ACCESS_NOTIFICATION_POLICY`; opens policy access settings if not yet granted).
- **OS-Restricted Android 10+ Toggles**:
  - Mobile hotspot (`開熱點`), Wi-Fi (`Wi-Fi 設定`), Bluetooth (`藍牙設定`), Airplane mode (`飛航模式`) open the exact Android system Settings Panel cleanly (respecting Android 10+ background toggle restrictions).
- **Generic Smart Home Webhook Connector (`WebhookClient.kt` + `WebhookShortcutsCard`)**:
  - Allows binding any spoken trigger phrase (e.g., `開客廳冷氣`) to a `Webhook 網址` (`POST`/`GET`) with optional Bearer token and custom JSON body (`{{command}}` placeholder), compatible with Home Assistant, IFTTT, Make, and n8n *(UI terminology unified as `Webhook 網址` and `Webhook 捷徑` in v2.5)*.
  - Includes one-tap live test button in Settings and background TTS confirmation on execution.
- **AC**: Flashlight and volume commands execute immediately; hotspot/airplane commands open the corresponding system panel; configured Webhook triggers fire over HTTP in the background and confirm via TTS.

---

## 3. Out of Scope (Deferred to v2.1.0+)

- Multi-step Accessibility automation inside closed apps (Instagram DM, LINE, Shopee sort, Uber Eats) — implemented in [docs/v2.1-spec.md](v2.1-spec.md).
- Brand-specific Smart Home OAuth integrations (Mi Home / Google Home SDK) — deferred until concrete user need beyond generic Webhooks.

---

## 4. Domain & Data Additions (`v2.0.0`)

| Component | Location | Responsibility |
| :--- | :--- | :--- |
| `CommandActionType` additions | `domain/model/VoiceModels.kt` | `NOTION_WRITE`, `DEVICE_CONTROL`, `WEBHOOK` |
| `WebhookShortcut` | `domain/model/VoiceModels.kt` | User-defined voice-triggered HTTP webhook definition |
| `ExtendedIntentMatchers` | `domain/nlu/ExtendedIntentMatchers.kt` | Modular matchers for Notion, Webhooks, Device Controls, and RVX Media |
| `NotionClient` | `data/NotionClient.kt` | UUID extraction, token validation, and auto-adaptive Page/Database writer |
| `WebhookClient` | `data/WebhookClient.kt` | Background HTTP webhook dispatcher |
| `DeviceControlExecutor` | `service/DeviceControlExecutor.kt` | Native Android volume/torch/DND executor and settings panel launcher |
| `IntegrationsSettingsCards` | `ui/IntegrationsSettingsCards.kt` | Material 3 Settings cards for Notion, Media Defaults, and Webhooks |
| `V2FeaturesTest` | `test/.../domain/V2FeaturesTest.kt` | Unit tests for alarm labels, Notion UUIDs/intents, RVX routing, device controls, and webhooks |

---

## 5. Non-Functional Requirements

- **Privacy**: Notion tokens stored encrypted in Android Keystore; zero third-party proxy servers (phone talks directly to `api.notion.com` and user-owned Webhook URLs).
- **Modularity**: Keep `LocalIntentParser` under Detekt `LargeClass` (600-line) limit by housing V2+ matchers in `ExtendedIntentMatchers`.
