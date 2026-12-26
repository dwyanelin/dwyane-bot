package com.dwyanelin.dwyanebot.ui

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UiDisplayLabelsTest {

    @Test
    fun allActionTypesMapToNonBlankTaiwanLabels() {
        CommandActionType.entries.forEach { actionType ->
            val label = UiDisplayLabels.actionLabel(actionType)
            assertTrue("Expected non-blank label for $actionType", label.isNotBlank())
            assertFalse("Label should not expose raw enum name $actionType", label == actionType.name)
        }
    }

    @Test
    fun knownEnginesMapToLocalizedLabels() {
        assertEquals("本機解析", UiDisplayLabels.engineLabel("LOCAL_NLU"))
        assertEquals("本機解析（多步驟）", UiDisplayLabels.engineLabel("LOCAL_NLU_MULTI"))
        assertEquals("Gemini AI", UiDisplayLabels.engineLabel("GEMINI_AI"))
        assertEquals("語音捷徑", UiDisplayLabels.engineLabel("MACRO"))
        assertEquals("語音捷徑（多步驟）", UiDisplayLabels.engineLabel("MACRO_MULTI"))
        assertEquals("Webhook 捷徑", UiDisplayLabels.engineLabel("WEBHOOK"))
        assertEquals("CUSTOM_ENGINE", UiDisplayLabels.engineLabel("CUSTOM_ENGINE"))
    }
}
