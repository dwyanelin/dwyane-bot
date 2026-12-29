package com.dwyanelin.voiceshortcuts.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandHistoryEntry
import com.dwyanelin.voiceshortcuts.domain.model.ContactAlias
import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class PreferencesRepository(context: Context) {

    private val appContext = context.applicationContext
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val standardPrefs: SharedPreferences =
        appContext.getSharedPreferences("voice_shortcuts_prefs", Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    private val securePrefs: SharedPreferences by lazy {
        runCatching {
            val masterKey = MasterKey.Builder(appContext)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appContext,
                "voice_shortcuts_secure_prefs",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )
        }.getOrElse {
            appContext.getSharedPreferences("voice_shortcuts_secure_fallback", Context.MODE_PRIVATE)
        }
    }

    fun loadSettings(): AppSettings {
        val raw = standardPrefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        val loaded = runCatching { json.decodeFromString<AppSettings>(raw) }
            .getOrDefault(AppSettings())
        val normalizedModel = GeminiIntentClient.normalizeSelectedModel(loaded.geminiModel)
        return if (loaded.geminiModel == normalizedModel) {
            loaded
        } else {
            loaded.copy(geminiModel = normalizedModel)
        }
    }

    fun saveSettings(settings: AppSettings) {
        standardPrefs.edit()
            .putString(KEY_SETTINGS, json.encodeToString(settings))
            .apply()
    }

    fun loadMacros(): List<VoiceMacro> {
        val raw = standardPrefs.getString(KEY_MACROS, null) ?: return defaultMacros()
        return runCatching { json.decodeFromString<List<VoiceMacro>>(raw) }
            .getOrElse { defaultMacros() }
    }

    fun saveMacros(macros: List<VoiceMacro>) {
        standardPrefs.edit()
            .putString(KEY_MACROS, json.encodeToString(macros))
            .apply()
    }

    fun loadHistory(): List<CommandHistoryEntry> {
        val raw = standardPrefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<CommandHistoryEntry>>(raw) }
            .getOrDefault(emptyList())
    }

    fun appendHistory(entry: CommandHistoryEntry) {
        val updated = (listOf(entry) + loadHistory()).take(HistoryListOperations.MAX_HISTORY_ENTRIES)
        saveHistory(updated)
    }

    fun saveHistory(entries: List<CommandHistoryEntry>) {
        val capped = entries.take(HistoryListOperations.MAX_HISTORY_ENTRIES)
        if (capped.isEmpty()) {
            standardPrefs.edit().remove(KEY_HISTORY).apply()
        } else {
            standardPrefs.edit()
                .putString(KEY_HISTORY, json.encodeToString(capped))
                .apply()
        }
    }

    fun deleteHistoryEntry(entryId: String): DeletedHistoryItem? {
        val (remaining, deleted) = HistoryListOperations.removeEntry(loadHistory(), entryId)
        if (deleted != null) {
            saveHistory(remaining)
        }
        return deleted
    }

    fun restoreHistoryEntry(deleted: DeletedHistoryItem) {
        val restored = HistoryListOperations.restoreEntry(loadHistory(), deleted)
        saveHistory(restored)
    }

    fun clearHistory() {
        standardPrefs.edit().remove(KEY_HISTORY).apply()
    }

    fun getGeminiApiKey(): String = securePrefs.getString(KEY_GEMINI_API_KEY, "")?.trim().orEmpty()

    fun setGeminiApiKey(apiKey: String) {
        securePrefs.edit()
            .putString(KEY_GEMINI_API_KEY, apiKey.trim())
            .apply()
    }

    fun getNotionToken(): String = securePrefs.getString(KEY_NOTION_TOKEN, "")?.trim().orEmpty()

    fun setNotionToken(token: String) {
        securePrefs.edit()
            .putString(KEY_NOTION_TOKEN, token.trim())
            .apply()
    }

    fun loadWebhooks(): List<WebhookShortcut> {
        val raw = standardPrefs.getString(KEY_WEBHOOKS, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<WebhookShortcut>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveWebhooks(webhooks: List<WebhookShortcut>) {
        standardPrefs.edit()
            .putString(KEY_WEBHOOKS, json.encodeToString(webhooks))
            .apply()
    }

    fun loadContactAliases(): List<ContactAlias> {
        val raw = standardPrefs.getString(KEY_CONTACT_ALIASES, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<ContactAlias>>(raw) }
            .getOrDefault(emptyList())
    }

    fun saveContactAliases(aliases: List<ContactAlias>) {
        standardPrefs.edit()
            .putString(KEY_CONTACT_ALIASES, json.encodeToString(aliases))
            .apply()
    }

    companion object {
        private const val KEY_SETTINGS = "app_settings_v1"
        private const val KEY_MACROS = "voice_macros_v1"
        private const val KEY_HISTORY = "command_history_v1"
        private const val KEY_WEBHOOKS = "webhook_shortcuts_v1"
        private const val KEY_CONTACT_ALIASES = "contact_aliases_v1"
        private const val KEY_GEMINI_API_KEY = "gemini_api_key"
        private const val KEY_NOTION_TOKEN = "notion_api_token"

        fun defaultMacros(): List<VoiceMacro> = listOf(
            VoiceMacro(
                id = "macro_commute",
                triggerPhrase = "下班模式",
                targetCommand = "導航去台北車站並開啟 YouTube Music 排行榜音樂",
                description = "自動先在背景播 YouTube Music 排行榜，再切換 Google Maps 導航"
            ),
            VoiceMacro(
                id = "macro_focus_music",
                triggerPhrase = "專注模式",
                targetCommand = "在 YouTube 搜尋 Lo-Fi 專注音樂",
                description = "開啟無干擾工作背景音樂"
            ),
            VoiceMacro(
                id = "macro_ramen_timer",
                triggerPhrase = "泡麵計時",
                targetCommand = "設定 3 分鐘計時器",
                description = "立即啟動系統 3 分鐘倒數計時"
            ),
            VoiceMacro(
                id = "macro_morning_news",
                triggerPhrase = "早安新聞",
                targetCommand = "在 YouTube 搜尋 今日台灣重點新聞直播",
                description = "早晨刷牙洗臉時免手觸播放新聞"
            )
        )
    }
}
