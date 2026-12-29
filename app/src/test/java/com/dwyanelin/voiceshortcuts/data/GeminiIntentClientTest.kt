package com.dwyanelin.voiceshortcuts.data

import org.junit.Assert.assertEquals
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

        val simplifiedSayJson = """
            {"candidates":[{"content":{"parts":[{"text":"打开IG跟Stacy说雨也太大了吧"}]}}]}
        """.trimIndent()
        assertEquals("打開IG跟Stacy說雨也太大了吧", GeminiIntentClient.parsePlainTextResponse(simplifiedSayJson))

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
    fun `masks API keys safely for read-only verified credential card`() {
        assertEquals("", GeminiIntentClient.maskApiKey(""))
        assertEquals("••••••••", GeminiIntentClient.maskApiKey("shortkey"))
        assertEquals(
            "TEST_K••••••••9012",
            GeminiIntentClient.maskApiKey("TEST_KEY_FAKE_123456789012")
        )
    }
}
