package com.dwyanelin.dwyanebot.data

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class GeminiIntentClientTest {

    @Test
    fun `parses Gemini plain text audio transcription and filters NONE noise sentinel`() {
        val validJson = """
            {"candidates":[{"content":{"parts":[{"text":" 導航去台北101 "}]}}]}
        """.trimIndent()
        assertEquals("導航去台北101", GeminiIntentClient.parsePlainTextResponse(validJson))

        val simplifiedAndThoughtJson = """
            {
              "candidates":[{
                "content":{
                  "parts":[
                    {"thought":true,"text":"internal reasoning"},
                    {"text":"导 航 到 101。"}
                  ]
                }
              }]
            }
        """.trimIndent()
        assertEquals("導航到101", GeminiIntentClient.parsePlainTextResponse(simplifiedAndThoughtJson))

        val noiseJson = """
            {"candidates":[{"content":{"parts":[{"text":"NONE"}]}}]}
        """.trimIndent()
        assertNull(GeminiIntentClient.parsePlainTextResponse(noiseJson))
    }

    @Test
    fun `resolves official two-model audio primary and previous-gen fallback pair`() {
        assertEquals(
            listOf("gemini-transcribe-1", "gemini-3.5-transcribe"),
            GeminiIntentClient.resolveAudioModelPair("gemini-transcribe-1")
        )
        assertEquals(
            listOf("gemini-3.5-transcribe", "gemini-transcribe-1"),
            GeminiIntentClient.resolveAudioModelPair("gemini-3.5-transcribe")
        )
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-transcribe"),
            GeminiIntentClient.resolveAudioModelPair("gemini-4-hydrogen")
        )
    }

    @Test
    fun `routes text-only NLU away from transcribe-only models`() {
        assertEquals(
            listOf("gemini-3.5-flash-lite", "gemini-4-hydrogen"),
            GeminiIntentClient.resolveTextNluModels("gemini-transcribe-1")
        )
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.5-flash-lite"),
            GeminiIntentClient.resolveTextNluModels("gemini-4-hydrogen")
        )
    }

    @Test
    fun `masks API keys safely for read-only verified credential card`() {
        assertEquals("", GeminiIntentClient.maskApiKey(""))
        assertEquals("••••••••", GeminiIntentClient.maskApiKey("shortkey"))
        assertEquals(
            "TEST_K••••••••9012",
            GeminiIntentClient.maskApiKey("TEST_KEY_FAKE_123456789012")
        )
    }

    @Test
    fun `parses structured Gemini API JSON response cleanly`() {
        val innerJson =
            """{"actionType":"SET_TIMER","durationSeconds":180,"query":"泡麵",""" +
                """"spokenReply":"已設定三分鐘泡麵計時","riskLevel":"SAFE"}"""
        val escaped = innerJson.replace("\"", "\\\"")
        val rawApiJson = """{"candidates":[{"content":{"parts":[{"text":"```json\n$escaped\n```"}]}}]}"""

        val parsed = GeminiIntentClient.parseGeminiHttpResponse(
            rawResponseJson = rawApiJson,
            originalTranscript = "幫我盯一下泡麵三分鐘"
        )
        assertNotNull(parsed)
        assertEquals(CommandActionType.SET_TIMER, parsed?.actionType)
        assertEquals(180, parsed?.durationSeconds)
        assertEquals("GEMINI_AI", parsed?.sourceEngine)

        val noOpInner = """{"actionType":"NO_OP","spokenReply":"","riskLevel":"SAFE"}"""
        val noOpApiJson =
            """{"candidates":[{"content":{"parts":[{"text":"${noOpInner.replace("\"", "\\\"")}"}]}}]}"""
        val noOpParsed = GeminiIntentClient.parseGeminiHttpResponse(
            rawResponseJson = noOpApiJson,
            originalTranscript = "今天晚餐吃什麼好呢"
        )
        assertNotNull(noOpParsed)
        assertEquals(CommandActionType.NO_OP, noOpParsed?.actionType)
        assertEquals("", noOpParsed?.spokenReply)

        val unknownInner = """{"actionType":"UNKNOWN_CHAT","spokenReply":"","riskLevel":"SAFE"}"""
        val unknownApiJson =
            """{"candidates":[{"content":{"parts":[{"text":"${unknownInner.replace("\"", "\\\"")}"}]}}]}"""
        val unknownParsed = GeminiIntentClient.parseGeminiHttpResponse(
            rawResponseJson = unknownApiJson,
            originalTranscript = "隨便聊聊"
        )
        assertEquals(CommandActionType.NO_OP, unknownParsed?.actionType)
    }
}
