# Dwyane Bot — 隨身語音指令行動座艙（`v2.5`）

[![CI Quality Gate](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml)
[![CD Release](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-38bdf8.svg)](./LICENSE)

> **放下「拿起手機 ➔ 指紋解鎖 ➔ 找 App ➔ 點開操作」的繁瑣動作。**  
> Dwyane Bot 隨時待命接收你的自然口語指令，整合系統原生直達、Notion 官方 API 背景直寫、RVX 影音路由、本機硬體控制、智慧家電 Webhook，以及 100% 本機執行的多步驟無障礙流程引擎（IG／LINE／蝦皮／Uber Eats）。

---

## 安裝與更新

- **透過 Google Play 內部測試（Internal Testing）安裝**：採用官方 **Google Play In-App Updates（`AppUpdateType.FLEXIBLE`）**，於背景下載並以頂層置中 Modal 提示更新，不佔用主頁空間。
- 支援背景語音待命、下拉快速設定磚、鎖定螢幕喚醒（搭配 Android 延伸解鎖）、Notion 背景置頂直寫、RVX／RVX Music 影音路由、本機硬體控制，以及 IG／LINE（即時草稿模式，不自動按送出）／蝦皮／Uber Eats 多步驟無障礙自動操作。
- 隱私權政策公開頁：https://dwyanelin.github.io/dwyane-bot/privacy-policy.html

---

## 核心功能亮點（`v1` → `v2.5`）

1. **雙軌語音待命引擎（免費開箱即用 ＋ 選配零打斷引擎）**
   - **免費本機原生引擎（預設）**：Android 原生 `Google SpeechRecognizer`（`zh-TW`），具備背景影音自動避讓保護與即時狀態同步；無法辨識的閒聊雜音保持靜默（`NO_OP`）。
   - **零打斷座艙引擎（選配 Gemini 金鑰）**：底層 `AudioRecord` + VAD 不搶系統 `AudioFocus`（不暫停 YouTube），採用 Google 官方專用語音雙模型 `gemini-transcribe-1` → `gemini-3.5-transcribe` 即時備援。
2. **Notion 官方 API 雙目標自適應背景直寫（`v2.0` / `v2.4`）**
   - 喊 `「打開 Notion 記錄我等等要去藥局的 To-Do List」` 或 `「存靈感進 Notion …」`，0.5 秒在背景自動判別頁面（透過 `2026-03-11` API 置頂插入待辦／清單）或資料庫（自動辨識標題欄位新增一筆），不跳離導航或影音畫面。
3. **RVX／RVX Music 路由、帶標籤鬧鐘、本機控制與 Webhook 捷徑（`v2.0` / `v2.4`）**
   - 自動掃描手機已安裝的 RVX／RVX Music／ReVanced／YouTube／Spotify 設為預設影音 App；支援帶提醒標籤的鬧鐘、手電筒／音量／勿擾控制與 Home Assistant／IFTTT／Make／n8n 通用 Webhook 捷徑。
4. **深層連結優先 ＋ 本機多步驟無障礙流程引擎（`v2.1` / `v2.3`）**
   - 100% 本機執行（聊天畫面不上傳雲端），支援聯絡人別名表、**IG 私訊與 LINE 即時草稿模式**（自動填入草稿後由你手動按送出）、**蝦皮搜商品＋月銷熱賣排序**、**Uber Eats 搜店家**，並內建 **5 秒去敏化畫面元件擷取對齊工具**。
5. **純 JVM `:core:domain`、純 Google Play 發行與台灣繁體中文 UI 工藝（`v2.2` / `v2.5`）**
   - 兩模組架構（`:core:domain` 零 Android 依賴，Kover 守門 Line ≥ 90%、Branch ≥ 75%）、Kotlin `-Werror`、`ktlint`、`Detekt` 與 Android Lint。
   - 單一純淨 Google Play 發行路線（`compileSdk / targetSdk = 36`、R8 混淆＋`mapping.txt`，完全排除 `REQUEST_INSTALL_PACKAGES` 與自建 APK 安裝器）、頂層置中更新 Modal 與全面台灣繁體中文 (`zh-TW`) UI 標籤。

---

## 工程規範與文件導覽

- **[AGENTS.md](./AGENTS.md)**：工程規範、模組架構與執行邊界（單一真值）、品質閘門與資安紅線。
- **[ROADMAP.md](./ROADMAP.md)**：跨版本藍圖總覽（`v1` → `v2.5` 與未來規劃）。
- **[docs/](./docs/)**：各版本產品與技術規格（[v1-spec.md](./docs/v1-spec.md)、[v2-spec.md](./docs/v2-spec.md)、[v2.1-spec.md](./docs/v2.1-spec.md)、[v2.5-spec.md](./docs/v2.5-spec.md)）與 [privacy-policy.html](./docs/privacy-policy.html)。
- **[CONTRIBUTING.md](./CONTRIBUTING.md)** 與 **[SECURITY.md](./SECURITY.md)**：開發貢獻指引與隱私安全說明。

---

## 本機開發與驗證指令

### 環境需求
- **JDK 17**（建議 Temurin）與 **Android SDK 36**（`minSdk = 28`, `compileSdk = 36`, `targetSdk = 36`）

### 啟用本機 Pre-Commit Hook（每個 Clone 執行一次）
```bash
git config core.hooksPath .githooks
```
每次 `git commit` 會自動執行機密防呆掃描，並在改動 Kotlin／Gradle 檔案時觸發 `ktlintCheck`、`Detekt` 與 `:core:domain` Kover 覆蓋率檢查。

### 常用 Gradle 指令（專案根目錄）
```bash
# 快速品質檢查（與 pre-commit 相同）
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify

# 完整 PR CI 驗證套件
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify :app:testDebugUnitTest :app:lintDebug :app:bundleRelease --console=plain -q
```

---

## CI/CD 自動化流水線

- **CI Quality Gate（`.github/workflows/ci.yml`）**：每次 Push 與 PR 自動執行 `ktlint`、`Detekt`、`:core:domain` Kover 覆蓋率、單元測試、Android Lint、Release `.aab` 與 R8 `mapping.txt`、Play Manifest 政策驗證（禁止 `REQUEST_INSTALL_PACKAGES` 與 `FileProvider`）與 GitGuardian 機密掃描。
- **CD Release（`.github/workflows/deploy.yml`）**：合併至 `main` 後自動遞增 `versionCode`（`250 + GITHUB_RUN_NUMBER`、`2.5.<versionCode>`），簽章 `.aab` 並通過 `jarsigner -verify`，自動發布至 **Google Play 內部測試（`tracks: internal`）**，同時於 **GitHub Releases** 建立版本歸檔（簽章 `.aab`、`checksums.txt` 與自動產生的 PR 更新紀錄）。
