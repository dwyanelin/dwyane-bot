package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AssistantStatus
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType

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
}
