package com.dwyanelin.voiceshortcuts.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri

/**
 * Opens credential acquisition URLs directly in the external Google Chrome app so browser-only
 * portals (such as Notion Integrations) are not hijacked by mobile apps, falling back cleanly to
 * the system default external browser when Chrome is unavailable.
 */
object ExternalBrowserLauncher {

    const val CHROME_PACKAGE = "com.android.chrome"
    const val GEMINI_API_KEY_URL = "https://aistudio.google.com/apikey"
    const val NOTION_INTEGRATIONS_URL = "https://www.notion.so/profile/integrations"

    enum class LaunchOutcome {
        OPENED_CHROME,
        OPENED_FALLBACK_BROWSER,
        NO_BROWSER_FOUND
    }

    fun openUrlInChromeOrBrowser(context: Context, url: String): LaunchOutcome {
        val chromeIntent = buildChromeIntent(url)
        val fallbackIntent = buildFallbackBrowserIntent(url)
        return launchWithFallback(
            launchChrome = { context.startActivity(chromeIntent) },
            launchFallback = { context.startActivity(fallbackIntent) }
        )
    }

    internal fun launchWithFallback(launchChrome: () -> Unit, launchFallback: () -> Unit): LaunchOutcome = try {
        launchChrome()
        LaunchOutcome.OPENED_CHROME
    } catch (_: ActivityNotFoundException) {
        try {
            launchFallback()
            LaunchOutcome.OPENED_FALLBACK_BROWSER
        } catch (_: ActivityNotFoundException) {
            LaunchOutcome.NO_BROWSER_FOUND
        }
    }

    private fun buildChromeIntent(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        setPackage(CHROME_PACKAGE)
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }

    private fun buildFallbackBrowserIntent(url: String): Intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
        addCategory(Intent.CATEGORY_BROWSABLE)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
