package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ContactAlias
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import com.dwyanelin.dwyanebot.domain.model.WebhookShortcut

object LocalIntentParser {

    const val NOTION_TARGET_TODO = "NOTION_TODO"
    const val NOTION_TARGET_IDEA = "NOTION_IDEA"

    private val politePrefixes = listOf(
        "請幫我", "麻煩幫我", "可以幫我", "幫我", "請", "麻煩", "我要", "我想", "現在"
    )

    fun parse(
        rawTranscript: String,
        macros: List<VoiceMacro> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis(),
        settings: AppSettings = AppSettings(),
        webhooks: List<WebhookShortcut> = emptyList(),
        contactAliases: List<ContactAlias> = emptyList()
    ): ParsedCommand {
        val original = rawTranscript.trim()
        val macroMatch = matchMacro(original, macros)
        val workingText = macroMatch?.targetCommand ?: stripPolitePrefix(original)
        val engineTag = if (macroMatch != null) "MACRO" else "LOCAL_NLU"

        ExtendedIntentMatchers.parseWebhookIntent(
            original,
            workingText,
            webhooks
        )?.let { return it }
        ExtendedIntentMatchers.parseNotionIntent(
            original,
            workingText,
            engineTag
        )?.let { return it }
        parseTimerIntent(original, workingText, engineTag)?.let { return it }
        parseAlarmIntent(original, workingText, engineTag)?.let { return it }
        parseNavigationIntent(original, workingText, engineTag)?.let { return it }
        ExtendedIntentMatchers.parseDeviceControlIntent(original, workingText, engineTag)?.let {
            return it
        }
        parseCallIntent(original, workingText, engineTag)?.let { return it }
        ExtendedIntentMatchers.parseSocialMessageIntent(
            original,
            workingText,
            contactAliases,
            engineTag
        )?.let { return it }
        parseMessageIntent(original, workingText, contactAliases, engineTag, nowEpochMs)?.let {
            return it
        }
        ExtendedIntentMatchers.parseClosedAppShoppingIntent(
            original,
            workingText,
            engineTag,
            nowEpochMs
        )?.let { return it }
        PlaybackSpeedIntentParser.parse(
            original,
            workingText,
            installedApps,
            settings,
            engineTag
        )?.let { return it }
        ExtendedIntentMatchers.parseMediaIntent(
            original,
            workingText,
            installedApps,
            settings,
            engineTag
        )?.let { return it }
        parseCameraOrSettingsIntent(original, workingText, engineTag)?.let { return it }
        parseAskAiIntent(original, workingText, engineTag)?.let { return it }
        parseOpenAppIntent(original, workingText, installedApps, engineTag, nowEpochMs)?.let {
            return it
        }

        return ParsedCommand(
            actionType = CommandActionType.NO_OP,
            rawTranscript = original,
            cleanedCommand = workingText,
            query = null,
            spokenReply = "",
            confidence = 0.0,
            riskLevel = SafetyRiskLevel.SAFE,
            sourceEngine = engineTag
        )
    }

    private fun matchMacro(input: String, macros: List<VoiceMacro>): VoiceMacro? {
        val normalized = input.lowercase().replace(" ", "")
        return macros.firstOrNull { macro ->
            macro.enabled && macro.triggerPhrase.isNotBlank() &&
                normalized == macro.triggerPhrase.trim().lowercase().replace(" ", "")
        }
    }

    private fun stripPolitePrefix(input: String): String {
        val trimmed = input.trim()
        val keepIntentPrefix = trimmed.startsWith("我想看") || trimmed.startsWith("我想聽")
        val matchedPrefix = politePrefixes.firstOrNull { prefix ->
            val skipIntentPrefix = prefix == "我想" && keepIntentPrefix
            !skipIntentPrefix && trimmed.startsWith(prefix) && trimmed.length > prefix.length
        }
        return if (matchedPrefix != null) trimmed.removePrefix(matchedPrefix).trim() else trimmed
    }

    private fun parseTimerIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val hasTimerKeyword = text.contains("計時") || text.contains("倒數") ||
            text.lowercase().contains("timer")
        if (!hasTimerKeyword) return null

