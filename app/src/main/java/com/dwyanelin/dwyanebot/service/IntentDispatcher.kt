package com.dwyanelin.dwyanebot.service

import android.app.SearchManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.AlarmClock
import android.provider.MediaStore
import android.provider.Settings
import com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.nlu.ExtendedIntentMatchers

class IntentDispatcher(context: Context) {

    private val appContext: Context = context.applicationContext

    fun dispatch(command: ParsedCommand): Boolean {
        return when (command.actionType) {
            CommandActionType.SET_TIMER -> dispatchTimer(command)
            CommandActionType.SET_ALARM -> dispatchAlarm(command)
            CommandActionType.NAVIGATE -> dispatchNavigation(command)
            CommandActionType.MEDIA_SEARCH -> dispatchMediaSearch(command)
            CommandActionType.CALL_PHONE -> dispatchDial(command)
            CommandActionType.SEND_MESSAGE -> dispatchMessage(command)
            CommandActionType.OPEN_CAMERA -> dispatchCamera()
            CommandActionType.SYSTEM_SETTINGS -> dispatchSystemSettings(command)
            CommandActionType.ASK_AI -> dispatchAskAi(command)
            CommandActionType.OPEN_APP -> dispatchOpenApp(command)
            CommandActionType.WEB_SEARCH -> dispatchWebSearch(
                command.query ?: command.cleanedCommand
            )
            CommandActionType.DEVICE_CONTROL -> DeviceControlExecutor(appContext).execute(command)
            CommandActionType.NOTION_WRITE,
            CommandActionType.WEBHOOK -> true
        }
    }

