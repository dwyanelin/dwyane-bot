package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AssistantStatus
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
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
        assertEquals("自訂捷徑", UiDisplayLabels.engineLabel("MACRO"))
        assertEquals("自訂捷徑（多步驟）", UiDisplayLabels.engineLabel("MACRO_MULTI"))
        assertEquals("Webhook 捷徑", UiDisplayLabels.engineLabel("WEBHOOK"))
        assertEquals("CUSTOM_ENGINE", UiDisplayLabels.engineLabel("CUSTOM_ENGINE"))
    }

    @Test
    fun resolveOrbStateCoversAllSevenLiveCockpitStates() {
        assertEquals(
            CockpitOrbState.IDLE,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.IDLE,
                isStandbyActive = false,
                activeEngineLabel = "尚未啟動待命",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.STANDBY,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.STANDBY_LISTENING,
                isStandbyActive = true,
                activeEngineLabel = "系統語音引擎（播音樂時自動避讓保護）",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.YIELDING,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.STANDBY_LISTENING,
                isStandbyActive = true,
                activeEngineLabel = "系統語音引擎（影音播放中 · 已自動避讓）",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.YIELDING,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.STANDBY_LISTENING,
                isStandbyActive = true,
                activeEngineLabel = "零打斷座艙引擎（gemini-transcribe-1 · 喇叭外放自動避讓）",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.SINGLE_SHOT,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.STANDBY_LISTENING,
                isStandbyActive = true,
                activeEngineLabel = "單次即時語音收音",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.PROCESSING,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.PROCESSING_INTENT,
                isStandbyActive = true,
                activeEngineLabel = "系統語音引擎",
                hasPendingConfirmation = false
            )
        )
        assertEquals(
            CockpitOrbState.SAFETY_COUNTDOWN,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.STANDBY_LISTENING,
                isStandbyActive = true,
                activeEngineLabel = "系統語音引擎",
                hasPendingConfirmation = true
            )
        )
        assertEquals(
            CockpitOrbState.EXECUTING,
            UiDisplayLabels.resolveOrbState(
                status = AssistantStatus.EXECUTING,
                isStandbyActive = false,
                activeEngineLabel = "尚未啟動待命",
                hasPendingConfirmation = false
            )
        )
    }

    @Test
    fun allCockpitOrbStatesMapToLocalizedStatusPillLabels() {
        CockpitOrbState.entries.forEach { state ->
            val label = UiDisplayLabels.statusPillLabel(state)
            assertTrue("Expected non-blank status pill label for $state", label.isNotBlank())
            assertFalse("Label should not expose raw enum name $state", label == state.name)
        }
    }
}
