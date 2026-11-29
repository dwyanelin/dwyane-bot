# Dwyane Bot — 隨身語音指令行動座艙

[![CI Quality Gate](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/ci.yml)
[![CD Release & Pages](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml/badge.svg)](https://github.com/dwyanelin/dwyane-bot/actions/workflows/deploy.yml)
[![License: MIT](https://img.shields.io/badge/License-MIT-38bdf8.svg)](./LICENSE)

> **放下「拿起手機 ➔ 指紋解鎖 ➔ 找 App 圖示 ➔ 點開打字」的繁瑣動作。**
> Dwyane Bot 隨時待命接收你的自然口語指令，秒開對應 App 並直達任務（路線導航、計時器、鬧鐘、影音搜尋、訊息草稿與全機 App 啟動）。

---

## 手機立即下載與使用

| 平台 | 直接安裝連結 | 適用對象與特色 |
| :--- | :--- | :--- |
| **Android 原生旗艦版 APK** | **[點此直接下載最新簽章版 `dwyane-bot.apk`](https://github.com/dwyanelin/dwyane-bot/releases/latest/download/dwyane-bot.apk)** | 支援背景前景麥克風隨時待命、下拉控制中心快捷磚（Quick Settings Tile）、鎖定畫面喚醒、全機已安裝 App 智慧匹配、系統鬧鐘/計時器背景直設、選配無障礙搜尋自動填入 |
| **跨平台 PWA 隨開即用版 & 下載中心** | **[https://dwyanelin.github.io/dwyane-bot/](https://dwyanelin.github.io/dwyane-bot/)** | 支援 Android / iPhone (iOS Safari 加入主畫面) / 桌面瀏覽器；內建電腦掃碼 QR Code、螢幕常亮免鎖屏（Screen Wake Lock）、連續語音待命與深層連結跳轉 |

---

## 核心亮點（Google 頂尖軟體工程標準）

1. **雙模式隨時待命收音**
   - **喚醒詞模式（「嘿 Dwyane」）**：平時過濾環境交談與電視聲，喊出「嘿 Dwyane」才執行，支援同音容錯與 8 秒連續追問視窗。
   - **免喚醒詞極速直達模式**：開車、做菜或獨處時，直接開口講指令立即執行。
2. **雙核心語意大腦（免設定開箱即用 ＋ AI 無縫升級）**
   - **內建零延遲繁體中文 NLU 引擎**：免註冊、免填任何 API Key，支援台灣日常口語別名（「開賴」➔ LINE、「開哀居」➔ Instagram、「開脆」➔ Threads、「叫熊貓」➔ foodpanda、「一個半小時」、「早上七點半」）。
   - **選配 Gemini 2.5 Flash AI 引擎**：於設定填入個人 Google AI Studio 金鑰（採用 Android Keystore `AES256_GCM` 硬體加密儲存於手機本機），複雜口語句子自動升級 LLM 結構化推理。
3. **三層任務直達與 3 秒防誤觸安全鎖**
   - 優先使用系統級 Deep Link / Intent 直達結果頁；撥打電話或傳送訊息強制啟動 **3 秒倒數安全確認鎖**（隨時可喊「取消」攔截）。
4. **個人自訂語音捷徑（Voice Macros）**
   - 一句暗號（例如「下班模式」、「泡麵計時」、「專注模式」）立即觸發完整個人化指令。

---

## 技術共同創辦人完整文件導覽

- **[技術共同創辦人產品藍圖與白話指南 (`docs/COFOUNDER_PLAYBOOK.md`)](./docs/COFOUNDER_PLAYBOOK.md)**：涵蓋 `AGENTS.md` 五大階段（需求探索、系統指紋鎖安全邊界誠實解析、V1 vs V2 朋友圈分享藍圖、30 秒免指紋解鎖 Smart Lock 秘訣）。
- **[系統架構設計 (`docs/ARCHITECTURE.md`)](./docs/ARCHITECTURE.md)**：Clean Architecture 單向資料流與三層任務派發流程圖。
- **[資安與隱私白皮書 (`SECURITY.md`)](./SECURITY.md)**：100% 本機儲存、零中繼伺服器追蹤與金鑰硬體加密規範。

---

## 本地開發與自動化測試指令

### 1. Web PWA (`web/`)
```bash
cd web
npm ci
npm run lint          # ESLint 9 靜態檢查
npm run typecheck     # TypeScript Strict 嚴格型別檢查
npm run test:coverage # Vitest 單元與整合測試 + 覆蓋率報告
npm run build         # 產出正式版 PWA 靜態資源
```

### 2. Android Native App (`android/`)
```bash
cd android
./gradlew detekt             # Kotlin 靜態品質與複雜度分析
./gradlew lintDebug          # Android 官方 Lint 資源與 API 檢查
./gradlew testDebugUnitTest  # JUnit4 單元測試套件
./gradlew assembleRelease    # R8 混淆壓縮與正式版 APK 打包
```

---

## CI/CD 自動化流水線

- **Continuous Integration (`.github/workflows/ci.yml`)**：每次 Push 與 Pull Request 自動平行執行 Web（Audit、ESLint、TypeScript、Vitest 測試覆蓋率、PWA 建置）與 Android（Detekt、Android Lint、JUnit 單元測試、APK 編譯）。
- **Continuous Deployment (`.github/workflows/deploy.yml`)**：合併至 `main` 後自動建置部署 **GitHub Pages**，並以 GitHub Encrypted Secrets 完成 **Android Release APK 數位簽章、`apksigner` 驗章與 SHA-256 雜湊校驗碼**，自動發布至 **GitHub Releases** 供手機直接下載。
