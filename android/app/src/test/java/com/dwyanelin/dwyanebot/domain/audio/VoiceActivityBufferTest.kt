package com.dwyanelin.dwyanebot.domain.audio

import com.dwyanelin.dwyanebot.data.GeminiIntentClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceActivityBufferTest {

    @Test
    fun `ignores short impulsive noise clicks below minimum speech duration`() {
        val vad = VoiceActivityBuffer(
            sampleRate = 16_000,
            speechThresholdRms = 1_000,
            minSpeechMs = 450,
            silenceTailMs = 200
        )
        val loudShortFrame = ShortArray(800) { 3_000 } // 50ms pop
        val quietFrame = ShortArray(800) { 100 } // 50ms silence

        assertNull(vad.feedFrame(loudShortFrame))
        repeat(6) {
            assertNull(vad.feedFrame(quietFrame))
        }
    }

    @Test
    fun `captures valid speech utterance with pre-roll and encodes standard 44-byte WAV header`() {
        val vad = VoiceActivityBuffer(
            sampleRate = 16_000,
            speechThresholdRms = 1_000,
            minSpeechMs = 300,
            silenceTailMs = 200,
            preRollMs = 100
        )
        val quietFrame = ShortArray(800) { 100 } // 50ms
        val speechFrame = ShortArray(800) { 3_500 } // 50ms

        // Feed 100ms pre-roll silence
        assertNull(vad.feedFrame(quietFrame))
        assertNull(vad.feedFrame(quietFrame))

        // Feed 400ms speech
        repeat(8) {
            assertNull(vad.feedFrame(speechFrame))
        }

        // Feed 200ms trailing silence -> triggers utterance capture
        var captured: ShortArray? = null
        repeat(5) {
            if (captured == null) {
                captured = vad.feedFrame(quietFrame)
            }
        }

        assertNotNull(captured)
        assertTrue(captured!!.size >= 16_00 * 4)

        val wav = VoiceActivityBuffer.encodePcmToWav(captured, sampleRate = 16_000)
        assertEquals(44 + captured.size * 2, wav.size)
        assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
    }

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
        assertEquals("AQ.Ab8••••••••9012", GeminiIntentClient.maskApiKey("AQ.Ab8FakeTestKey1234569012"))
    }
}
