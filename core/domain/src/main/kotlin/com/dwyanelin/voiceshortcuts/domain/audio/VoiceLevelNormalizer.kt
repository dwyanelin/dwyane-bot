package com.dwyanelin.voiceshortcuts.domain.audio

import kotlin.math.ln
import kotlin.math.pow

/**
 * Pure-Kotlin perceptual audio amplitude normalizer for live voice-orb reactivity.
 * Maps SpeechRecognizer dB callbacks and 16-bit PCM RMS frames into [0f, 1f]
 * with snappy attack and smooth release smoothing.
 */
object VoiceLevelNormalizer {
    private const val SPEECH_DB_FLOOR = 1.0f
    private const val SPEECH_DB_CEILING = 10.0f
    private const val PCM_NOISE_FLOOR_RATIO = 0.30
    private const val PCM_PEAK_MULTIPLIER = 6.5
    private const val MIN_THRESHOLD_RMS = 200.0
    private const val PERCEPTUAL_GAMMA = 0.85

    fun fromSpeechRecognizerDb(rmsDb: Float): Float {
        if (!rmsDb.isFinite() || rmsDb <= SPEECH_DB_FLOOR) return 0f
        val linear = ((rmsDb - SPEECH_DB_FLOOR) / (SPEECH_DB_CEILING - SPEECH_DB_FLOOR))
            .coerceIn(0f, 1f)
        return linear.toDouble().pow(PERCEPTUAL_GAMMA).toFloat().coerceIn(0f, 1f)
    }

    fun fromPcmRms(rms: Double, speechThresholdRms: Int = 1_100): Float {
        if (!rms.isFinite() || rms <= 0.0) return 0f
        val effectiveThreshold = speechThresholdRms.toDouble().coerceAtLeast(MIN_THRESHOLD_RMS)
        val floor = effectiveThreshold * PCM_NOISE_FLOOR_RATIO
        if (rms <= floor) return 0f
        val peak = effectiveThreshold * PCM_PEAK_MULTIPLIER
        val numerator = ln(1.0 + (rms - floor) / floor)
        val denominator = ln(1.0 + (peak - floor) / floor)
        return (numerator / denominator).toFloat().coerceIn(0f, 1f)
    }

    fun smooth(previous: Float, target: Float, attackAlpha: Float = 0.45f, releaseAlpha: Float = 0.16f): Float {
        val safePrev = if (previous.isFinite()) previous.coerceIn(0f, 1f) else 0f
        val safeTarget = if (target.isFinite()) target.coerceIn(0f, 1f) else 0f
        val alpha = if (safeTarget >= safePrev) {
            attackAlpha.coerceIn(0.01f, 1f)
        } else {
            releaseAlpha.coerceIn(0.01f, 1f)
        }
        return (safePrev + (safeTarget - safePrev) * alpha).coerceIn(0f, 1f)
    }
}
