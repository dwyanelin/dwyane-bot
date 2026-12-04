package com.dwyanelin.dwyanebot.domain.update

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

data class AppUpdateInfo(
    val latestVersion: String,
    val releaseNotes: String,
    val apkDownloadUrl: String,
    val isNewerThanCurrent: Boolean
)

object AppUpdateChecker {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    fun isNewerVersion(currentVersion: String, remoteTag: String): Boolean {
        val currentParts = parseSemverParts(currentVersion)
        val remoteParts = parseSemverParts(remoteTag)
        val maxLen = maxOf(currentParts.size, remoteParts.size)
        for (idx in 0 until maxLen) {
            val curr = currentParts.getOrElse(idx) { 0 }
            val rem = remoteParts.getOrElse(idx) { 0 }
            if (rem != curr) {
                return rem > curr
            }
        }
        return false
    }

    fun parseGitHubReleaseJson(
        rawJson: String,
        currentVersion: String
    ): AppUpdateInfo? {
        return runCatching {
            val root = json.parseToJsonElement(rawJson).jsonObject
            val tagName = root["tag_name"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (tagName.isEmpty()) return null

            val notes = root["body"]?.jsonPrimitive?.content?.trim().orEmpty()
            val assets = root["assets"]?.jsonArray.orEmpty()
            val apkAsset = assets.firstOrNull { element ->
                val name = element.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                name == "dwyane-bot.apk"
            } ?: assets.firstOrNull { element ->
                val name = element.jsonObject["name"]?.jsonPrimitive?.content.orEmpty()
                name.endsWith(".apk", ignoreCase = true)
            }

            val downloadUrl = apkAsset?.jsonObject
                ?.get("browser_download_url")
                ?.jsonPrimitive?.content
                ?.trim()
                .orEmpty()
            if (downloadUrl.isEmpty()) return null

            val cleanVersion = tagName.removePrefix("v").removePrefix("V")
            AppUpdateInfo(
                latestVersion = cleanVersion,
                releaseNotes = notes,
                apkDownloadUrl = downloadUrl,
                isNewerThanCurrent = isNewerVersion(currentVersion, cleanVersion)
            )
        }.getOrNull()
    }

    fun parseRedirectLocationUrl(
        locationHeader: String,
        currentVersion: String
    ): AppUpdateInfo? {
        val tagSegment = locationHeader.substringAfterLast("/tag/", "").trim()
        if (tagSegment.isEmpty()) return null
        val cleanVersion = tagSegment.removePrefix("v").removePrefix("V")
        return AppUpdateInfo(
            latestVersion = cleanVersion,
            releaseNotes = "",
            apkDownloadUrl = "https://github.com/dwyanelin/dwyane-bot/releases/download/$tagSegment/dwyane-bot.apk",
            isNewerThanCurrent = isNewerVersion(currentVersion, cleanVersion)
        )
    }

    private fun parseSemverParts(version: String): List<Int> {
        val cleaned = version
            .trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("-")
        return cleaned.split(".").map { it.toIntOrNull() ?: 0 }
    }
}