    private fun dispatchTimer(command: ParsedCommand): Boolean {
        val seconds = command.durationSeconds ?: 60
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, command.query ?: "Dwyane 語音計時")
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return startSafely(intent) || dispatchWebSearch("timer $seconds seconds")
    }

    private fun dispatchAlarm(command: ParsedCommand): Boolean {
        val hour = command.hour ?: 7
        val minute = command.minute ?: 0
        val label = command.query?.takeIf { it.isNotBlank() } ?: "Dwyane 語音鬧鐘"
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
        }
        return startSafely(intent)
    }

    private fun dispatchNavigation(command: ParsedCommand): Boolean {
        val destination = Uri.encode(command.query ?: "")
        val isNearbySearch = (command.query ?: "").let {
            it.contains("附近") || it.contains("哪裡")
        }
        val mapsUri = if (isNearbySearch) {
            Uri.parse("geo:0,0?q=$destination")
        } else {
            Uri.parse("google.navigation:q=$destination")
        }
        val mapsIntent = Intent(Intent.ACTION_VIEW, mapsUri).apply {
            setPackage("com.google.android.apps.maps")
        }
        if (startSafely(mapsIntent)) return true

        val browserFallback = Uri.parse(
            "https://www.google.com/maps/search/?api=1&query=$destination"
        )
        return startSafely(Intent(Intent.ACTION_VIEW, browserFallback))
    }

    private fun dispatchMediaSearch(command: ParsedCommand): Boolean {
        val query = command.query ?: command.cleanedCommand
        val encoded = Uri.encode(query)
        val pkg = command.targetPackage.orEmpty()

        if (AppWorkflowRecipes.isModdedYouTubeMusicPackage(pkg)) {
            if (AssistantRuntimeBus.hasPendingMultiStepWorkflow() && launchPackageByName(pkg)) {
                return true
            }
            val ytMusicSearch = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://music.youtube.com/search?q=$encoded")
            ).apply { setPackage(pkg) }
            if (startSafely(ytMusicSearch)) return true
            if (launchPackageByName(pkg)) return true
            return startSafely(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=$encoded"))
            )
        }

        val isYtMusicFamily = pkg == "com.google.android.apps.youtube.music" ||
            pkg.contains("youtube.music")
        if (isYtMusicFamily) {
            if (dispatchDirectMediaPlay(query, pkg)) return true
            val ytMusicSearch = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://music.youtube.com/search?q=$encoded")
            ).apply { setPackage(pkg) }
            if (startSafely(ytMusicSearch)) return true
            return startSafely(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://music.youtube.com/search?q=$encoded"))
            )
        }

        if (pkg == "com.spotify.music") {
            if (dispatchDirectMediaPlay(query, pkg)) return true
            val spotifyIntent = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("spotify:search:$encoded")
            ).apply { setPackage(pkg) }
            if (startSafely(spotifyIntent)) return true
            return startSafely(
                Intent(Intent.ACTION_VIEW, Uri.parse("https://open.spotify.com/search/$encoded"))
            )
        }

        val targetVideoPkg = pkg.ifBlank { "com.google.android.youtube" }
        val ytSearchIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://www.youtube.com/results?search_query=$encoded")
        ).apply { setPackage(targetVideoPkg) }
        if (startSafely(ytSearchIntent)) return true

        return startSafely(
            Intent(
                Intent.ACTION_VIEW,
                Uri.parse("https://www.youtube.com/results?search_query=$encoded")
            )
        )
    }

    private fun dispatchDirectMediaPlay(query: String, packageName: String): Boolean {
        val playIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(MediaStore.EXTRA_MEDIA_FOCUS, "vnd.android.cursor.item/*")
            putExtra(SearchManager.QUERY, query)
            setPackage(packageName)
        }
        return startSafely(playIntent)
    }

    private fun dispatchDial(command: ParsedCommand): Boolean {
        val rawTarget = command.recipient.orEmpty()
        val digits = rawTarget.filter { it.isDigit() || it == '+' }
        val uri = if (digits.length >= 3) {
            Uri.parse("tel:$digits")
        } else {
            Uri.parse("tel:")
        }
        return startSafely(Intent(Intent.ACTION_DIAL, uri))
    }

    private fun dispatchMessage(command: ParsedCommand): Boolean {
        val pkg = command.targetPackage
        if (pkg == AppWorkflowRecipes.PKG_INSTAGRAM) {
            val recipient = command.recipient.orEmpty()
            if (AppWorkflowRecipes.isValidInstagramHandle(recipient)) {
                val handle = recipient.trim().removePrefix("@")
                val igDmIntent = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://ig.me/m/${Uri.encode(handle)}")
                ).apply { setPackage(pkg) }
                if (startSafely(igDmIntent)) return true
            }
            if (launchPackageByName(pkg)) return true
        }
        if (pkg == "jp.naver.line.android") {
            if (AssistantRuntimeBus.hasPendingMultiStepWorkflow() && launchPackageByName(pkg)) {
                return true
            }
            val body = command.messageBody
            if (!body.isNullOrBlank()) {
                val shareLine = Intent(
                    Intent.ACTION_VIEW,
                    Uri.parse("https://line.me/R/msg/text/?${Uri.encode(body)}")
                )
                if (startSafely(shareLine)) return true
            }
            if (launchPackageByName(pkg)) return true
        }

        val smsIntent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:")).apply {
            command.messageBody?.let { putExtra("sms_body", it) }
        }
        return startSafely(smsIntent)
    }

    private fun dispatchCamera(): Boolean {
        val cameraIntent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)
        if (startSafely(cameraIntent)) return true
        return startSafely(Intent(MediaStore.ACTION_IMAGE_CAPTURE))
    }

    private fun dispatchSystemSettings(command: ParsedCommand): Boolean {
        val action = when (command.query) {
            "bluetooth" -> Settings.ACTION_BLUETOOTH_SETTINGS
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS
            else -> Settings.ACTION_WIFI_SETTINGS
        }
        return startSafely(Intent(action))
    }

    private fun dispatchAskAi(command: ParsedCommand): Boolean {
        val pkg = command.targetPackage
        if (pkg != null && launchPackageByName(pkg)) {
            return true
        }
        val prompt = Uri.encode(command.query ?: command.cleanedCommand)
        return startSafely(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://chatgpt.com/?q=$prompt"))
        )
    }

    private fun dispatchOpenApp(command: ParsedCommand): Boolean {
        val pkg = command.targetPackage
        val query = command.query
        if (pkg == AppWorkflowRecipes.PKG_SHOPEE && !query.isNullOrBlank()) {
            if (dispatchShopeeDeepLink(query, command.targetAppName)) return true
        }
        if (pkg == AppWorkflowRecipes.PKG_UBER_EATS && !query.isNullOrBlank()) {
            if (dispatchUberEatsDeepLink(query)) return true
        }
        if (pkg != null && launchPackageByName(pkg)) {
            return true
        }
        val fallbackQuery = listOfNotNull(command.targetAppName, command.query)
            .joinToString(" ")
            .ifBlank { command.cleanedCommand }
        return dispatchWebSearch(fallbackQuery)
    }

    private fun dispatchUberEatsDeepLink(query: String): Boolean {
        val httpsUri = Uri.parse("https://www.ubereats.com/search?q=${Uri.encode(query)}")
        val directHttps = Intent(Intent.ACTION_VIEW, httpsUri).apply {
            setPackage(AppWorkflowRecipes.PKG_UBER_EATS)
        }
        if (startSafely(directHttps)) return true
        if (launchPackageByName(AppWorkflowRecipes.PKG_UBER_EATS)) return true
        return startSafely(Intent(Intent.ACTION_VIEW, httpsUri))
    }

    private fun dispatchShopeeDeepLink(query: String, sortTag: String?): Boolean {
        val encoded = Uri.encode(query)
        val sortParam = when (sortTag) {
            ExtendedIntentMatchers.TAG_SHOPEE_LATEST -> "ctime"
            ExtendedIntentMatchers.TAG_SHOPEE_PRICE_ASC -> "price&order=asc"
            ExtendedIntentMatchers.TAG_SHOPEE_PRICE_DESC -> "price&order=desc"
            ExtendedIntentMatchers.TAG_SHOPEE_RELEVANCY -> "relevancy"
            else -> "sales"
        }
        val httpsUri = Uri.parse("https://shopee.tw/search?keyword=$encoded&sortBy=$sortParam")
        val directHttps = Intent(Intent.ACTION_VIEW, httpsUri).apply {
            setPackage(AppWorkflowRecipes.PKG_SHOPEE)
        }
        if (startSafely(directHttps)) return true

        val schemeUri = Uri.parse("shopee://main/search?keyword=$encoded&sortBy=$sortParam")
        val directScheme = Intent(Intent.ACTION_VIEW, schemeUri).apply {
            setPackage(AppWorkflowRecipes.PKG_SHOPEE)
        }
        if (startSafely(directScheme)) return true

        return startSafely(Intent(Intent.ACTION_VIEW, httpsUri))
    }

    private fun dispatchWebSearch(query: String): Boolean {
        val webSearchIntent = Intent(Intent.ACTION_WEB_SEARCH).apply {
            putExtra(SearchManager.QUERY, query)
        }
        if (startSafely(webSearchIntent)) return true
        val browserUri = Uri.parse("https://www.google.com/search?q=${Uri.encode(query)}")
        return startSafely(Intent(Intent.ACTION_VIEW, browserUri))
    }

    private fun launchPackageByName(packageName: String): Boolean {
        val launchIntent = appContext.packageManager.getLaunchIntentForPackage(packageName)
            ?: return false
        return startSafely(launchIntent)
    }

    private fun startSafely(intent: Intent): Boolean {
        return runCatching {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
