package com.dwyanelin.voiceshortcuts.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceLevelNormalizerTest {

    @Test
    fun `speech recognizer dB below noise floor or non-finite maps to zero`() {
        assertEquals(0f, VoiceLevelNormalizer.fromSpeechRecognizerDb(-2f), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromSpeechRecognizerDb(1.0f), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromSpeechRecognizerDb(Float.NaN), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromSpeechRecognizerDb(Float.NEGATIVE_INFINITY), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromSpeechRecognizerDb(Float.POSITIVE_INFINITY), 0.0001f)
    }

    @Test
    fun `speech recognizer dB scales monotonically and saturates at ceiling`() {
        val low = VoiceLevelNormalizer.fromSpeechRecognizerDb(3.0f)
        val mid = VoiceLevelNormalizer.fromSpeechRecognizerDb(6.0f)
        val high = VoiceLevelNormalizer.fromSpeechRecognizerDb(10.0f)
        val over = VoiceLevelNormalizer.fromSpeechRecognizerDb(14.5f)

        assertTrue(low > 0f)
        assertTrue(mid > low)
        assertTrue(high > mid)
        assertEquals(1.0f, high, 0.0001f)
        assertEquals(1.0f, over, 0.0001f)
    }

    @Test
    fun `pcm rms suppresses quiet room noise and responds perceptually to speech`() {
        assertEquals(0f, VoiceLevelNormalizer.fromPcmRms(0.0), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromPcmRms(-50.0), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromPcmRms(Double.NaN), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromPcmRms(Double.POSITIVE_INFINITY), 0.0001f)
        assertEquals(0f, VoiceLevelNormalizer.fromPcmRms(300.0, speechThresholdRms = 1_100), 0.0001f)

        val thresholdLevel = VoiceLevelNormalizer.fromPcmRms(1_100.0, speechThresholdRms = 1_100)
        val loudLevel = VoiceLevelNormalizer.fromPcmRms(3_500.0, speechThresholdRms = 1_100)
        val peakLevel = VoiceLevelNormalizer.fromPcmRms(9_000.0, speechThresholdRms = 1_100)

        assertTrue("Speech at threshold should visibly animate orb", thresholdLevel in 0.30f..0.55f)
        assertTrue("Louder speech should exceed threshold level", loudLevel > thresholdLevel)
        assertEquals(1.0f, peakLevel, 0.0001f)
    }

    @Test
    fun `pcm rms guards very small custom threshold`() {
        val level = VoiceLevelNormalizer.fromPcmRms(500.0, speechThresholdRms = 10)
        assertTrue(level in 0.5f..1.0f)
    }

    @Test
    fun `smooth rises faster on attack than it decays on release`() {
        val rising = VoiceLevelNormalizer.smooth(previous = 0.2f, target = 0.8f)
        val falling = VoiceLevelNormalizer.smooth(previous = 0.8f, target = 0.2f)

        val riseDelta = rising - 0.2f
        val fallDelta = 0.8f - falling
        assertTrue("Attack should be snappier than release", riseDelta > fallDelta)
        assertEquals(0.47f, rising, 0.001f)
        assertEquals(0.704f, falling, 0.001f)
    }

    @Test
    fun `smooth sanitizes non-finite and out-of-range inputs`() {
        assertEquals(0.45f, VoiceLevelNormalizer.smooth(Float.NaN, 1.5f), 0.001f)
        assertEquals(0.0f, VoiceLevelNormalizer.smooth(-0.4f, Float.NaN), 0.001f)
        assertEquals(0.84f, VoiceLevelNormalizer.smooth(1.8f, -0.5f), 0.001f)
    }
}
