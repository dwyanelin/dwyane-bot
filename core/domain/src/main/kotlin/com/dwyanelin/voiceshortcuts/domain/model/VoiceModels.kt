package com.dwyanelin.voiceshortcuts.domain.model

import kotlinx.serialization.Serializable

@Serializable
enum class ListeningMode {
    WAKE_WORD,
    ALWAYS_ON,
    PUSH_TO_TALK
}

@Serializable
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class AssistantStatus {
    IDLE,
    STANDBY_LISTENING,
    WAKE_TRIGGERED,
    PROCESSING_INTENT,
    AWAITING_CONFIRMATION,
    EXECUTING,
    ERROR
}

@Serializable
enum class CommandActionType {
    NAVIGATE,
    MEDIA_SEARCH,
    MEDIA_PLAYBACK_SPEED,
    SET_TIMER,
    SET_ALARM,
    OPEN_APP,
    SEND_MESSAGE,
    CALL_PHONE,
    WEB_SEARCH,
    ASK_AI,
    OPEN_CAMERA,
    SYSTEM_SETTINGS,
    NOTION_WRITE,
    DEVICE_CONTROL,
    WEBHOOK,
    NO_OP
}

@Serializable
enum class SafetyRiskLevel {
    SAFE,
    CONFIRM_REQUIRED
}

@Serializable
data class UiAutomationTask(
    val targetPackage: String,
    val searchQuery: String? = null,
    val inputText: String? = null,
    val autoSubmit: Boolean = false,
    val expiresAtEpochMs: Long = 0L
)

@Serializable
data class ParsedCommand(
    val actionType: CommandActionType,
    val rawTranscript: String,
    val cleanedCommand: String,
    val targetAppName: String? = null,
    val targetPackage: String? = null,
    val query: String? = null,
    val recipient: String? = null,
    val messageBody: String? = null,
    val hour: Int? = null,
    val minute: Int? = null,
    val durationSeconds: Int? = null,
    val spokenReply: String,
    val confidence: Double = 0.9,
    val riskLevel: SafetyRiskLevel = SafetyRiskLevel.SAFE,
    val sourceEngine: String = "LOCAL_NLU",
    val speechModel: String? = null,
    val uiAutomationTask: UiAutomationTask? = null
)

@Serializable
data class VoiceMacro(
    val id: String,
    val triggerPhrase: String,
    val targetCommand: String,
    val description: String,
    val enabled: Boolean = true
)

@Serializable
data class CommandHistoryEntry(
    val id: String,
    val timestampEpochMs: Long,
    val rawTranscript: String,
    val resolvedSummary: String,
    val actionType: CommandActionType,
    val sourceEngine: String,
    val latencyMs: Long,
    val succeeded: Boolean,
    val speechModel: String? = null,
    val stepActionTypes: List<CommandActionType> = emptyList()
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String,
    val aliases: List<String> = emptyList()
)

@Serializable
data class ContactAlias(
    val id: String,
    val spokenName: String,
    val instagramHandle: String = "",
    val lineDisplayName: String = ""
)

@Serializable
data class WebhookShortcut(
    val id: String,
    val triggerPhrase: String,
    val url: String,
    val httpMethod: String = "POST",
    val bearerToken: String = "",
    val jsonBody: String = "",
    val enabled: Boolean = true
)

@Serializable
data class AppSettings(
    val wakePhrases: List<String> = listOf(
        "嘿語音捷徑",
        "呼叫語音捷徑",
        "嘿小助手",
        "呼叫小助手"
    ),
    val listeningMode: ListeningMode = ListeningMode.WAKE_WORD,
    val ttsEnabled: Boolean = true,
    val safetyConfirmationEnabled: Boolean = true,
    val autoAccessibilityEnabled: Boolean = false,
    val keepScreenAwakeInForeground: Boolean = false,
    val zeroInterruptAudioMode: Boolean = true,
    val autoYieldDuringMediaPlayback: Boolean = true,
    val vadSensitivityRms: Int = 1100,
    val geminiModel: String = "gemini-transcribe-1",
    val defaultVideoPackage: String = "",
    val defaultMusicPackage: String = "",
    val notionTodoTarget: String = "",
    val notionIdeaTarget: String = "",
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false
)
