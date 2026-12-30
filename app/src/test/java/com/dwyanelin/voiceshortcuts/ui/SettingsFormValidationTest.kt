package com.dwyanelin.voiceshortcuts.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFormValidationTest {

    private val validTodoUrl = "https://www.notion.so/daily-todo-35c46e3e1234567890abcdef12345678"
    private val validIdeaUrl = "https://www.notion.so/ideas-abcdef1234567890abcdef1234567890"

    @Test
    fun notionTargetsDisableSaveWhenEmptyAndUnchanged() {
        val state = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = "",
            ideaDraft = "",
            savedTodo = "",
            savedIdea = ""
        )
        assertFalse(state.canSave)
        assertFalse(state.isSynced)
        assertFalse(state.todo.isInvalid)
        assertFalse(state.idea.isInvalid)
        assertEquals("請先輸入 Notion 目標網址", state.buttonLabel)
    }

    @Test
    fun notionTargetsEnableSaveOnValidDraftAndLockAfterPersisted() {
        val dirty = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = validTodoUrl,
            ideaDraft = "",
            savedTodo = "",
            savedIdea = ""
        )
        assertTrue(dirty.canSave)
        assertFalse(dirty.todo.isSaved)
        assertEquals("已解析目標 ID：35c46e3e…（尚未儲存）", dirty.todo.supportingText)
        assertEquals("儲存 Notion 目標網址", dirty.buttonLabel)

        val saved = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = validTodoUrl,
            ideaDraft = "",
            savedTodo = validTodoUrl,
            savedIdea = ""
        )
        assertFalse(saved.canSave)
        assertTrue(saved.isSynced)
        assertTrue(saved.todo.isSaved)
        assertEquals("已儲存 · 目標 ID：35c46e3e…", saved.todo.supportingText)
        assertEquals("已儲存 Notion 目標網址", saved.buttonLabel)
    }

    @Test
    fun notionTargetsRejectInvalidTodoOrIdeaUrls() {
        val badTodo = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = "https://notion.so/invalid",
            ideaDraft = "",
            savedTodo = "",
            savedIdea = ""
        )
        assertFalse(badTodo.canSave)
        assertTrue(badTodo.todo.isInvalid)
        assertEquals("請確認 Notion 網址格式", badTodo.buttonLabel)

        val badIdea = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = validTodoUrl,
            ideaDraft = "not-a-notion-url",
            savedTodo = validTodoUrl,
            savedIdea = ""
        )
        assertFalse(badIdea.canSave)
        assertTrue(badIdea.idea.isInvalid)
        assertEquals("無法解析 Notion 32 碼 ID，請確認連結完整", badIdea.idea.supportingText)
        assertEquals("請確認 Notion 網址格式", badIdea.buttonLabel)
    }

    @Test
    fun notionTargetsAllowClearingPreviouslySavedUrlsWithClearFeedback() {
        val clearing = SettingsFormValidation.evaluateNotionTargets(
            todoDraft = "",
            ideaDraft = "",
            savedTodo = validTodoUrl,
            savedIdea = validIdeaUrl
        )
        assertTrue(clearing.canSave)
        assertTrue(clearing.isClearingAll)
        assertEquals("清除 Notion 目標網址", clearing.buttonLabel)
        assertEquals("已清除 Notion 目標網址", clearing.savedFeedbackMessage)
    }

    @Test
    fun wakeWordsTrackDirtySavedAndEmptyErrorStates() {
        val synced = SettingsFormValidation.evaluateWakeWords(
            draft = "嘿語音捷徑, 語音捷徑",
            savedPhrases = listOf("嘿語音捷徑", "語音捷徑")
        )
        assertFalse(synced.canSave)
        assertTrue(synced.isSaved)
        assertEquals("已儲存 · 共 2 組喚醒詞", synced.supportingText)
        assertEquals("已儲存喚醒詞", synced.buttonLabel)

        val dirty = SettingsFormValidation.evaluateWakeWords(
            draft = "嘿語音捷徑，語音捷徑，小幫手",
            savedPhrases = listOf("嘿語音捷徑", "語音捷徑")
        )
        assertTrue(dirty.canSave)
        assertFalse(dirty.isSaved)
        assertEquals(listOf("嘿語音捷徑", "語音捷徑", "小幫手"), dirty.parsedPhrases)
        assertEquals("將套用 3 組喚醒詞（尚未儲存）", dirty.supportingText)
        assertEquals("儲存喚醒詞", dirty.buttonLabel)

        val empty = SettingsFormValidation.evaluateWakeWords(
            draft = " , ， ",
            savedPhrases = listOf("嘿語音捷徑")
        )
        assertFalse(empty.canSave)
        assertTrue(empty.isEmptyError)
        assertEquals("請輸入至少一個喚醒詞", empty.buttonLabel)
    }
}
