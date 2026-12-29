package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class CompoundCommandPlannerTest {

    @Test
    fun `splits navigation plus youtube music and orders music before navigation`() {
        val steps = CompoundCommandPlanner.plan("導航去租屋並開啟youtube music排行榜音樂")

        assertEquals(2, steps.size)
        // Step 1: YouTube Music runs first in background with delay
        assertEquals(CommandActionType.MEDIA_SEARCH, steps[0].command.actionType)
        assertEquals("com.google.android.apps.youtube.music", steps[0].command.targetPackage)
        assertEquals("排行榜音樂", steps[0].command.query)
        assertEquals(2_800L, steps[0].delayAfterMs)
        assertFalse(
            SafetyGatePolicy.requiresConfirmation(steps[0].command, safetyGateEnabled = true)
        )

        // Step 2: Google Maps Navigation runs last so it stays on screen
        assertEquals(CommandActionType.NAVIGATE, steps[1].command.actionType)
        assertEquals("租屋", steps[1].command.query)
        assertEquals(0L, steps[1].delayAfterMs)
    }

    @Test
    fun `expands compound voice macro and preserves MACRO engine tag`() {
        val macros = listOf(
            VoiceMacro(
                id = "m1",
                triggerPhrase = "下班模式",
                targetCommand = "導航去租屋並開啟 YouTube Music 排行榜音樂",
                description = "下班複合巨集"
            )
        )

        val steps = CompoundCommandPlanner.plan("下班模式", macros = macros)
        assertEquals(2, steps.size)
        assertEquals("MACRO", steps[0].command.sourceEngine)
        assertEquals("MACRO", steps[1].command.sourceEngine)
        assertEquals(CommandActionType.MEDIA_SEARCH, steps[0].command.actionType)
        assertEquals(CommandActionType.NAVIGATE, steps[1].command.actionType)
    }

    @Test
    fun `orders timer first, media second, and navigation last for 3-step command`() {
        val steps = CompoundCommandPlanner.plan(
            "導航去台北101然後打開 YouTube Music 播放爵士樂同時設定 5 分鐘計時器"
        )
        assertEquals(3, steps.size)
        assertEquals(CommandActionType.SET_TIMER, steps[0].command.actionType)
        assertEquals(CommandActionType.MEDIA_SEARCH, steps[1].command.actionType)
        assertEquals(CommandActionType.NAVIGATE, steps[2].command.actionType)
    }

    @Test
    fun `keeps single command intact without false splitting`() {
        val steps = CompoundCommandPlanner.plan("導航去台北101")
        assertEquals(1, steps.size)
        assertEquals(CommandActionType.NAVIGATE, steps[0].command.actionType)
        assertEquals(0L, steps[0].delayAfterMs)
    }
}
