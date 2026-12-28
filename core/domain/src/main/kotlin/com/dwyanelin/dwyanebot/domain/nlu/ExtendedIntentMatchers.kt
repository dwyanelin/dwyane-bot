package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ContactAlias
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.WebhookShortcut

/**
 * Modular matchers for V2 capabilities: Notion API writes, custom webhooks,
 * native device controls, and RVX / ReVanced / default media routing.
 */
object ExtendedIntentMatchers {

    const val TAG_SHOPEE_TOP_SALES = "SHOPEE_TOP_SALES"
    const val TAG_SHOPEE_SEARCH = "SHOPEE_SEARCH"
    const val TAG_SHOPEE_LATEST = "SHOPEE_LATEST"
    const val TAG_SHOPEE_PRICE_ASC = "SHOPEE_PRICE_ASC"
    const val TAG_SHOPEE_PRICE_DESC = "SHOPEE_PRICE_DESC"
    const val TAG_SHOPEE_RELEVANCY = "SHOPEE_RELEVANCY"
    const val TAG_UBEREATS_SEARCH = "UBEREATS_SEARCH"

    fun parseSocialMessageIntent(raw: String, text: String, contactAliases: List<ContactAlias>, engine: String): ParsedCommand? {
        val igRegex = Regex(
            """^(?:(?:打開|打开|開啟|开启|用|進|进)\s*(?:IG|Instagram|哀居)\s*)?""" +
                """(?:跟|對|对|給|给|傳(?:IG|Instagram)?(?:私訊|私讯|訊息|讯息)?[給给]|""" +
                """传(?:IG|Instagram)?(?:私訊|私讯|訊息|讯息)?[給给]|私訊|私讯|密)\s*""" +
                """([^說说傳传發发講讲:：,，]+?)(?:\s*(?:說|说|傳|传|發|发|講|讲|內容是|内容是|:|：)\s*(.+))?$""",
            RegexOption.IGNORE_CASE
        )
        val igMatch = igRegex.find(text)
        val mentionsIg = listOf("ig", "instagram", "哀居").any { text.lowercase().contains(it) }
        if (mentionsIg && igMatch != null) {
            val spokenName = igMatch.groupValues[1].trim()
            val body = igMatch.groupValues[2].trim().ifEmpty { null }
            val resolved = resolveContactTarget(spokenName, contactAliases, isInstagram = true)
            val reply = if (body != null) {
                "正在開啟 IG 幫你輸入給 $spokenName 的草稿，請確認後手動送出"
            } else {
                "正在開啟 IG 與 $spokenName 的對話"
            }
            return ParsedCommand(
                actionType = CommandActionType.SEND_MESSAGE,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "Instagram",
                targetPackage = AppWorkflowRecipes.PKG_INSTAGRAM,
                recipient = resolved,
                messageBody = body,
                spokenReply = reply,
                confidence = 0.96,
                riskLevel = SafetyRiskLevel.SAFE,
                sourceEngine = engine
            )
        }

        val lineMatch = Regex(
            """^(?:(?:打開|打开|開啟|开启|用|進|进)\s*(?:LINE|賴|赖|頼)\s*)""" +
                """(?:跟|對|对|給|给|傳(?:LINE|賴|赖|訊息|讯息)?[給给]|""" +
                """传(?:LINE|賴|赖|訊息|讯息)?[給给]|發訊息給|发讯息给|密)\s*""" +
                """([^說说傳传發发講讲:：,，]+?)(?:\s*(?:說|说|傳|传|發|发|講|讲|內容是|内容是|:|：)\s*(.+))?$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (lineMatch != null) {
            val spokenName = lineMatch.groupValues[1].trim()
            val body = lineMatch.groupValues[2].trim().ifEmpty { null }
            val resolved = resolveContactTarget(spokenName, contactAliases, isInstagram = false)
            val reply = if (body != null) {
                "正在開啟 LINE 幫你輸入給 $spokenName 的草稿，請確認後手動送出"
            } else {
                "正在開啟 LINE 與 $spokenName 的聊天室"
            }
            return ParsedCommand(
                actionType = CommandActionType.SEND_MESSAGE,
                rawTranscript = raw,
                cleanedCommand = text,
                targetAppName = "LINE",
                targetPackage = AppWorkflowRecipes.PKG_LINE,
                recipient = resolved,
                messageBody = body,
                spokenReply = reply,
                confidence = 0.96,
                riskLevel = SafetyRiskLevel.SAFE,
                sourceEngine = engine
            )
        }
        return null
    }

    fun resolveContactTarget(spokenName: String, aliases: List<ContactAlias>, isInstagram: Boolean): String {
        val needle = spokenName.trim().lowercase()
        val matched = aliases.firstOrNull {
            it.spokenName.trim().lowercase() == needle
        } ?: return spokenName.trim()
        val mapped = if (isInstagram) matched.instagramHandle else matched.lineDisplayName
        return mapped.trim().ifEmpty { spokenName.trim() }
    }

    fun parseClosedAppShoppingIntent(
        raw: String,
        text: String,
        engine: String,
        nowEpochMs: Long = System.currentTimeMillis()
    ): ParsedCommand? {
        val shopeeMatch = Regex(
            """^(?:打開|開啟|用|在|去)?\s*(?:蝦皮購物|蝦皮|shopee)\s*(?:搜尋|搜索|找|查|買)\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (shopeeMatch != null) {
            val tail = shopeeMatch.groupValues[1].trim()
            val lowerTail = tail.lowercase()
            val (sortTag, sortLabel) = when {
                lowerTail.contains("最新") -> TAG_SHOPEE_LATEST to "最新排序"
                listOf("低到高", "最便宜", "便宜優先").any { lowerTail.contains(it) } ->
                    TAG_SHOPEE_PRICE_ASC to "價格低到高"
                lowerTail.contains("高到低") -> TAG_SHOPEE_PRICE_DESC to "價格高到低"
                listOf("綜合排名", "綜合排序").any { lowerTail.contains(it) } ->
                    TAG_SHOPEE_RELEVANCY to "綜合排名"
                else -> TAG_SHOPEE_TOP_SALES to "月銷熱賣排序"
            }
            val cleanQuery = tail
                .replace(
                    Regex(
                        """(?:\s*(?:並|並且|然後|再|且)?\s*(?:使用|用|依|依照|照|按|切換|切到|排)?\s*""" +
                            """(?:月銷|最熱銷|熱銷|熱賣|銷量|最新|綜合排名|綜合|價格由?低到高|價格由?高到低|""" +
                            """價格低到高|價格高到低|低到高|高到低|最便宜)+(?:\s*(?:排序|排列|排))?)$"""
                    ),
                    ""
                )
                .trim(' ', '，', ',', '的')
            if (cleanQuery.isNotEmpty()) {
                return ParsedCommand(
                    actionType = CommandActionType.OPEN_APP,
                    rawTranscript = raw,
                    cleanedCommand = text,
                    targetAppName = sortTag,
                    targetPackage = AppWorkflowRecipes.PKG_SHOPEE,
                    query = cleanQuery,
                    spokenReply = "正在開啟蝦皮搜尋「$cleanQuery」（$sortLabel）",
                    confidence = 0.96,
                    sourceEngine = engine,
                    uiAutomationTask = UiAutomationTask(
                        targetPackage = AppWorkflowRecipes.PKG_SHOPEE,
                        searchQuery = cleanQuery,
                        autoSubmit = false,
                        expiresAtEpochMs = nowEpochMs + 8_000L
                    )
                )
            }
        }

        val uberEatsMatch = Regex(
            """^(?:打開|開啟|用|在|去)?\s*(?:uber\s*eats|ubereats|優食)\s*(?:搜尋|搜索|找|查|點|吃)\s*(?:店家|餐廳)?\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (uberEatsMatch != null) {
            val storeQuery = uberEatsMatch.groupValues[1].trim()
            if (storeQuery.isNotEmpty()) {
                return ParsedCommand(
                    actionType = CommandActionType.OPEN_APP,
                    rawTranscript = raw,
                    cleanedCommand = text,
                    targetAppName = TAG_UBEREATS_SEARCH,
                    targetPackage = AppWorkflowRecipes.PKG_UBER_EATS,
                    query = storeQuery,
                    spokenReply = "正在開啟 Uber Eats 搜尋店家：$storeQuery",
                    confidence = 0.96,
                    sourceEngine = engine,
                    uiAutomationTask = UiAutomationTask(
                        targetPackage = AppWorkflowRecipes.PKG_UBER_EATS,
                        searchQuery = storeQuery,
                        autoSubmit = false,
                        expiresAtEpochMs = nowEpochMs + 8_000L
                    )
                )
            }
        }
        return null
    }

    fun parseWebhookIntent(raw: String, text: String, webhooks: List<WebhookShortcut>): ParsedCommand? {
        if (webhooks.isEmpty()) return null
        val normalized = text.lowercase().replace(" ", "")
        val matched = webhooks.firstOrNull { hook ->
            hook.enabled && hook.triggerPhrase.isNotBlank() &&
                normalized == hook.triggerPhrase.trim().lowercase().replace(" ", "")
        } ?: return null

        return ParsedCommand(
            actionType = CommandActionType.WEBHOOK,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = matched.triggerPhrase,
            query = matched.id,
            spokenReply = "正在執行 Webhook 捷徑「${matched.triggerPhrase}」",
            confidence = 0.99,
            sourceEngine = "WEBHOOK"
        )
    }

    fun parseNotionIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val lower = text.lowercase()
        val hasNotion = lower.contains("notion")
        val isIdeaKeyword = listOf("靈感", "點子", "想法").any { text.contains(it) }
        val isTodoKeyword = listOf("todo", "to-do", "to do", "待辦", "清單").any {
            lower.contains(it)
        }
        val hasDirectPrefix = listOf("記待辦", "存靈感", "記靈感", "紀錄靈感").any {
            text.startsWith(it)
        }
        if (!hasNotion && !hasDirectPrefix) {
            return null
        }

        val cleanedContent = extractNotionContent(text)
        if (cleanedContent.isEmpty()) return null

        val isIdea = isIdeaKeyword && !isTodoKeyword
        val targetBucket = if (isIdea) {
            LocalIntentParser.NOTION_TARGET_IDEA
        } else {
            LocalIntentParser.NOTION_TARGET_TODO
        }
        val bucketLabel = if (isIdea) "Notion 靈感筆記" else "Notion 待辦清單"
        return ParsedCommand(
            actionType = CommandActionType.NOTION_WRITE,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = targetBucket,
            query = cleanedContent,
            spokenReply = "正在寫入$bucketLabel：$cleanedContent",
            confidence = 0.97,
            sourceEngine = engine
        )
    }

    private fun extractNotionContent(text: String): String {
        var cleaned = text.trim()
        val leadingPatterns = listOf(
            Regex(
                """^(?:打開|開啟|在|進|去|用)?\s*notion\s*(?:幫我|給我)?\s*(?:紀錄|記錄|新增|加入|寫入|存|記下|記一個|記個|記)?\s*""",
                RegexOption.IGNORE_CASE
            ),
            Regex(
                """^(?:存|記|紀錄|記錄|新增|寫入)\s*(?:一個|個)?\s*(?:靈感|點子|待辦事項|待辦|todo\s*list|todo)\s*(?:進|到|在)?\s*(?:notion)?\s*""",
                RegexOption.IGNORE_CASE
            )
        )
        for (pattern in leadingPatterns) {
            cleaned = cleaned.replace(pattern, "")
        }
        return cleaned
            .replace(
                Regex(
                    """(?:的)?\s*(?:to[\s-]?do\s*list|to[\s-]?do|待辦事項|待辦清單|待辦|靈感筆記|靈感)$""",
                    RegexOption.IGNORE_CASE
                ),
                ""
            )
            .replace(Regex("""^(?:待辦事項|待辦清單|待辦|靈感筆記|靈感|一個|個|：|:)\s*"""), "")
            .trim(' ', '：', ':', '，', ',', '。', '.')
    }

    fun parseDeviceControlIntent(raw: String, text: String, engine: String): ParsedCommand? {
        val lower = text.lowercase()
        val isVolUp = text.contains("大聲") ||
            (text.contains("音量") && listOf("大", "高", "加").any { text.contains(it) })
        val isVolDown = text.contains("小聲") ||
            (text.contains("音量") && listOf("小", "低", "減").any { text.contains(it) })
        val isMute = listOf("靜音", "關掉聲音", "聲音關掉").any { text.contains(it) }
        val pctMatch = if (text.contains("音量")) Regex("""(\d{1,3})""").find(text) else null
        val pctValue = pctMatch?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 0..100 }

        val mapped: Pair<String, String>? = when {
            text.contains("手電筒") && (text.contains("關") || lower.contains("off")) ->
                "flashlight_off" to "已關閉手電筒"
            text.contains("手電筒") -> "flashlight_on" to "已開啟手電筒"
            text.contains("勿擾") && (text.contains("關") || text.contains("取消")) ->
                "dnd_off" to "已關閉勿擾模式"
            text.contains("勿擾") -> "dnd_on" to "已開啟勿擾模式"
            text.contains("取消靜音") || text.contains("解除靜音") ->
                "volume_unmute" to "已解除靜音"
            isMute -> "volume_mute" to "已將媒體靜音"
            pctValue != null -> "volume_set:$pctValue" to "已將媒體音量調至 $pctValue%"
            isVolUp -> "volume_up" to "已調高音量"
            isVolDown -> "volume_down" to "已調低音量"
            text.contains("熱點") -> "hotspot" to "已開啟行動熱點設定頁，請點擊開關"
            text.contains("飛航") -> "airplane" to "已開啟飛航模式設定頁，請點擊開關"
            else -> null
        }

        val (controlKey, reply) = mapped ?: return null
        return ParsedCommand(
            actionType = CommandActionType.DEVICE_CONTROL,
            rawTranscript = raw,
            cleanedCommand = text,
            query = controlKey,
            spokenReply = reply,
            confidence = 0.95,
            sourceEngine = engine
        )
    }

    fun parseMediaIntent(
        raw: String,
        text: String,
        installedApps: List<InstalledAppInfo>,
        settings: AppSettings,
        engine: String
    ): ParsedCommand? {
        val rvxMusicMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:RVX\s*Music|ReVanced\s*Music|rvx音樂|revanced音樂)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (rvxMusicMatch != null) {
            val musicQuery = rvxMusicMatch.groupValues[1].trim()
            val pkg = resolveInstalledPackage(
                installedApps,
                listOf("app.rvx.android.apps.youtube.music", "app.revanced.android.apps.youtube.music")
            ) ?: "app.rvx.android.apps.youtube.music"
            return buildMediaCommand(
                raw,
                text,
                "RVX Music",
                pkg,
                musicQuery,
                engine,
                autoSubmit = true
            )
        }

        val rvxVideoMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:RVX|ReVanced)\s*)(?:播放|觀看|放|看|搜尋|找)?\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (rvxVideoMatch != null) {
            val videoQuery = rvxVideoMatch.groupValues[1].trim()
            val pkg = resolveInstalledPackage(
                installedApps,
                listOf("app.rvx.android.youtube", "app.revanced.android.youtube")
            ) ?: "app.rvx.android.youtube"
            return buildMediaCommand(raw, text, "RVX", pkg, videoQuery, engine, autoSubmit = false)
        }

        val ytMusicMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:YouTube\s*Music|YT\s*Music|youtube音樂|yt音樂)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$""",
            RegexOption.IGNORE_CASE
        ).find(text)
        if (ytMusicMatch != null) {
            val musicQuery = ytMusicMatch.groupValues[1].trim()
            val pkg = settings.defaultMusicPackage.ifBlank { "com.google.android.apps.youtube.music" }
            val appName = mediaLabelForPackage(pkg, fallback = "YouTube Music")
            return buildMediaCommand(raw, text, appName, pkg, musicQuery, engine, autoSubmit = true)
        }

        val spotifyMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:Spotify|spotify|聲破天)\s*)(?:播放|放|聽|搜尋|找)?\s*(.+)$"""
        ).find(text)
        if (spotifyMatch != null) {
            val mediaQuery = spotifyMatch.groupValues[1].trim()
            return buildMediaCommand(
                raw,
                text,
                "Spotify",
                "com.spotify.music",
                mediaQuery,
                engine,
                false
            )
        }

        val ytMatch = Regex(
            """^(?:(?:打開|開啟|用|在)\s*(?:YouTube|youtube|YT|yt|油管)\s*)(?:播放|觀看|放|看|搜尋|找)?\s*(.+)$"""
        ).find(text)
        if (ytMatch != null) {
            val videoQuery = ytMatch.groupValues[1].trim()
            val pkg = settings.defaultVideoPackage.ifBlank { "com.google.android.youtube" }
            val appName = mediaLabelForPackage(pkg, fallback = "YouTube")
            return buildMediaCommand(
                raw,
                text,
                appName,
                pkg,
                videoQuery,
                engine,
                autoSubmit = false
            )
        }

        val genericVideoMatch = Regex("""^(?:觀看|我想看(?!一下|看)|看影片)\s*(.+?)(?:的影片|影片)?$""").find(text)
        if (genericVideoMatch != null && !text.contains("打開")) {
            val videoQuery = genericVideoMatch.groupValues[1].trim()
            if (videoQuery.isNotEmpty()) {
                val chosenPkg = resolvePreferredVideoPackage(installedApps, settings)
                val appName = mediaLabelForPackage(chosenPkg, fallback = "YouTube")
                return buildMediaCommand(
                    raw,
                    text,
                    appName,
                    chosenPkg,
                    videoQuery,
                    engine,
                    autoSubmit = false
                )
            }
        }

        val genericMusicMatch = Regex("""^(?:播放|放一首|我想聽|聽)\s*(.+?)(?:的歌|音樂)?$""").find(text)
        if (genericMusicMatch != null && !text.contains("打開")) {
            val song = genericMusicMatch.groupValues[1].trim()
            if (song.isNotEmpty()) {
                val chosenPkg = resolvePreferredMusicPackage(installedApps, settings)
                val appName = mediaLabelForPackage(chosenPkg, fallback = "YouTube Music")
                return buildMediaCommand(
                    raw,
                    text,
                    appName,
                    chosenPkg,
                    song,
                    engine,
                    autoSubmit = true
                )
            }
        }
        return null
    }

    private fun resolvePreferredMusicPackage(installedApps: List<InstalledAppInfo>, settings: AppSettings): String {
        if (settings.defaultMusicPackage.isNotBlank()) return settings.defaultMusicPackage
        return resolveInstalledPackage(
            installedApps,
            listOf(
                AppWorkflowRecipes.PKG_RVX_MUSIC,
                AppWorkflowRecipes.PKG_REVANCED_MUSIC,
                AppWorkflowRecipes.PKG_STOCK_YT_MUSIC,
                "com.spotify.music"
            )
        ) ?: AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
    }

    private fun resolvePreferredVideoPackage(installedApps: List<InstalledAppInfo>, settings: AppSettings): String {
        if (settings.defaultVideoPackage.isNotBlank()) return settings.defaultVideoPackage
        return resolveInstalledPackage(
            installedApps,
            listOf(
                AppWorkflowRecipes.PKG_RVX_VIDEO,
                AppWorkflowRecipes.PKG_REVANCED_VIDEO,
                AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
            )
        ) ?: AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
    }

    private fun buildMediaCommand(
        raw: String,
        text: String,
        appName: String,
        packageName: String,
        query: String,
        engine: String,
        autoSubmit: Boolean
    ): ParsedCommand {
        val uiTask = if (autoSubmit) {
            UiAutomationTask(
                targetPackage = packageName,
                autoSubmit = true
            )
        } else {
            null
        }
        return ParsedCommand(
            actionType = CommandActionType.MEDIA_SEARCH,
            rawTranscript = raw,
            cleanedCommand = text,
            targetAppName = appName,
            targetPackage = packageName,
            query = query,
            spokenReply = "正在 $appName 播放搜尋：$query",
            confidence = 0.95,
            sourceEngine = engine,
            uiAutomationTask = uiTask
        )
    }

    private fun resolveInstalledPackage(installedApps: List<InstalledAppInfo>, preferredPackages: List<String>): String? {
        val installedSet = installedApps.map { it.packageName }.toSet()
        return preferredPackages.firstOrNull { it in installedSet }
    }

    private fun mediaLabelForPackage(pkg: String, fallback: String): String = when {
        pkg.contains("rvx") && pkg.contains("music") -> "RVX Music"
        pkg.contains("revanced") && pkg.contains("music") -> "ReVanced Music"
        pkg.contains("rvx") -> "RVX"
        pkg.contains("revanced") -> "ReVanced"
        pkg.contains("spotify") -> "Spotify"
        pkg.contains("youtube.music") -> "YouTube Music"
        else -> fallback
    }
}