        val seconds = ChineseNumberParser.extractDurationSeconds(text) ?: return null
        val minsDisplay = if (seconds % 60 == 0) "${seconds / 60} 分鐘" else "$seconds 秒"
        return ParsedCommand(
            actionType = CommandActionType.SET_TIMER,
            rawTranscript = raw,
            cleanedCommand = text,
            durationSeconds = seconds,
            query = extractTimerLabel(text),
            spokenReply = "好的，已為你設定 $minsDisplay 計時器",
            confidence = 0.96,
            sourceEngine = engine
        )
    }

    private fun extractTimerLabel(text: String): String {
        val cleaned = text
            .replace(Regex("""(設定|設一個|設|幫我|倒數|計時器|計時)"""), "")
            .replace(Regex("""[0-9零〇一二兩三四五六七八九十]+\s*(個)?(小時|鐘頭|分鐘|分|秒鐘|秒|半)"""), "")
            .trim()
        return cleaned.ifEmpty { "Dwyane 語音計時" }
    }

    private fun parseAlarmIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val hasAlarmKeyword = text.contains("鬧鐘") || text.contains("叫我起床") ||
            text.contains("提醒我起床") || text.lowercase().contains("alarm")
        if (!hasAlarmKeyword) return null

        val clock = ChineseNumberParser.extractClockTime(text) ?: return null
        val paddedMin = clock.minute.toString().padStart(2, '0')
        val label = extractAlarmLabel(text)
        val reply = if (label != null) {
            "好的，已設定 ${clock.hour24}:$paddedMin 的鬧鐘：$label"
        } else {
            "好的，已設定 ${clock.hour24}:$paddedMin 的鬧鐘"
        }
        return ParsedCommand(
            actionType = CommandActionType.SET_ALARM,
            rawTranscript = raw,
            cleanedCommand = text,
            query = label,
            hour = clock.hour24,
            minute = clock.minute,
            spokenReply = reply,
            confidence = 0.95,
            sourceEngine = engine
        )
    }

    private fun extractAlarmLabel(text: String): String? {
        val cueMatch = Regex("""(?:提醒我|叫我|備註|標籤(?:是|為)?)\s*(.+)$""").find(text)
        if (cueMatch != null) {
            val extracted = cueMatch.groupValues[1]
                .trim()
                .removePrefix("要")
                .ifEmpty { cueMatch.groupValues[1].trim() }
            if (extracted.isNotEmpty() && extracted != "起床") {
                return cueMatch.groupValues[1].trim()
            }
            if (extracted == "起床") return "起床"
        }
        return null
    }

    private fun parseNavigationIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val navMatch = Regex(
            """^(?:用\s*(?:Google\s*Maps|地圖)\s*)?(?:導航(?:到|去|往)?|帶我去|怎麼去|去|路線到)\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (navMatch != null && !text.contains("打開") && !text.contains("開啟")) {
            val dest = navMatch.groupValues[1].trim()
            if (dest.isNotEmpty()) {
                return ParsedCommand(
                    actionType = CommandActionType.NAVIGATE,
                    rawTranscript = raw,
                    cleanedCommand = text,
                    targetAppName = "Google Maps",
                    targetPackage = "com.google.android.apps.maps",
                    query = dest,
                    spokenReply = "正在開啟 Google 地圖導航前往 $dest",
                    confidence = 0.95,
                    sourceEngine = engine
                )
            }
        }

        val nearbyMatch = Regex("""^(附近(?:哪裡有|有什麼|的)?\s*.+|.+在哪裡)$""").find(text)
        if (nearbyMatch != null) {
            val place = nearbyMatch.groupValues[1].trim()
            return ParsedCommand(
                actionType = CommandActionType.NAVIGATE,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "Google Maps",
                targetPackage = "com.google.android.apps.maps",
                query = place,
                spokenReply = "正在地圖上搜尋：$place",
                confidence = 0.90,
                sourceEngine = engine
            )
        }
        return null
    }

    private fun parseCallIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val match = Regex("""^(?:打電話給|撥電話給|打給|撥號給|call)\s*(.+)$""", RegexOption.IGNORE_CASE)
            .find(text) ?: return null
        val target = match.groupValues[1].trim()
        if (target.isEmpty()) return null
        return ParsedCommand(
            actionType = CommandActionType.CALL_PHONE,
            rawTranscript = raw,
            cleanedCommand = text,
            recipient = target,
            spokenReply = "準備撥號給 $target，請確認",
            confidence = 0.93,
            riskLevel = SafetyRiskLevel.CONFIRM_REQUIRED,
            sourceEngine = engine
        )
    }

    private fun parseMessageIntent(
        raw: String,
        text: String,
        contactAliases: List<ContactAlias>,
        engine: String,
        nowEpochMs: Long
    ): ParsedCommand? {
        val lineMsgMatch = Regex(
            """^(?:(?:打開|打开|開啟|开启|用)\s*(?:LINE|line|賴|赖|頼)\s*)?""" +
                """(?:傳(?:LINE|line|賴|赖|訊息|讯息|簡訊|简讯)?[給给]|传(?:LINE|line|賴|赖|訊息|讯息|簡訊|简讯)?[給给]|""" +
                """密|發訊息給|发讯息给)\s*([^說说:：,，]+?)(?:\s*(?:說|说|內容是|内容是|:|：)\s*(.+))?$"""
        ).find(text) ?: return null

        val spokenRecipient = lineMsgMatch.groupValues[1].trim()
        val recipient = ExtendedIntentMatchers.resolveContactTarget(
            spokenRecipient,
            contactAliases,
            isInstagram = false
        )
        val body = lineMsgMatch.groupValues[2].trim().ifEmpty { null }
        val usesSms = text.contains("簡訊")

        val targetPkg = if (usesSms) null else "jp.naver.line.android"
        val appName = if (usesSms) "簡訊" else "LINE"
        val uiTask = if (!usesSms) {
            UiAutomationTask(
                targetPackage = "jp.naver.line.android",
                searchQuery = recipient,
                inputText = body,
                autoSubmit = false,
                expiresAtEpochMs = nowEpochMs + 8_000L
            )
        } else {
            null
        }

        val reply = if (body != null) {
            "正在開啟 $appName 幫你輸入給 $spokenRecipient 的草稿，請確認後手動送出"
        } else {
            "正在開啟 $appName 聯絡 $spokenRecipient"
        }
        return ParsedCommand(
            actionType = CommandActionType.SEND_MESSAGE,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = appName,
            targetPackage = targetPkg,
            recipient = recipient,
            messageBody = body,
            spokenReply = reply,
            confidence = 0.92,
            riskLevel = SafetyRiskLevel.SAFE,
            sourceEngine = engine,
            uiAutomationTask = uiTask
        )
    }

    private fun parseCameraOrSettingsIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val cameraKeywords = listOf("自拍", "打開相機", "開啟相機")
        if (text == "拍照" || cameraKeywords.any { text.contains(it) }) {
            return ParsedCommand(
                actionType = CommandActionType.OPEN_CAMERA,
                rawTranscript = raw,
                cleanedCommand = text,
                query = if (text.contains("自拍")) "selfie" else "photo",
                spokenReply = "正在開啟相機",
                confidence = 0.95,
                sourceEngine = engine
            )
        }

        val settingsKeywords = listOf("藍牙設定", "開啟藍牙", "wifi設定", "wi-fi", "無障礙設定")
        if (settingsKeywords.any { text.lowercase().contains(it) }) {
            val category = when {
                text.contains("藍牙") -> "bluetooth"
                text.contains("無障礙") -> "accessibility"
                else -> "wifi"
            }
            return ParsedCommand(
                actionType = CommandActionType.SYSTEM_SETTINGS,
                rawTranscript = raw,
                cleanedCommand = text,
                query = category,
                spokenReply = "正在開啟系統設定",
                confidence = 0.92,
                sourceEngine = engine
            )
        }
        return null
    }

    private fun parseAskAiIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val aiMatch = Regex(
            """^(?:問\s*(?:ChatGPT|Gemini|AI)|用\s*(?:ChatGPT|Gemini)\s*(?:查|問)?)\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text) ?: return null
        val prompt = aiMatch.groupValues[1].trim()
        val isGemini = text.lowercase().contains("gemini")
        return ParsedCommand(
            actionType = CommandActionType.ASK_AI,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = if (isGemini) "Gemini" else "ChatGPT",
            targetPackage = if (isGemini) "com.google.android.apps.bard" else "com.openai.chatgpt",
            query = prompt,
            spokenReply = "正在開啟 ${if (isGemini) "Gemini" else "ChatGPT"} 詢問：$prompt",
            confidence = 0.93,
            sourceEngine = engine
        )
    }

    private fun parseOpenAppIntent(
        raw: String,
        text: String,
        installedApps: List<InstalledAppInfo>,
        engine: String,
        nowEpochMs: Long
    ): ParsedCommand? {
        val openWithTaskMatch = Regex(
            """^(?:打開|開啟|啟動|開|去|用|open)\s*(.+?)(?:\s*(?:搜尋|找|查|買|點)\s*(.+))?$""",
            RegexOption.IGNORE_CASE
        ).find(text)

        if (openWithTaskMatch != null) {
            val appCandidate = openWithTaskMatch.groupValues[1].trim()
            val taskQuery = openWithTaskMatch.groupValues[2].trim().ifEmpty { null }

            if (appCandidate.contains("搜尋") || appCandidate == "google" || appCandidate == "查一下") {
                val searchTarget = taskQuery ?: appCandidate.replace("搜尋", "").trim()
                if (searchTarget.isNotEmpty()) {
                    return ParsedCommand(
                        actionType = CommandActionType.WEB_SEARCH,
                        rawTranscript = raw,
                        cleanedCommand = text,
                        query = searchTarget,
                        spokenReply = "正在 Google 搜尋：$searchTarget",
                        confidence = 0.90,
                        sourceEngine = engine
                    )
                }
            }

            val matchedApp = AppAliasCatalog.findBestMatch(appCandidate, installedApps)
            if (matchedApp != null) {
                val uiTask = taskQuery?.let {
                    UiAutomationTask(
                        targetPackage = matchedApp.packageName,
                        searchQuery = it,
                        autoSubmit = false,
                        expiresAtEpochMs = nowEpochMs + 8_000L
                    )
                }
                val spoken = if (taskQuery != null) {
                    "正在開啟 ${matchedApp.appName} 並搜尋 $taskQuery"
                } else {
                    "正在開啟 ${matchedApp.appName}"
                }
                return ParsedCommand(
                    actionType = CommandActionType.OPEN_APP,
                    rawTranscript = raw,
                    cleanedCommand = text,
                    targetAppName = matchedApp.appName,
                    targetPackage = matchedApp.packageName,
                    query = taskQuery,
                    spokenReply = spoken,
                    confidence = 0.94,
                    sourceEngine = engine,
                    uiAutomationTask = uiTask
                )
            }
        }

        // Direct bare app name (e.g. user just says "LINE" or "蝦皮")
        val directMatch = AppAliasCatalog.findBestMatch(text, installedApps)
        if (directMatch != null && text.length <= 12) {
            return ParsedCommand(
                actionType = CommandActionType.OPEN_APP,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = directMatch.appName,
                targetPackage = directMatch.packageName,
                spokenReply = "正在開啟 ${directMatch.appName}",
                confidence = 0.86,
                sourceEngine = engine
            )
        }

        val explicitSearchMatch = Regex(
            """^(?:查一下|查詢|搜尋|google|查)\s*(.+)$""",
            RegexOption.IGNORE_CASE
        )
            .find(text)
        if (explicitSearchMatch != null) {
            val q = explicitSearchMatch.groupValues[1].trim()
            return ParsedCommand(
                actionType = CommandActionType.WEB_SEARCH,
                rawTranscript = raw,
                cleanedCommand = text,
                query = q,
                spokenReply = "正在搜尋：$q",
                confidence = 0.90,
                sourceEngine = engine
            )
        }

        return null
    }
}
