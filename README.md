# Dwyane Bot — 隨身語音指令行動座艙 (`v2.5+`)

[![CI Quality Gate](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml)
[![CD Release](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-38bdf8.svg)](./LICENSE)

> **放下「拿起手機 ➔ 指紋解鎖 ➔ 找 App ➔ 點開操作」的繁瑣動作。**
> Dwyane Bot 隨時待命接收你的自然口語指令，整合系統原生直達、Notion 官方 API 背景直寫、RVX 影音路由、本機硬體控制、智慧家電 Webhook，以及 100% 本機執行的多步驟無障礙流程引擎（IG / LINE / 蝦皮 / Uber Eats）。

---

## 手機立即下載與使用

- **透過 Google Play 內部測試（Internal Testing）安裝**：支援官方 **Google Play In-App Updates（`AppUpdateType.FLEXIBLE`）** 背景自動檢查與更新。
- 支援背景前景語音待命、下拉快捷磚、Notion 背景直寫、RVX / RVX Music 影音路由、本機系統控制，以及 IG / LINE（草稿安全模式）／蝦皮／Uber Eats 多步驟無障礙自動操作。
- 隱私權政策公開頁：https://dwyanelin.github.io/dwyane-bot/privacy-policy.html

---

## 核心功能與架構亮點（v1 → v2.2.0）

1. **雙軌語音待命引擎（免費開箱即用 ＋ 選配零打斷引擎）**
   - **免費本地原生引擎（預設）**：Android 原生 `Google SpeechRecognizer`（`zh-TW`），台灣國語短指令準度最高，具備背景影音自動避讓保護與即時狀態同步。
   - **零打斷座艙引擎（選配 Gemini 金鑰）**：底層 `AudioRecord` + VAD 不搶系統 `AudioFocus`（不暫停 YouTube），採用 Google 官方專用語音雙模型 `gemini-transcribe-1` → `gemini-3.5-transcribe` 即時備援。
2. **Notion 官方 API 雙目標自適應背景直寫（v2.0）**
   - 喊 `「打開 Notion 紀錄我等等要去藥局的 To-Do List」` 或 `「存靈感進 Notion …」`，0.5 秒在背景自動判別 Page（加勾選框／清單）或 Database（新增一筆），不跳離導航或影音畫面。
3. **RVX / RVX Music 路由、帶標籤鬧鐘、本機控制與 Webhook（v2.0）**
   - 自動掃描手機已安裝的 RVX / RVX Music / ReVanced / YouTube / Spotify 設為預設影音 App；支援帶提醒標籤的鬧鐘（`定個下午5點的鬧鐘提醒我要去蝦皮店到店`）、手電筒／音量／勿擾控制與 Home Assistant / IFTTT / Make 通用 Webhook 捷徑。
4. **本地多步驟無障礙流程引擎 ＋ 聯絡人別名表（v2.1）**
   - 100% 本機執行（聊天畫面不上傳雲端），支援 **IG 私訊**（`打開 IG 跟 Stacy 說我快到了`）、**LINE 發訊息**（皆含 3 秒語音倒數防誤傳）、**蝦皮搜商品＋切「最熱銷」排序**、**Uber Eats 搜店家**，並內建 **5 秒去敏化畫面元件擷取對齊工具**。

5. **純 JVM `:core:domain` 模組與純 Google Play 發行架構（v2.2 → v2.5）**
   - 專案扁平化至根目錄並獨立純 JVM `:core:domain` 模組，搭配 Kotlin `-Werror`、`ktlint`、`Detekt` 與 Kover 覆蓋率硬性守門（核心邏輯 Line ≥ 90%、Branch ≥ 75%）。
   - 單一純淨 Google Play 發行路線（`compileSdk / targetSdk = 36`、完整 R8 混淆與 `mapping.txt`），完全排除 `REQUEST_INSTALL_PACKAGES` 與自建 APK 安裝器，全面改採官方 Google Play In-App Updates API。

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
每次 `git commit` 會自動執行機密防呆掃描，並在改動 Kotlin/Gradle 檔案時觸發 `ktlintCheck`、`Detekt` 與 `:core:domain` Kover 覆蓋率檢查。

### 本地建置與品質檢查（專案根目錄）
```bash
./gradlew ktlintCheck detekt :core:domain:test :core:domain:koverVerify :app:testDebugUnitTest :app:lintDebug :app:bundleRelease --console=plain -q
```

---

## CI/CD 自動化流水線

- **CI Quality Gate (`.github/workflows/ci.yml`)**：每次 Push 與 PR 自動執行 `ktlint`、`Detekt`、`:core:domain` Kover 覆蓋率檢查（核心邏輯 Line ≥ 90%、Branch ≥ 75%）、單元測試、Android Lint、Release `.aab` 與 R8 `mapping.txt` 驗證、Play Manifest 政策驗證（禁止 `REQUEST_INSTALL_PACKAGES` 與 `FileProvider`）＋ GitGuardian 機密掃描。
- **CD Release (`.github/workflows/deploy.yml`)**：合併至 `main` 後自動遞增 `versionCode`（`250 + GITHUB_RUN_NUMBER`、`2.5.<code/run>`），以 GitHub Secrets 簽章 `.aab` 並執行 `jarsigner -verify`，透過 `r0adkll/upload-google-play@v1` 自動發布至 **Google Play 內部測試（`tracks: internal`）**，同時於 **GitHub Releases** 建立版本歸檔（簽章 `.aab`、`checksums.txt` 與自動產生的合併 PR 清單）。
