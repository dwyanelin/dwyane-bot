package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WakeWordDetectorTest {

    @Test
    fun `wake word mode triggers on new default voice shortcuts phrases and strips prefix`() {
        val heyRes = WakeWordDetector.evaluate(
            transcript = "嘿語音捷徑，導航去台北 101",
            mode = ListeningMode.WAKE_WORD
        )
        assertTrue(heyRes.triggered)
        assertEquals("導航去台北 101", heyRes.commandPayload)

        val callRes = WakeWordDetector.evaluate(
            transcript = "呼叫語音捷徑 打開蝦皮",
            mode = ListeningMode.WAKE_WORD
        )
        assertTrue(callRes.triggered)
        assertEquals("打開蝦皮", callRes.commandPayload)
    }

    @Test
    fun `wake word mode triggers on hey dwyane and strips prefix`() {
        val res = WakeWordDetector.evaluate(
            transcript = "嘿 Dwyane，幫我導航去台北101",
            mode = ListeningMode.WAKE_WORD
        )
        assertTrue(res.triggered)
        assertEquals("幫我導航去台北101", res.commandPayload)
    }

    @Test
    fun `wake word mode supports phonetic homophone dwayne without space`() {
        val res = WakeWordDetector.evaluate(
            transcript = "heydwayne打開LINE",
            mode = ListeningMode.WAKE_WORD
        )
        assertTrue(res.triggered)
        assertEquals("打開LINE", res.commandPayload)
    }

    @Test
    fun `wake word alone triggers with empty payload to open follow-up window`() {
        val res = WakeWordDetector.evaluate(
            transcript = "嘿 Dwyane",
            mode = ListeningMode.WAKE_WORD
        )
        assertTrue(res.triggered)
        assertEquals("", res.commandPayload)
    }

    @Test
    fun `wake word mode ignores unrelated background conversation`() {
        val res = WakeWordDetector.evaluate(
            transcript = "今天晚餐要吃什麼",
            mode = ListeningMode.WAKE_WORD
        )
        assertFalse(res.triggered)
    }

    @Test
    fun `always on mode executes directly without wake word`() {
        val res = WakeWordDetector.evaluate(
            transcript = "設定五分鐘計時器",
            mode = ListeningMode.ALWAYS_ON
        )
        assertTrue(res.triggered)
        assertEquals("設定五分鐘計時器", res.commandPayload)
    }

    @Test
    fun `custom wake phrase is honored`() {
        val res = WakeWordDetector.evaluate(
            transcript = "鋼鐵管家 打開蝦皮",
            mode = ListeningMode.WAKE_WORD,
            customWakePhrases = listOf("鋼鐵管家")
        )
        assertTrue(res.triggered)
        assertEquals("打開蝦皮", res.commandPayload)
    }
}
