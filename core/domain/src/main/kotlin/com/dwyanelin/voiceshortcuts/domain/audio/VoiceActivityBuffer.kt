package com.dwyanelin.voiceshortcuts.domain.audio

import java.io.ByteArrayOutputStream
import kotlin.math.sqrt

/**
 * Pure-Kotlin lightweight Voice Activity Detection (VAD) and utterance framer
 * operating on 16kHz, 16-bit mono PCM audio frames without grabbing Android AudioFocus.
 */
class VoiceActivityBuffer(
    private val sampleRate: Int = 16_000,
    private val speechThresholdRms: Int = 1_100,
    private val minSpeechMs: Int = 450,
    private val silenceTailMs: Int = 850,
    private val maxUtteranceMs: Int = 7_500,
    private val preRollMs: Int = 300
) {
    private val preRollCapacitySamples = (sampleRate * preRollMs) / 1_000
    private val minSpeechSamples = (sampleRate * minSpeechMs) / 1_000
    private val silenceTailSamples = (sampleRate * silenceTailMs) / 1_000
    private val maxUtteranceSamples = (sampleRate * maxUtteranceMs) / 1_000

    private val preRoll = ArrayDeque<Short>(preRollCapacitySamples + 512)
    private val activeSamples = ArrayList<Short>(sampleRate * 4)

    private var isSpeaking = false
    private var speechSamplesCount = 0
    private var trailingSilenceSamples = 0

    var lastFrameRms: Double = 0.0
        private set

    val isCurrentlySpeaking: Boolean
        get() = isSpeaking

    fun feedFrame(frame: ShortArray, length: Int = frame.size): ShortArray? {
        if (length <= 0) return null
        val rms = computeRms(frame, length)
        lastFrameRms = rms
        val isVoiceFrame = rms >= speechThresholdRms

        if (!isSpeaking) {
            if (isVoiceFrame) {
                isSpeaking = true
                speechSamplesCount = length
                trailingSilenceSamples = 0
                activeSamples.clear()
                activeSamples.addAll(preRoll)
                appendSamples(frame, length)
                preRoll.clear()
            } else {
                appendPreRoll(frame, length)
            }
            return null
        }

        appendSamples(frame, length)
        if (isVoiceFrame) {
            speechSamplesCount += length
            trailingSilenceSamples = 0
        } else {
            trailingSilenceSamples += length
        }

        val reachedSilenceEnd = trailingSilenceSamples >= silenceTailSamples
        val reachedMaxLength = activeSamples.size >= maxUtteranceSamples

        if (reachedSilenceEnd || reachedMaxLength) {
            val captured = if (speechSamplesCount >= minSpeechSamples) {
                activeSamples.toShortArray()
            } else {
                null
            }
            reset()
            return captured
        }

        return null
    }

    fun reset() {
        isSpeaking = false
        speechSamplesCount = 0
        trailingSilenceSamples = 0
        lastFrameRms = 0.0
        activeSamples.clear()
        preRoll.clear()
    }

    private fun appendPreRoll(frame: ShortArray, length: Int) {
        for (i in 0 until length) {
            if (preRoll.size >= preRollCapacitySamples) {
                preRoll.removeFirst()
            }
            preRoll.addLast(frame[i])
        }
    }

    private fun appendSamples(frame: ShortArray, length: Int) {
        for (i in 0 until length) {
            activeSamples.add(frame[i])
        }
    }

    companion object {
        fun computeRms(samples: ShortArray, length: Int = samples.size): Double {
            if (length <= 0) return 0.0
            var sumSq = 0.0
            for (i in 0 until length) {
                val v = samples[i].toDouble()
                sumSq += v * v
            }
            return sqrt(sumSq / length)
        }

        fun encodePcmToWav(pcm: ShortArray, sampleRate: Int = 16_000): ByteArray {
            val dataSize = pcm.size * 2
            val byteRate = sampleRate * 2
            val out = ByteArrayOutputStream(44 + dataSize)

            // RIFF chunk descriptor
            out.write("RIFF".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, 36 + dataSize)
            out.write("WAVE".toByteArray(Charsets.US_ASCII))

            // fmt sub-chunk
            out.write("fmt ".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, 16)
            writeShortLE(out, 1) // PCM
            writeShortLE(out, 1) // Mono
            writeIntLE(out, sampleRate)
            writeIntLE(out, byteRate)
            writeShortLE(out, 2) // Block align
            writeShortLE(out, 16) // Bits per sample

            // data sub-chunk
            out.write("data".toByteArray(Charsets.US_ASCII))
            writeIntLE(out, dataSize)
            for (sample in pcm) {
                writeShortLE(out, sample.toInt())
            }
            return out.toByteArray()
        }

        private fun writeIntLE(out: ByteArrayOutputStream, value: Int) {
            out.write(value and 0xFF)
            out.write((value ushr 8) and 0xFF)
            out.write((value ushr 16) and 0xFF)
            out.write((value ushr 24) and 0xFF)
        }

        private fun writeShortLE(out: ByteArrayOutputStream, value: Int) {
            out.write(value and 0xFF)
            out.write((value ushr 8) and 0xFF)
        }
    }
}
