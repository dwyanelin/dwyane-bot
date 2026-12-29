package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AssistantStatus
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.model.ThemeMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
    fun speechModelLabelMapsKnownModelsSystemSpeechAndFallback() {
        assertNull(UiDisplayLabels.speechModelLabel(null))
        assertNull(UiDisplayLabels.speechModelLabel("   "))
        assertEquals("系統語音", UiDisplayLabels.speechModelLabel(UiDisplayLabels.SPEECH_MODEL_SYSTEM))
        assertEquals("Gemini Transcribe 1", UiDisplayLabels.speechModelLabel("gemini-transcribe-1"))
        assertEquals("Gemini 3.5 Transcribe", UiDisplayLabels.speechModelLabel("gemini-3.5-transcribe"))
        assertEquals("Gemini 3.5 Flash-Lite", UiDisplayLabels.speechModelLabel("gemini-3.5-flash-lite"))
        assertEquals("Gemini Helium", UiDisplayLabels.speechModelLabel("gemini-helium"))
        assertEquals("gemini-future-2", UiDisplayLabels.speechModelLabel("gemini-future-2"))
    }

    @Test
    fun historySourceLabelCombinesSpeechModelWithMacroOrMultiAndFallsBackForLegacy() {
        assertEquals("Gemini Helium", UiDisplayLabels.historySourceLabel("LOCAL_NLU", "gemini-helium"))
        assertEquals("Gemini Transcribe 1（多步驟）", UiDisplayLabels.historySourceLabel("LOCAL_NLU_MULTI", "gemini-transcribe-1"))
        assertEquals("系統語音 · 自訂捷徑", UiDisplayLabels.historySourceLabel("MACRO", UiDisplayLabels.SPEECH_MODEL_SYSTEM))
        assertEquals("Gemini Helium · 自訂捷徑（多步驟）", UiDisplayLabels.historySourceLabel("MACRO_MULTI", "gemini-helium"))
        assertEquals("本機解析", UiDisplayLabels.historySourceLabel("LOCAL_NLU", null))
        assertEquals("自訂捷徑", UiDisplayLabels.historySourceLabel("MACRO", null))
    }

    @Test
    fun commandSourceBadgeOmitsPlainLocalNluAndDuplicateWebhookLabel() {
        assertNull(UiDisplayLabels.commandSourceBadge("LOCAL_NLU", CommandActionType.NAVIGATE))
        assertNull(UiDisplayLabels.commandSourceBadge("WEBHOOK", CommandActionType.WEBHOOK))
        assertEquals("多步驟", UiDisplayLabels.commandSourceBadge("LOCAL_NLU_MULTI", CommandActionType.NAVIGATE))
        assertEquals("自訂捷徑", UiDisplayLabels.commandSourceBadge("MACRO", CommandActionType.MEDIA_SEARCH))
        assertEquals("自訂捷徑（多步驟）", UiDisplayLabels.commandSourceBadge("MACRO_MULTI", CommandActionType.NAVIGATE))
    }

    @Test
    fun transcriptPlaceholderAdaptsToWakeWordAndAlwaysOnModes() {
        assertEquals(
            "等待語音輸入…（例如：「嘿語音捷徑，導航去台北 101」）",
            UiDisplayLabels.transcriptPlaceholder(ListeningMode.WAKE_WORD, "嘿語音捷徑")
        )
        assertEquals(
            "等待語音輸入…（例如：「導航去台北 101」）",
            UiDisplayLabels.transcriptPlaceholder(ListeningMode.ALWAYS_ON, "嘿語音捷徑")
        )
        assertEquals(
            "等待語音輸入…（例如：「導航去台北 101」）",
            UiDisplayLabels.transcriptPlaceholder(ListeningMode.PUSH_TO_TALK, "嘿語音捷徑")
        )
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

    @Test
    fun allThemeModesMapToLocalizedTaiwanLabelsAndMessages() {
        assertEquals("跟隨系統", UiDisplayLabels.themeModeLabel(ThemeMode.SYSTEM))
        assertEquals("淺色", UiDisplayLabels.themeModeLabel(ThemeMode.LIGHT))
        assertEquals("深色", UiDisplayLabels.themeModeLabel(ThemeMode.DARK))

        assertEquals("已設為跟隨系統主題", UiDisplayLabels.themeModeAppliedMessage(ThemeMode.SYSTEM))
        assertEquals("已切換為淺色模式", UiDisplayLabels.themeModeAppliedMessage(ThemeMode.LIGHT))
        assertEquals("已切換為深色模式", UiDisplayLabels.themeModeAppliedMessage(ThemeMode.DARK))

        ThemeMode.entries.forEach { mode ->
            val label = UiDisplayLabels.themeModeLabel(mode)
            val message = UiDisplayLabels.themeModeAppliedMessage(mode)
            assertTrue(label.isNotBlank() && label != mode.name)
            assertTrue(message.isNotBlank() && message != mode.name)
        }
    }
}
