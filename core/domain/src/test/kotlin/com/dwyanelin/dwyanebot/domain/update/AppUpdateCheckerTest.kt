package com.dwyanelin.dwyanebot.domain.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateCheckerTest {

    @Test
    fun `compares semantic versions accurately including multi-digit minor and debug suffixes`() {
        assertTrue(AppUpdateChecker.isNewerVersion("1.0.0", "v1.1.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.1.0-debug", "1.2.0"))
        assertTrue(AppUpdateChecker.isNewerVersion("1.9.0", "v1.10.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "v1.2.0"))
        assertFalse(AppUpdateChecker.isNewerVersion("1.2.0", "v1.1.9"))
    }

    @Test
    fun `parses GitHub Releases latest JSON and selects dwyane-bot apk asset`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "body": "In-app auto update support",
              "assets": [
                {
                  "name": "SHA256SUMS.txt",
                  "browser_download_url": "https://example.com/SHA256SUMS.txt"
                },
                {
                  "name": "dwyane-bot.apk",
                  "browser_download_url": "https://example.com/dwyane-bot.apk"
                }
              ]
            }
        """.trimIndent()

        val update = AppUpdateChecker.parseGitHubReleaseJson(sampleJson, currentVersion = "1.1.0")
        assertNotNull(update)
        assertEquals("1.2.0", update?.latestVersion)
        assertEquals("https://example.com/dwyane-bot.apk", update?.apkDownloadUrl)
        assertTrue(update?.isNewerThanCurrent == true)

        val sameVersion = AppUpdateChecker.parseGitHubReleaseJson(
            sampleJson,
            currentVersion = "1.2.0"
        )
        assertNotNull(sameVersion)
        assertFalse(sameVersion?.isNewerThanCurrent == true)
    }

    @Test
    fun `returns null when release JSON has no apk asset`() {
        val noApkJson = """{"tag_name": "v1.2.0", "assets": []}"""
        assertNull(AppUpdateChecker.parseGitHubReleaseJson(noApkJson, currentVersion = "1.1.0"))
    }

    @Test
    fun `parses GitHub web redirect location fallback cleanly`() {
        val info = AppUpdateChecker.parseRedirectLocationUrl(
            locationHeader = "https://github.com/dwyanelin/dwyane-bot/releases/tag/v1.4.0",
            currentVersion = "1.2.0"
        )
        assertNotNull(info)
        assertEquals("1.4.0", info?.latestVersion)
        assertTrue(info?.isNewerThanCurrent == true)
        assertEquals(
            "https://github.com/dwyanelin/dwyane-bot/releases/download/v1.4.0/dwyane-bot.apk",
            info?.apkDownloadUrl
        )
    }
}
