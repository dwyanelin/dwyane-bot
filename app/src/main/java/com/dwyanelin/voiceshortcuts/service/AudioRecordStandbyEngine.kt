package com.dwyanelin.voiceshortcuts.service

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import androidx.core.content.ContextCompat
import com.dwyanelin.voiceshortcuts.data.AudioTranscriptionResult
import com.dwyanelin.voiceshortcuts.data.GeminiIntentClient
import com.dwyanelin.voiceshortcuts.domain.audio.VoiceActivityBuffer
import com.dwyanelin.voiceshortcuts.domain.audio.VoiceLevelNormalizer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Zero-interrupt continuous audio listener using low-level AudioRecord.
 * Never requests Android AudioFocus so background YouTube / Spotify playback never pauses.
 */
class AudioRecordStandbyEngine(
    private val context: Context,
    private val scope: CoroutineScope,
    private val onTranscriptReady: (transcript: String, usedModel: String) -> Unit,
    private val onStatusUpdate: (String) -> Unit,
    private val isOwnTtsSpeaking: () -> Boolean = { false },
    private val onAudioLevelChanged: (Float) -> Unit = {}
) {
    private var captureJob: Job? = null
    private var activeApiKey: String? = null
    private var activeModel: String? = null
    private var activeVadThresholdRms: Int? = null

    fun isRunningWith(apiKey: String, model: String, vadThresholdRms: Int): Boolean {
        return captureJob?.isActive == true &&
            activeApiKey == apiKey &&
            activeModel == model &&
            activeVadThresholdRms == vadThresholdRms
    }

    fun start(apiKey: String, model: String, vadThresholdRms: Int) {
        stop()
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            onStatusUpdate("尚未授予麥克風權限")
            return
        }

        activeApiKey = apiKey
        activeModel = model
        activeVadThresholdRms = vadThresholdRms
        captureJob = scope.launch(Dispatchers.IO) {
            runCaptureLoop(apiKey = apiKey, model = model, vadThresholdRms = vadThresholdRms)
        }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        activeApiKey = null
        activeModel = null
        activeVadThresholdRms = null
        onAudioLevelChanged(0f)
    }

    @SuppressLint("MissingPermission")
    private suspend fun runCaptureLoop(apiKey: String, model: String, vadThresholdRms: Int) {
        val sampleRate = 16_000
        val minBufBytes = AudioRecord.getMinBufferSize(
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3_200)

        val recorder = createRecorderWithFallback(sampleRate, minBufBytes * 2) ?: run {
            onStatusUpdate("無法初始化底層麥克風錄音器")
            return
        }

        val aec = runCatching {
            if (AcousticEchoCanceler.isAvailable()) {
                AcousticEchoCanceler.create(recorder.audioSessionId)?.apply { enabled = true }
            } else {
                null
            }
        }.getOrNull()

        val ns = runCatching {
            if (NoiseSuppressor.isAvailable()) {
                NoiseSuppressor.create(recorder.audioSessionId)?.apply { enabled = true }
            } else {
                null
            }
        }.getOrNull()

        val vad = VoiceActivityBuffer(
            sampleRate = sampleRate,
            speechThresholdRms = vadThresholdRms,
            adaptiveNoiseFloor = true
        )
        val frameBuffer = ShortArray(800) // 50ms per frame at 16kHz
        var wasSpeaking = false

        try {
            recorder.startRecording()
            onStatusUpdate("零打斷待命中（不暫停 YouTube）— 請直接說話…")
            while (scope.isActive && captureJob?.isActive == true) {
                wasSpeaking = readAndProcessFrame(
                    recorder,
                    frameBuffer,
                    vad,
                    wasSpeaking,
                    sampleRate,
                    apiKey,
                    model
                )
            }
        } finally {
            onAudioLevelChanged(0f)
            runCatching { recorder.stop() }
            runCatching { aec?.release() }
            runCatching { ns?.release() }
            runCatching { recorder.release() }
        }
    }

    private suspend fun readAndProcessFrame(
        recorder: AudioRecord,
        frameBuffer: ShortArray,
        vad: VoiceActivityBuffer,
        wasSpeaking: Boolean,
        sampleRate: Int,
        apiKey: String,
        model: String
    ): Boolean {
        val readCount = recorder.read(frameBuffer, 0, frameBuffer.size)
        if (readCount <= 0) return wasSpeaking

        if (isOwnTtsSpeaking()) {
            if (wasSpeaking || vad.isCurrentlySpeaking) {
                vad.reset()
            }
            onAudioLevelChanged(0f)
            return false
        }

        val utterancePcm = vad.feedFrame(frameBuffer, readCount)
        onAudioLevelChanged(
            VoiceLevelNormalizer.fromPcmRms(
                vad.lastFrameRms,
                vad.effectiveThresholdRms.toInt()
            )
        )
        val speakingNow = vad.isCurrentlySpeaking
        if (speakingNow && !wasSpeaking) {
            onStatusUpdate("偵測到說話中，正在收音…")
        }
        if (utterancePcm != null) {
            onAudioLevelChanged(0f)
            handleCapturedUtterance(utterancePcm, sampleRate, apiKey, model)
            return false
        }
        return speakingNow
    }

    private suspend fun handleCapturedUtterance(utterancePcm: ShortArray, sampleRate: Int, apiKey: String, model: String) {
        val wavBytes = VoiceActivityBuffer.encodePcmToWav(utterancePcm, sampleRate)
        val result = GeminiIntentClient.transcribeAudioWithFallback(
            wavBytes = wavBytes,
            apiKey = apiKey,
            preferredModel = model,
            onModelAttempt = { activeModel, isFallback ->
                val displayModel = GeminiIntentClient.displayName(activeModel)
                val statusMsg = if (isFallback) {
                    "主模型暫時忙碌，已切換至 $displayModel 備援辨識…"
                } else {
                    "收到語音，正在使用 $displayModel 辨識（高負載將自動備援）"
                }
                onStatusUpdate(statusMsg)
            }
        )
        when (result) {
            is AudioTranscriptionResult.Success -> {
                val displayModel = GeminiIntentClient.displayName(result.usedModel)
                onStatusUpdate("已透過 $displayModel 辨識：${result.transcript}")
                onTranscriptReady(result.transcript, result.usedModel)
            }
            is AudioTranscriptionResult.NoiseIgnored -> {
                val displayModel = GeminiIntentClient.displayName(result.usedModel)
                onStatusUpdate("零打斷待命中（$displayModel 已略過背景音）")
            }
            is AudioTranscriptionResult.Failure -> {
                onStatusUpdate("辨識異常：${result.reason}（請確認網路或 API 金鑰）")
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRecorderWithFallback(sampleRate: Int, bufferBytes: Int): AudioRecord? {
        val sources = listOf(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            MediaRecorder.AudioSource.MIC
        )
        for (source in sources) {
            val candidate = runCatching {
                AudioRecord(
                    source,
                    sampleRate,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    bufferBytes
                )
            }.getOrNull()
            if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                return candidate
            }
            runCatching { candidate?.release() }
        }
        return null
    }
}
