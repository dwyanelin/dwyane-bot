package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AssistantStatus
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.model.ThemeMode

/**
 * Distinct live visual states for the Command Center voice orb and app bar readiness indicator.
 */
enum class CockpitOrbState {
    IDLE,
    STANDBY,
    YIELDING,
    SINGLE_SHOT,
    PROCESSING,
    SAFETY_COUNTDOWN,
    EXECUTING
}

/**
 * Maps internal domain enums, engine identifiers, and runtime states to Taiwan Traditional Chinese (zh-TW) UI models.
 */
object UiDisplayLabels {

    const val SPEECH_MODEL_SYSTEM = "SYSTEM_SPEECH"

    fun speechModelLabel(speechModel: String?): String? {
        val trimmed = speechModel?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return when (trimmed) {
            SPEECH_MODEL_SYSTEM -> "系統語音"
            "gemini-transcribe-1" -> "Gemini Transcribe 1"
            "gemini-3.5-transcribe" -> "Gemini 3.5 Transcribe"
            "gemini-3.5-flash-lite" -> "Gemini 3.5 Flash-Lite"
            "gemini-helium" -> "Gemini Helium"
            else -> trimmed
        }
    }

    fun historySourceLabel(sourceEngine: String, speechModel: String?): String {
        val modelLabel = speechModelLabel(speechModel) ?: return engineLabel(sourceEngine)
        val isMulti = sourceEngine.endsWith("_MULTI")
        val baseKey = if (isMulti) sourceEngine.removeSuffix("_MULTI") else sourceEngine
        val suffix = when (baseKey) {
            "MACRO" -> if (isMulti) " · 自訂捷徑（多步驟）" else " · 自訂捷徑"
            "WEBHOOK" -> " · Webhook 捷徑"
            else -> if (isMulti) "（多步驟）" else ""
        }
        return "$modelLabel$suffix"
    }

    fun actionLabel(actionType: CommandActionType): String = when (actionType) {
        CommandActionType.NAVIGATE -> "地圖導航"
        CommandActionType.MEDIA_SEARCH -> "影音播放"
        CommandActionType.MEDIA_PLAYBACK_SPEED -> "調整播放速度"
        CommandActionType.SET_TIMER -> "計時器"
        CommandActionType.SET_ALARM -> "鬧鐘"
        CommandActionType.OPEN_APP -> "開啟應用程式"
        CommandActionType.SEND_MESSAGE -> "傳送訊息"
        CommandActionType.CALL_PHONE -> "撥打電話"
        CommandActionType.WEB_SEARCH -> "網頁搜尋"
        CommandActionType.ASK_AI -> "詢問 AI"
        CommandActionType.OPEN_CAMERA -> "開啟相機"
        CommandActionType.SYSTEM_SETTINGS -> "系統設定"
        CommandActionType.NOTION_WRITE -> "寫入 Notion"
        CommandActionType.DEVICE_CONTROL -> "裝置控制"
        CommandActionType.WEBHOOK -> "Webhook 捷徑"
        CommandActionType.NO_OP -> "無操作"
    }

    fun engineLabel(sourceEngine: String): String {
        val isMulti = sourceEngine.endsWith("_MULTI")
        val baseKey = if (isMulti) sourceEngine.removeSuffix("_MULTI") else sourceEngine
        val baseLabel = when (baseKey) {
            "LOCAL_NLU" -> "本機解析"
            "GEMINI_AI" -> "Gemini AI"
            "MACRO" -> "自訂捷徑"
            "WEBHOOK" -> "Webhook 捷徑"
            else -> return sourceEngine
        }
        return if (isMulti) "$baseLabel（多步驟）" else baseLabel
    }

    /**
     * Returns an optional secondary source badge for the Command Center card.
     * Omits plain `LOCAL_NLU` (since all parsing is local) and avoids duplicating [actionLabel].
     */
    fun commandSourceBadge(sourceEngine: String, actionType: CommandActionType): String? {
        val badge = when (sourceEngine) {
            "LOCAL_NLU" -> null
            "LOCAL_NLU_MULTI" -> "多步驟"
            "MACRO" -> "自訂捷徑"
            "MACRO_MULTI" -> "自訂捷徑（多步驟）"
            "WEBHOOK" -> "Webhook 捷徑"
            else -> engineLabel(sourceEngine)
        } ?: return null
        return badge.takeIf { it != actionLabel(actionType) }
    }

    fun transcriptPlaceholder(listeningMode: ListeningMode, primaryWakePhrase: String? = null): String {
        if (listeningMode == ListeningMode.WAKE_WORD) {
            val wake = primaryWakePhrase?.trim().orEmpty().ifEmpty { "嘿語音捷徑" }
            return "等待語音輸入…（例如：「$wake，導航去台北 101」）"
        }
        return "等待語音輸入…（例如：「導航去台北 101」）"
    }

    fun resolveOrbState(
        status: AssistantStatus,
        isStandbyActive: Boolean,
        activeEngineLabel: String,
        hasPendingConfirmation: Boolean
    ): CockpitOrbState = when {
        hasPendingConfirmation || status == AssistantStatus.AWAITING_CONFIRMATION ->
            CockpitOrbState.SAFETY_COUNTDOWN
        status == AssistantStatus.EXECUTING -> CockpitOrbState.EXECUTING
        status == AssistantStatus.PROCESSING_INTENT -> CockpitOrbState.PROCESSING
        isStandbyActive && activeEngineLabel.contains("單次") -> CockpitOrbState.SINGLE_SHOT
        isStandbyActive && isEngineActivelyYielding(activeEngineLabel) -> CockpitOrbState.YIELDING
        isStandbyActive -> CockpitOrbState.STANDBY
        else -> CockpitOrbState.IDLE
    }

    private fun isEngineActivelyYielding(activeEngineLabel: String): Boolean =
        activeEngineLabel.contains("已自動避讓") || activeEngineLabel.contains("外放自動避讓")

    fun statusPillLabel(orbState: CockpitOrbState): String = when (orbState) {
        CockpitOrbState.IDLE -> "待命未啟動"
        CockpitOrbState.STANDBY -> "背景待命中"
        CockpitOrbState.YIELDING -> "自動避讓中"
        CockpitOrbState.SINGLE_SHOT -> "單次聆聽中"
        CockpitOrbState.PROCESSING -> "語意解析中"
        CockpitOrbState.SAFETY_COUNTDOWN -> "安全倒數中"
        CockpitOrbState.EXECUTING -> "執行任務中"
    }

    fun themeModeLabel(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "跟隨系統"
        ThemeMode.LIGHT -> "淺色"
        ThemeMode.DARK -> "深色"
    }

    fun themeModeAppliedMessage(mode: ThemeMode): String = when (mode) {
        ThemeMode.SYSTEM -> "已設為跟隨系統主題"
        ThemeMode.LIGHT -> "已切換為淺色模式"
        ThemeMode.DARK -> "已切換為深色模式"
    }
}
