package com.dwyanelin.voiceshortcuts.domain.audio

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
        assertEquals(3_500.0, vad.lastFrameRms, 1.0)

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
    fun `adaptive noise floor preserves quiet base threshold, raises in noisy rooms, and decays back when quiet`() {
        val vad = VoiceActivityBuffer(
            sampleRate = 16_000,
            speechThresholdRms = VoiceActivityBuffer.DEFAULT_BASE_THRESHOLD_RMS,
            minSpeechMs = 200,
            silenceTailMs = 150,
            maxUtteranceMs = 500
        )
        // Quiet room stays at calibrated base threshold (1100 RMS)
        val quietFrame = ShortArray(800) { 200 }
        repeat(10) { assertNull(vad.feedFrame(quietFrame)) }
        assertEquals(1_100.0, vad.effectiveThresholdRms, 0.01)

        // Elevated ambient background (e.g. cafe/AC at 800 RMS) raises effective threshold above 1100
        val ambientNoise = ShortArray(800) { 800 }
        repeat(40) { assertNull(vad.feedFrame(ambientNoise)) }
        assertTrue(
            "Expected elevated adaptive threshold above 1500, got ${vad.effectiveThresholdRms}",
            vad.effectiveThresholdRms > 1_500.0
        )

        // Moderate background chatter below raised threshold does not false-trigger
        val chatterFrame = ShortArray(800) { 1_200 }
        assertNull(vad.feedFrame(chatterFrame))
        assertTrue(!vad.isCurrentlySpeaking)

        // Returning to a quiet room decays threshold back down to calibrated 1100 base
        repeat(35) { assertNull(vad.feedFrame(quietFrame)) }
        assertEquals(1_100.0, vad.effectiveThresholdRms, 0.01)
    }

    @Test
    fun `adapts threshold after sustained cabin noise above base floor and respects static mode`() {
        val adaptiveVad = VoiceActivityBuffer(
            sampleRate = 16_000,
            speechThresholdRms = 1_100,
            minSpeechMs = 200,
            silenceTailMs = 150,
            maxUtteranceMs = 400
        )
        val cabinRumble = ShortArray(800) { 1_350 } // 50ms frame above base 1100
        var captured: ShortArray? = null
        repeat(10) {
            if (captured == null) {
                captured = adaptiveVad.feedFrame(cabinRumble)
            }
        }
        assertNotNull(captured)
        assertTrue(
            "Sustained noise above base floor should elevate threshold, got ${adaptiveVad.effectiveThresholdRms}",
            adaptiveVad.effectiveThresholdRms > 2_000.0
        )
        // Subsequent cabin rumble no longer triggers speech
        assertNull(adaptiveVad.feedFrame(cabinRumble))
        assertTrue(!adaptiveVad.isCurrentlySpeaking)

        // Full reset clears ambient adaptation back to base
        adaptiveVad.reset()
        assertEquals(1_100.0, adaptiveVad.effectiveThresholdRms, 0.01)

        // Static mode keeps threshold fixed regardless of ambient noise
        val staticVad = VoiceActivityBuffer(
            sampleRate = 16_000,
            speechThresholdRms = 1_100,
            adaptiveNoiseFloor = false
        )
        repeat(20) { staticVad.feedFrame(ShortArray(800) { 800 }) }
        assertEquals(1_100.0, staticVad.effectiveThresholdRms, 0.01)
    }
}
