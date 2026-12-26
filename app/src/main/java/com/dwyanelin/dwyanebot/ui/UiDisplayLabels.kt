package com.dwyanelin.dwyanebot.ui

import com.dwyanelin.dwyanebot.domain.model.CommandActionType

/**
 * Maps internal domain enums and engine identifiers to Taiwan Traditional Chinese (zh-TW) UI labels.
 */
object UiDisplayLabels {

    fun actionLabel(actionType: CommandActionType): String = when (actionType) {
        CommandActionType.NAVIGATE -> "地圖導航"
        CommandActionType.MEDIA_SEARCH -> "影音播放"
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
            "MACRO" -> "語音捷徑"
            "WEBHOOK" -> "Webhook 捷徑"
            else -> return sourceEngine
        }
        return if (isMulti) "$baseLabel（多步驟）" else baseLabel
    }
}
