# Dwyane Bot — 隨身語音指令行動座艙 (`v2.1.0`)

[![CI Quality Gate](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml)
[![CD Release & Pages](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-38bdf8.svg)](./LICENSE)

> **放下「拿起手機 ➔ 指紋解鎖 ➔ 找 App ➔ 點開操作」的繁瑣動作。**
> Dwyane Bot 隨時待命接收你的自然口語指令，整合系統原生直達、Notion 官方 API 背景直寫、RVX 影音路由、本機硬體控制、智慧家電 Webhook，以及 100% 本機執行的多步驟無障礙流程引擎（IG / LINE / 蝦皮 / Uber Eats）。

---

## 手機立即下載與使用

| 平台 | 直接安裝連結 | 適用對象與特色 |
| :--- | :--- | :--- |
| **Android 原生旗艦版 APK** | **[點此直接下載最新簽章版 `dwyane-bot.apk`](https://github.com/dwyanelin/dwyane-bot/releases/latest/download/dwyane-bot.apk)** | 背景前景語音待命、下拉快捷磚、Notion 背景直寫、RVX / RVX Music 影音路由、本機系統控制、IG / LINE / 蝦皮 / Uber Eats 多步驟無障礙自動操作、App 內一鍵自動更新 |
| **跨平台 PWA 隨開即用版 & 下載中心** | **[https://dwyanelin.github.io/dwyane-bot/](https://dwyanelin.github.io/dwyane-bot/)** | 支援 Android / iPhone (Safari 加入主畫面) / 桌面瀏覽器；內建電腦掃碼 QR Code、螢幕常亮免鎖屏（Wake Lock）與深層連結跳轉 |

---

## 核心功能亮點（v1 → v2.1.0）

1. **雙軌語音待命引擎（免費開箱即用 ＋ 選配零打斷引擎）**
   - **免費本地原生引擎（預設）**：Android 原生 `Google SpeechRecognizer`（`zh-TW`），台灣國語短指令準度最高，具備背景影音自動避讓保護與即時狀態同步。
   - **零打斷座艙引擎（選配 Gemini 金鑰）**：底層 `AudioRecord` + VAD 不搶系統 `AudioFocus`（不暫停 YouTube），採用 Google 官方專用語音雙模型 `gemini-transcribe-1` → `gemini-3.5-transcribe` 即時備援。
2. **Notion 官方 API 雙目標自適應背景直寫（v2.0）**
   - 喊 `「打開 Notion 紀錄我等等要去藥局的 To-Do List」` 或 `「存靈感進 Notion …」`，0.5 秒在背景自動判別 Page（加勾選框／清單）或 Database（新增一筆），不跳離導航或影音畫面。
3. **RVX / RVX Music 路由、帶標籤鬧鐘、本機控制與 Webhook（v2.0）**
   - 自動掃描手機已安裝的 RVX / RVX Music / ReVanced / YouTube / Spotify 設為預設影音 App；支援帶提醒標籤的鬧鐘（`定個下午5點的鬧鐘提醒我要去蝦皮店到店`）、手電筒／音量／勿擾控制與 Home Assistant / IFTTT / Make 通用 Webhook 捷徑。
4. **本地多步驟無障礙流程引擎 ＋ 聯絡人別名表（v2.1）**
   - 100% 本機執行（聊天畫面不上傳雲端），支援 **IG 私訊**（`打開 IG 跟 Stacy 說我快到了`）、**LINE 發訊息**（皆含 3 秒語音倒數防誤傳）、**蝦皮搜商品＋切「最熱銷」排序**、**Uber Eats 搜店家**，並內建 **5 秒去敏化畫面元件擷取對齊工具**。

---

## 工程規範與規格文件導覽

- **[AGENTS.md](./AGENTS.md)**：專案工程憲法、Technical Co-Founder 協作準則、品質閘門與資安紅線。
- **[ROADMAP.md](./ROADMAP.md)**：跨版本藍圖總覽。
- **[docs/v1-spec.md](./docs/v1-spec.md)**：`v1.0.0–v1.5.3` 基礎語音座艙、雙引擎、NLU 與自動更新規格。
- **[docs/v2-spec.md](./docs/v2-spec.md)**：`v2.0.0` Notion API、RVX 路由、帶標籤鬧鐘、本機控制與 Webhook 規格。
- **[docs/v2.1-spec.md](./docs/v2.1-spec.md)**：`v2.1.0` 本地多步驟無障礙流程引擎、聯絡人別名表與 UI 對齊工具規格。
- **[docs/ARCHITECTURE.md](./docs/ARCHITECTURE.md)**：系統四層架構圖與目錄邊界說明。
- **[SECURITY.md](./SECURITY.md)**：隱私與 Android Keystore 金鑰加密說明。

---

## 本地開發、Pre-Commit 守門員與測試指令

### 啟用本機 Pre-Commit Hook（每個 Clone 執行一次）
```bash
git config core.hooksPath .githooks
```
每次 `git commit` 會自動執行機密防呆掃描，並依改動路徑智慧觸發 Web（ESLint + TypeScript + Vitest）或 Android（Detekt + JUnit 單元測試）檢查。

### Web PWA (`web/`)
```bash
cd web
npm ci
npm run lint && npm run typecheck && npm run test:coverage && npm run build
```

### Android Native App (`android/`)
```bash
cd android
./gradlew detekt lintDebug testDebugUnitTest assembleRelease
```

---

## CI/CD 自動化流水線

- **CI Quality Gate (`.github/workflows/ci.yml`)**：每次 Push 與 PR 自動平行執行 Web（Audit、ESLint、TypeScript、Vitest 覆蓋率、PWA 建置）與 Android（Detekt、Android Lint、JUnit 單元測試、APK 建置）＋ GitGuardian 機密掃描。
- **CD Release & Pages (`.github/workflows/deploy.yml`)**：合併至 `main` 後自動部署 **GitHub Pages**，並以 GitHub Secrets 完成 **Android Release APK 數位簽章、`apksigner` 驗章與 `SHA256SUMS.txt`**，自動發佈至 **GitHub Releases**。
