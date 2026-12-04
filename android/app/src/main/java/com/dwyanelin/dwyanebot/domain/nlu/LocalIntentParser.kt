package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro

object LocalIntentParser {

    private val politePrefixes = listOf(
        "請幫我", "麻煩幫我", "可以幫我", "幫我", "請", "麻煩", "我要", "我想", "現在"
    )

    fun parse(
        rawTranscript: String,
        macros: List<VoiceMacro> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis()
    ): ParsedCommand {
        val original = rawTranscript.trim()
        val macroMatch = matchMacro(original, macros)
        val workingText = macroMatch?.targetCommand ?: stripPolitePrefix(original)
        val engineTag = if (macroMatch != null) "MACRO" else "LOCAL_NLU"

        parseTimerIntent(original, workingText, engineTag)?.let { return it }
        parseAlarmIntent(original, workingText, engineTag)?.let { return it }
        parseNavigationIntent(original, workingText, engineTag)?.let { return it }
        parseCallIntent(original, workingText, engineTag)?.let { return it }
        parseMessageIntent(original, workingText, engineTag, nowEpochMs)?.let { return it }
        parseMediaIntent(original, workingText, engineTag)?.let { return it }
        parseCameraOrSettingsIntent(original, workingText, engineTag)?.let { return it }
        parseAskAiIntent(original, workingText, engineTag)?.let { return it }
        parseOpenAppIntent(original, workingText, installedApps, engineTag, nowEpochMs)?.let {
            return it
        }

        return ParsedCommand(
            actionType = CommandActionType.WEB_SEARCH,
            rawTranscript = original,
            cleanedCommand = workingText,
            query = workingText,
            spokenReply = "正在為你搜尋：$workingText",
            confidence = 0.55,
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
        var result = input.trim()
        for (prefix in politePrefixes) {
            if (result.startsWith(prefix) && result.length > prefix.length) {
                result = result.removePrefix(prefix).trim()
                break
            }
        }
        return result
    }

    private fun parseTimerIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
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

    private fun parseAlarmIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
        val hasAlarmKeyword = text.contains("鬧鐘") || text.contains("叫我起床") ||
            text.contains("提醒我起床") || text.lowercase().contains("alarm")
        if (!hasAlarmKeyword) return null

        val clock = ChineseNumberParser.extractClockTime(text) ?: return null
        val paddedMin = clock.minute.toString().padStart(2, '0')
        return ParsedCommand(
            actionType = CommandActionType.SET_ALARM,
            rawTranscript = raw,
            cleanedCommand = text,
            hour = clock.hour24,
            minute = clock.minute,
            spokenReply = "好的，已設定 ${clock.hour24}:$paddedMin 的鬧鐘",
            confidence = 0.95,
            sourceEngine = engine
        )
    }

    private fun parseNavigationIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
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

    private fun parseCallIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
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
        engine: String,
        nowEpochMs: Long
    ): ParsedCommand? {
        val lineMsgMatch = Regex(
            """^(?:(?:打開|開啟|用)\s*(?:LINE|line|賴|頼)\s*)?(?:傳(?:LINE|line|賴|訊息)?給|密|發訊息給)\s*([^說:：,，]+?)(?:\s*(?:說|內容是|:|：)\s*(.+))?$"""
        ).find(text) ?: return null

        val recipient = lineMsgMatch.groupValues[1].trim()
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

        return ParsedCommand(
            actionType = CommandActionType.SEND_MESSAGE,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = appName,
            targetPackage = targetPkg,
            recipient = recipient,
            messageBody = body,
            spokenReply = "準備開啟 $appName 聯絡 $recipient",
            confidence = 0.92,
            riskLevel = SafetyRiskLevel.CONFIRM_REQUIRED,
            sourceEngine = engine,
            uiAutomationTask = uiTask
        )
    }

    private fun parseMediaIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
        val ytMusicMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:YouTube\s*Music|YT\s*Music|youtube音樂|yt音樂)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (ytMusicMatch != null) {
            val musicQuery = ytMusicMatch.groupValues[1].trim()
            return ParsedCommand(
                actionType = CommandActionType.MEDIA_SEARCH,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "YouTube Music",
                targetPackage = "com.google.android.apps.youtube.music",
                query = musicQuery,
                spokenReply = "正在 YouTube Music 播放：$musicQuery",
                confidence = 0.96,
                sourceEngine = engine,
                uiAutomationTask = UiAutomationTask(
                    targetPackage = "com.google.android.apps.youtube.music",
                    autoSubmit = true
                )
            )
        }

        val spotifyMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:Spotify|spotify|聲破天)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$"""
        ).find(text)
        if (spotifyMatch != null) {
            val mediaQuery = spotifyMatch.groupValues[1].trim()
            return ParsedCommand(
                actionType = CommandActionType.MEDIA_SEARCH,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "Spotify",
                targetPackage = "com.spotify.music",
                query = mediaQuery,
                spokenReply = "正在 Spotify 播放搜尋：$mediaQuery",
                confidence = 0.95,
                sourceEngine = engine
            )
        }

        val ytMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:YouTube|youtube|YT|yt|油管)\s*)(?:播放|放|看|搜尋|找)?\s*(.+)$"""
        ).find(text)
        if (ytMatch != null) {
            val videoQuery = ytMatch.groupValues[1].trim()
            return ParsedCommand(
                actionType = CommandActionType.MEDIA_SEARCH,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "YouTube",
                targetPackage = "com.google.android.youtube",
                query = videoQuery,
                spokenReply = "正在 YouTube 搜尋：$videoQuery",
                confidence = 0.95,
                sourceEngine = engine
            )
        }

        val genericMusicMatch = Regex("""^(?:播放|放一首|我想聽|聽)\s*(.+?)(?:的歌|音樂)?$""").find(text)
        if (genericMusicMatch != null && !text.contains("打開")) {
            val song = genericMusicMatch.groupValues[1].trim()
            if (song.isNotEmpty()) {
                return ParsedCommand(
                    actionType = CommandActionType.MEDIA_SEARCH,
                    rawTranscript = raw,
                    cleanedCommand = text,
                    targetAppName = "YouTube",
                    targetPackage = "com.google.android.youtube",
                    query = song,
                    spokenReply = "正在為你播放：$song",
                    confidence = 0.88,
                    sourceEngine = engine
                )
            }
        }
        return null
    }

    private fun parseCameraOrSettingsIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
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

    private fun parseAskAiIntent(
        raw: String,
        text: String,
        engine: String
    ): ParsedCommand? {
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

        val explicitSearchMatch = Regex("""^(?:查一下|查詢|搜尋|google|查)\s*(.+)$""", RegexOption.IGNORE_CASE)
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
