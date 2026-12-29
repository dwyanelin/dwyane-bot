package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo

object AppAliasCatalog {

    val builtInApps: List<InstalledAppInfo> = listOf(
        InstalledAppInfo("LINE", "jp.naver.line.android", listOf("line", "賴", "頼", "line訊息")),
        InstalledAppInfo("YouTube", "com.google.android.youtube", listOf("youtube", "yt", "油管")),
        InstalledAppInfo(
            "RVX (YouTube)",
            "app.rvx.android.youtube",
            listOf("rvx", "rvx youtube", "revanced extended")
        ),
        InstalledAppInfo(
            "ReVanced YouTube",
            "app.revanced.android.youtube",
            listOf("revanced", "revanced youtube")
        ),
        InstalledAppInfo(
            "YouTube Music",
            "com.google.android.apps.youtube.music",
            listOf("youtube music", "yt music", "音樂")
        ),
        InstalledAppInfo(
            "RVX Music",
            "app.rvx.android.apps.youtube.music",
            listOf("rvx music", "rvx音樂", "revanced extended music")
        ),
        InstalledAppInfo(
            "ReVanced Music",
            "app.revanced.android.apps.youtube.music",
            listOf("revanced music", "revanced音樂")
        ),
        InstalledAppInfo(
            "Notion",
            "notion.id",
            listOf("notion", "筆記", "待辦", "todo")
        ),
        InstalledAppInfo(
            "Google Maps",
            "com.google.android.apps.maps",
            listOf("google maps", "地圖", "導航", "google地圖")
        ),
        InstalledAppInfo("Spotify", "com.spotify.music", listOf("spotify", "聲破天")),
        InstalledAppInfo(
            "Instagram",
            "com.instagram.android",
            listOf("instagram", "ig", "哀居")
        ),
        InstalledAppInfo("Threads", "com.instagram.barcelona", listOf("threads", "脆")),
        InstalledAppInfo("Facebook", "com.facebook.katana", listOf("facebook", "fb", "臉書")),
        InstalledAppInfo("Gmail", "com.google.android.gm", listOf("gmail", "信箱", "電子郵件")),
        InstalledAppInfo("Chrome", "com.android.chrome", listOf("chrome", "瀏覽器")),
        InstalledAppInfo("ChatGPT", "com.openai.chatgpt", listOf("chatgpt", "gpt")),
        InstalledAppInfo("Gemini", "com.google.android.apps.bard", listOf("gemini", "雙子星")),
        InstalledAppInfo(
            "Google Calendar",
            "com.google.android.calendar",
            listOf("行事曆", "日曆", "calendar")
        ),
        InstalledAppInfo(
            "Google Keep",
            "com.google.android.keep",
            listOf("keep", "備忘錄", "筆記", "記事本")
        ),
        InstalledAppInfo("Uber", "com.ubercab", listOf("uber", "優步")),
        InstalledAppInfo("Uber Eats", "com.ubercab.eats", listOf("uber eats", "ubereats", "優食")),
        InstalledAppInfo(
            "foodpanda",
            "com.global.foodpanda.android",
            listOf("foodpanda", "熊貓", "外送")
        ),
        InstalledAppInfo("蝦皮購物", "com.shopee.tw", listOf("蝦皮", "蝦皮購物", "shopee")),
        InstalledAppInfo(
            "momo購物網",
            "com.momo.mobile.shoppingv2.android",
            listOf("momo", "momo購物")
        ),
        InstalledAppInfo(
            "55688 台灣大車隊",
            "com.twtaxi.passenger",
            listOf("55688", "台灣大車隊", "計程車", "叫車")
        ),
        InstalledAppInfo("Netflix", "com.netflix.mediaclient", listOf("netflix", "網飛")),
        InstalledAppInfo("WhatsApp", "com.whatsapp", listOf("whatsapp")),
        InstalledAppInfo("Telegram", "org.telegram.messenger", listOf("telegram", "tg", "電報"))
    )

    fun findBestMatch(query: String, installedApps: List<InstalledAppInfo> = emptyList()): InstalledAppInfo? {
        val cleaned = query.trim().lowercase()
        if (cleaned.isEmpty()) return null

        val merged = mergeCatalogWithInstalled(installedApps)

        // 1. Exact name or alias match
        merged.firstOrNull { app ->
            app.appName.lowercase() == cleaned ||
                app.aliases.any { it.lowercase() == cleaned }
        }?.let { return it }

        // 2. Substring match prioritized by longest token match
        return merged
            .mapNotNull { app ->
                val tokens = listOf(app.appName) + app.aliases
                val bestToken = tokens
                    .map { it.lowercase() }
                    .filter { token ->
                        token.length >= 2 && (cleaned.contains(token) || token.contains(cleaned))
                    }
                    .maxByOrNull { it.length }
                if (bestToken != null) app to bestToken.length else null
            }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Enriches genuinely installed device apps with known voice aliases from [builtInApps]
     * without injecting uninstalled catalog entries into the installed-apps list.
     */
    fun enrichInstalledAppsWithAliases(discoveredApps: List<InstalledAppInfo>): List<InstalledAppInfo> {
        if (discoveredApps.isEmpty()) return emptyList()
        val builtInByPkg = builtInApps.associateBy { it.packageName }
        return discoveredApps
            .distinctBy { it.packageName }
            .map { installed ->
                val known = builtInByPkg[installed.packageName]
                if (known == null) {
                    installed
                } else {
                    val combinedAliases = (known.aliases + installed.appName + known.appName + installed.aliases)
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .distinct()
                    installed.copy(
                        appName = known.appName,
                        aliases = combinedAliases
                    )
                }
            }
    }

    fun mergeCatalogWithInstalled(installedApps: List<InstalledAppInfo>): List<InstalledAppInfo> {
        if (installedApps.isEmpty()) return builtInApps
        val byPkg = linkedMapOf<String, InstalledAppInfo>()
        for (builtIn in builtInApps) {
            byPkg[builtIn.packageName] = builtIn
        }
        for (installed in installedApps) {
            val existing = byPkg[installed.packageName]
            if (existing != null) {
                val combinedAliases = (existing.aliases + installed.appName + installed.aliases)
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }
                    .distinct()
                byPkg[installed.packageName] = existing.copy(aliases = combinedAliases)
            } else {
                byPkg[installed.packageName] = installed
            }
        }
        return byPkg.values.toList()
    }

    val knownVideoPackages: Set<String> = setOf(
        "app.rvx.android.youtube",
        "app.revanced.android.youtube",
        "com.google.android.youtube"
    )

    val knownMusicPackages: Set<String> = setOf(
        "app.rvx.android.apps.youtube.music",
        "app.revanced.android.apps.youtube.music",
        "com.google.android.apps.youtube.music",
        "com.spotify.music"
    )

    fun detectInstalledVideoApps(installedApps: List<InstalledAppInfo>): List<InstalledAppInfo> {
        return installedApps.filter { app ->
            val pkg = app.packageName.lowercase()
            val name = app.appName.lowercase()
            val isNotMusic = !pkg.contains("music") && !name.contains("music")
            app.packageName in knownVideoPackages ||
                (isNotMusic && (pkg.contains("youtube") || name.contains("rvx")))
        }
    }

    fun detectInstalledMusicApps(installedApps: List<InstalledAppInfo>): List<InstalledAppInfo> {
        return installedApps.filter { app ->
            app.packageName in knownMusicPackages ||
                app.packageName.contains("youtube.music", ignoreCase = true) ||
                app.appName.contains("rvx music", ignoreCase = true)
        }
    }
}
