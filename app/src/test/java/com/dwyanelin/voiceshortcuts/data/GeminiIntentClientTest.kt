package com.dwyanelin.voiceshortcuts.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
    fun `resolves mutual two-model audio primary and fallback pair between Transcribe 1 and Helium`() {
        assertEquals(
            listOf("gemini-transcribe-1", "gemini-helium"),
            GeminiIntentClient.resolveAudioModelPair("gemini-transcribe-1")
        )
        assertEquals(
            listOf("gemini-helium", "gemini-transcribe-1"),
            GeminiIntentClient.resolveAudioModelPair("gemini-helium")
        )
        assertEquals(
            listOf("gemini-helium", "gemini-transcribe-1"),
            GeminiIntentClient.resolveAudioModelPair("gemini-4-hydrogen")
        )
        assertEquals(
            listOf("gemini-transcribe-1", "gemini-helium"),
            GeminiIntentClient.resolveAudioModelPair("gemini-3.5-transcribe")
        )
        assertEquals(
            listOf("gemini-transcribe-1", "gemini-helium"),
            GeminiIntentClient.resolveAudioModelPair("gemini-3.5-flash-lite")
        )
    }

    @Test
    fun `exposes focused two-model audio lineup, friendly display names, and normalizes legacy selections`() {
        assertEquals(
            listOf("gemini-transcribe-1", "gemini-helium"),
            GeminiIntentClient.supportedModels.map { it.first }
        )
        assertEquals("Gemini Transcribe 1", GeminiIntentClient.displayName("gemini-transcribe-1"))
        assertEquals("Gemini Helium", GeminiIntentClient.displayName("gemini-helium"))
        assertEquals("gemini-future-2", GeminiIntentClient.displayName("gemini-future-2"))
        assertEquals("gemini-helium", GeminiIntentClient.normalizeSelectedModel("gemini-4-hydrogen"))
        assertEquals("gemini-helium", GeminiIntentClient.normalizeSelectedModel("gemini-helium"))
        assertEquals(
            GeminiIntentClient.PRIMARY_AUDIO_MODEL,
            GeminiIntentClient.normalizeSelectedModel("gemini-3.5-transcribe")
        )
        assertEquals(
            GeminiIntentClient.PRIMARY_AUDIO_MODEL,
            GeminiIntentClient.normalizeSelectedModel("gemini-3.5-flash-lite")
        )
        assertEquals(
            GeminiIntentClient.PRIMARY_AUDIO_MODEL,
            GeminiIntentClient.normalizeSelectedModel("unknown-model")
        )
    }

    @Test
    fun `sets minimal thinking level for gemini-helium audio transcription requests`() {
        val heliumPayload = GeminiIntentClient.buildAudioTranscribeJson("AQID", "gemini-helium")
        assertTrue(heliumPayload.contains("\"thinkingConfig\":{\"thinkingLevel\":\"minimal\"}"))

        val transcribePayload = GeminiIntentClient.buildAudioTranscribeJson("AQID", "gemini-transcribe-1")
        assertFalse(transcribePayload.contains("thinkingConfig"))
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
