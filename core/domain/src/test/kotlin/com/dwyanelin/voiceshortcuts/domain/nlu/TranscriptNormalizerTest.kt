package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import org.junit.Assert.assertEquals
import org.junit.Test

class TranscriptNormalizerTest {

    @Test
    fun `normalizes diverse Simplified Chinese voice commands into Traditional Chinese before NLU`() {
        val alarm = LocalIntentParser.parse("设明天早上七点半的闹钟提醒我去药局")
        assertEquals(CommandActionType.SET_ALARM, alarm.actionType)
        assertEquals(7, alarm.hour)
        assertEquals(30, alarm.minute)

        val speed = LocalIntentParser.parse("两倍速")
        assertEquals(CommandActionType.MEDIA_PLAYBACK_SPEED, speed.actionType)
        assertEquals("set:2", speed.query)

        val torch = LocalIntentParser.parse("打开手电筒")
        assertEquals(CommandActionType.DEVICE_CONTROL, torch.actionType)
        assertEquals("flashlight_on", torch.query)

        val shopee = LocalIntentParser.parse("虾皮搜索无线耳机")
        assertEquals(CommandActionType.OPEN_APP, shopee.actionType)
        assertEquals("無線耳機", shopee.query)

        val nearby = LocalIntentParser.parse("附近哪里有牛肉面")
        assertEquals(CommandActionType.NAVIGATE, nearby.actionType)
        assertEquals("附近哪裡有牛肉麵", nearby.query)
    }

    @Test
    fun `applies platform ICU converter and corrects Taiwan zh-TW orthographic quirks`() {
        val fakeIcuHansToHant: (String) -> String = { input ->
            input
                .replace("台北", "臺北")
                .replace("哪里", "哪裏")
                .replace("这里", "這裏")
                .replace("泡面", "泡面")
                .replace("周杰伦", "週傑倫")
        }

        assertEquals(
            "導航去台北101",
            TranscriptNormalizer.normalize("导 航 去 台北 101", scriptConverter = fakeIcuHansToHant)
        )
        assertEquals(
            "這裡哪裡有泡麵",
            TranscriptNormalizer.normalize("这里哪里有泡面", scriptConverter = fakeIcuHansToHant)
        )
        assertEquals(
            "播放周杰倫",
            TranscriptNormalizer.normalize("播放周杰伦", scriptConverter = fakeIcuHansToHant)
        )
    }

    @Test
    fun `falls back gracefully when platform converter throws and stays idempotent`() {
        val failingConverter: (String) -> String = { error("ICU ID unavailable") }
        val first = TranscriptNormalizer.normalize("打开 IG 跟 Stacy 说 hello world", scriptConverter = failingConverter)
        assertEquals("打開 IG 跟 Stacy 說 hello world", first)
        assertEquals(first, TranscriptNormalizer.normalize(first))
        assertEquals("", TranscriptNormalizer.normalize("   "))
    }
}
