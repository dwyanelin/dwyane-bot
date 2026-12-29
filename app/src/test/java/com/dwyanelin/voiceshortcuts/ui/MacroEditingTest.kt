package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class MacroEditingTest {

    private val sampleMacros = listOf(
        VoiceMacro(
            id = "m1",
            triggerPhrase = "下班模式",
            targetCommand = "導航去租屋並播放 sabrina carpenter",
            description = "自訂語音捷徑",
            enabled = true
        ),
        VoiceMacro(
            id = "m2",
            triggerPhrase = "專注模式",
            targetCommand = "播放 hardstyle",
            description = "自訂語音捷徑",
            enabled = false
        )
    )

    @Test
    fun `updates macro trigger and command in place while preserving order and enabled state`() {
        val updated = updateVoiceMacro(
            macros = sampleMacros,
            targetId = "m2",
            newTriggerPhrase = "  深度專注  ",
            newTargetCommand = "  開啟勿擾並播放 lofi  "
        )

        assertNotNull(updated)
        assertEquals(2, updated!!.size)
        assertEquals(sampleMacros[0], updated[0])
        assertEquals("m2", updated[1].id)
        assertEquals("深度專注", updated[1].triggerPhrase)
        assertEquals("開啟勿擾並播放 lofi", updated[1].targetCommand)
        assertEquals(false, updated[1].enabled)
        assertEquals("自訂語音捷徑", updated[1].description)
    }

    @Test
    fun `rejects blank fields or missing macro id`() {
        assertNull(updateVoiceMacro(sampleMacros, "m1", "   ", "導航回家"))
        assertNull(updateVoiceMacro(sampleMacros, "m1", "回家模式", "   "))
        assertNull(updateVoiceMacro(sampleMacros, "unknown-id", "回家模式", "導航回家"))
    }
}
