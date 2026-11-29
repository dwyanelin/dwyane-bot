package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.data.GeminiIntentClient
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalIntentParserAndSafetyTest {

    @Test
    fun `parses navigation and nearby search commands`() {
        val nav = LocalIntentParser.parse("請幫我導航去台北101")
        assertEquals(CommandActionType.NAVIGATE, nav.actionType)
        assertEquals("台北101", nav.query)
        assertFalse(SafetyGatePolicy.requiresConfirmation(nav, safetyGateEnabled = true))

        val nearby = LocalIntentParser.parse("附近哪裡有咖啡廳")
        assertEquals(CommandActionType.NAVIGATE, nearby.actionType)
    }

    @Test
    fun `parses youtube and spotify media commands`() {
        val yt = LocalIntentParser.parse("在 YouTube 搜尋周杰倫晴天")
        assertEquals(CommandActionType.MEDIA_SEARCH, yt.actionType)
        assertEquals("com.google.android.youtube", yt.targetPackage)
        assertEquals("周杰倫晴天", yt.query)

        val sp = LocalIntentParser.parse("用 Spotify 播放爵士樂")
        assertEquals(CommandActionType.MEDIA_SEARCH, sp.actionType)
        assertEquals("com.spotify.music", sp.targetPackage)
        assertEquals("爵士樂", sp.query)
    }

    @Test
    fun `resolves taiwanese app aliases and creates accessibility search task`() {
        val lineOpen = LocalIntentParser.parse("幫我打開賴")
        assertEquals(CommandActionType.OPEN_APP, lineOpen.actionType)
        assertEquals("jp.naver.line.android", lineOpen.targetPackage)

        val shopeeSearch = LocalIntentParser.parse("打開蝦皮搜尋無線耳機", nowEpochMs = 1_000L)
        assertEquals(CommandActionType.OPEN_APP, shopeeSearch.actionType)
        assertEquals("com.shopee.tw", shopeeSearch.targetPackage)
        assertNotNull(shopeeSearch.uiAutomationTask)
        assertEquals("無線耳機", shopeeSearch.uiAutomationTask?.searchQuery)
    }

    @Test
    fun `enforces safety confirmation gate for calls and messages`() {
        val call = LocalIntentParser.parse("打電話給媽媽")
        assertEquals(CommandActionType.CALL_PHONE, call.actionType)
        assertEquals(SafetyRiskLevel.CONFIRM_REQUIRED, call.riskLevel)
        assertTrue(SafetyGatePolicy.requiresConfirmation(call, safetyGateEnabled = true))
        assertFalse(SafetyGatePolicy.requiresConfirmation(call, safetyGateEnabled = false))

        val msg = LocalIntentParser.parse("傳LINE給老婆說我下班了")
        assertEquals(CommandActionType.SEND_MESSAGE, msg.actionType)
        assertEquals("老婆", msg.recipient)
        assertEquals("我下班了", msg.messageBody)
        assertTrue(SafetyGatePolicy.requiresConfirmation(msg, safetyGateEnabled = true))
    }

    @Test
    fun `expands enabled voice macro before parsing`() {
        val macros = listOf(
            VoiceMacro(
                id = "1",
                triggerPhrase = "下班模式",
                targetCommand = "導航去台北車站",
                description = "回家"
            )
        )
        val parsed = LocalIntentParser.parse("下班模式", macros = macros)
        assertEquals(CommandActionType.NAVIGATE, parsed.actionType)
        assertEquals("台北車站", parsed.query)
        assertEquals("MACRO", parsed.sourceEngine)
    }

    @Test
    fun `parses structured Gemini API JSON response cleanly`() {
        val rawApiJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      {
                        "text": "```json\n{\"actionType\":\"SET_TIMER\",\"durationSeconds\":180,\"query\":\"泡麵\",\"spokenReply\":\"已設定三分鐘泡麵計時\",\"riskLevel\":\"SAFE\"}\n```"
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val parsed = GeminiIntentClient.parseGeminiHttpResponse(
            rawResponseJson = rawApiJson,
            originalTranscript = "幫我盯一下泡麵三分鐘"
        )
        assertNotNull(parsed)
        assertEquals(CommandActionType.SET_TIMER, parsed?.actionType)
        assertEquals(180, parsed?.durationSeconds)
        assertEquals("GEMINI_AI", parsed?.sourceEngine)
    }
}
