package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.data.NotionClient

data class NotionUrlFieldState(
    val trimmed: String,
    val extractedId: String?,
    val isInvalid: Boolean,
    val isSaved: Boolean,
    val isDirty: Boolean,
    val supportingText: String
)

data class NotionTargetsFormState(
    val todo: NotionUrlFieldState,
    val idea: NotionUrlFieldState,
    val canSave: Boolean,
    val isClearingAll: Boolean,
    val isSynced: Boolean,
    val buttonLabel: String,
    val savedFeedbackMessage: String
)

data class WakeWordsFormState(
    val parsedPhrases: List<String>,
    val isEmptyError: Boolean,
    val isSaved: Boolean,
    val canSave: Boolean,
    val supportingText: String,
    val buttonLabel: String
)

object SettingsFormValidation {

    fun evaluateNotionTargets(todoDraft: String, ideaDraft: String, savedTodo: String, savedIdea: String): NotionTargetsFormState {
        val todo = evaluateNotionField(
            draft = todoDraft,
            saved = savedTodo,
            emptyHint = "直接貼上 Notion 頁面或資料庫分享連結即可"
        )
        val idea = evaluateNotionField(
            draft = ideaDraft,
            saved = savedIdea,
            emptyHint = "選填，留空則共用 To-Do 目標"
        )
        val hasChanges = todo.isDirty || idea.isDirty
        val hasErrors = todo.isInvalid || idea.isInvalid
        val isClearingAll = hasChanges && todo.trimmed.isEmpty() && idea.trimmed.isEmpty()
        val hasAnySaved = savedTodo.trim().isNotEmpty() || savedIdea.trim().isNotEmpty()
        val canSave = hasChanges && !hasErrors
        val isSynced = !hasChanges && hasAnySaved && !hasErrors

        val buttonLabel = when {
            isClearingAll -> "清除 Notion 目標網址"
            canSave -> "儲存 Notion 目標網址"
            hasErrors -> "請確認 Notion 網址格式"
            hasAnySaved -> "已儲存 Notion 目標網址"
            else -> "請先輸入 Notion 目標網址"
        }
        val feedback = if (isClearingAll) "已清除 Notion 目標網址" else "已儲存 Notion 目標網址"

        return NotionTargetsFormState(
            todo = todo,
            idea = idea,
            canSave = canSave,
            isClearingAll = isClearingAll,
            isSynced = isSynced,
            buttonLabel = buttonLabel,
            savedFeedbackMessage = feedback
        )
    }

    private fun evaluateNotionField(draft: String, saved: String, emptyHint: String): NotionUrlFieldState {
        val trimmed = draft.trim()
        val savedTrimmed = saved.trim()
        val extractedId = NotionClient.extractNotionId(trimmed)
        val isInvalid = trimmed.isNotEmpty() && extractedId == null
        val isDirty = trimmed != savedTrimmed
        val isSaved = trimmed.isNotEmpty() && extractedId != null && !isDirty
        val supportingText = when {
            trimmed.isEmpty() -> emptyHint
            extractedId == null -> "無法解析 Notion 32 碼 ID，請確認連結完整"
            isSaved -> "已儲存 · 目標 ID：${extractedId.take(8)}…"
            else -> "已解析目標 ID：${extractedId.take(8)}…（尚未儲存）"
        }
        return NotionUrlFieldState(
            trimmed = trimmed,
            extractedId = extractedId,
            isInvalid = isInvalid,
            isSaved = isSaved,
            isDirty = isDirty,
            supportingText = supportingText
        )
    }

    fun evaluateWakeWords(draft: String, savedPhrases: List<String>): WakeWordsFormState {
        val parsed = draft.split(",", "，")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val normalizedSaved = savedPhrases
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        val isEmptyError = parsed.isEmpty()
        val hasChanges = parsed != normalizedSaved
        val isSaved = !isEmptyError && !hasChanges
        val canSave = !isEmptyError && hasChanges

        val supportingText = when {
            isEmptyError -> "請至少輸入一個喚醒詞（以逗號分隔）"
            isSaved -> "已儲存 · 共 ${parsed.size} 組喚醒詞"
            else -> "將套用 ${parsed.size} 組喚醒詞（尚未儲存）"
        }
        val buttonLabel = when {
            isEmptyError -> "請輸入至少一個喚醒詞"
            canSave -> "儲存喚醒詞"
            else -> "已儲存喚醒詞"
        }

        return WakeWordsFormState(
            parsedPhrases = parsed,
            isEmptyError = isEmptyError,
            isSaved = isSaved,
            canSave = canSave,
            supportingText = supportingText,
            buttonLabel = buttonLabel
        )
    }
}
