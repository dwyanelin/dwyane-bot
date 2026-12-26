package com.dwyanelin.dwyanebot.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.dwyanelin.dwyanebot.MainActivity
import com.dwyanelin.dwyanebot.R
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.ListeningMode
import com.dwyanelin.dwyanebot.domain.nlu.WakeWordDetector
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

class VoiceStandbyService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var speechRecognizer: SpeechRecognizer? = null
    private var audioRecordEngine: AudioRecordStandbyEngine? = null
    private var shouldContinueListening = false
    private var isSingleShot = false
    private var isYieldingToMedia = false
    private var awakeWindowUntilMs = 0L

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_STANDBY -> {
                stopStandbyAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SINGLE_SHOT -> {
                isSingleShot = true
                shouldContinueListening = false
                audioRecordEngine?.stop()
                promoteToForeground("正在聆聽單次語音指令…")
                AssistantRuntimeBus.updateStandbyState(true)
                AssistantRuntimeBus.updateActiveEngineLabel("單次即時語音收音")
                startSystemRecognizerCycle(delayMs = 80L)
                return START_NOT_STICKY
            }
            else -> {
                isSingleShot = false
                shouldContinueListening = true
                startAppropriateStandbyEngine()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        shouldContinueListening = false
        mainHandler.removeCallbacksAndMessages(null)
        audioRecordEngine?.stop()
        destroyRecognizer()
        serviceScope.cancel()
        AssistantRuntimeBus.updateStandbyState(false)
        super.onDestroy()
    }

    private fun startAppropriateStandbyEngine() {
        val settings = AssistantRuntimeBus.settings.value
        val apiKey = AssistantRuntimeBus.preferencesRepository.getGeminiApiKey()
        val useZeroInterrupt = settings.zeroInterruptAudioMode && apiKey.isNotBlank()

        AssistantRuntimeBus.updateStandbyState(true)

        if (useZeroInterrupt) {
            destroyRecognizer()
            val label = "零打斷座艙引擎（${settings.geminiModel} · 不暫停 YouTube）"
            AssistantRuntimeBus.updateActiveEngineLabel(label)
            promoteToForeground("零打斷待命中 — 背景播 YouTube 也不中斷")

            val engine = audioRecordEngine ?: AudioRecordStandbyEngine(
                context = this,
                scope = serviceScope,
                onTranscriptReady = { transcript ->
                    mainHandler.post { processRecognizedSpeech(transcript) }
                },
                onStatusUpdate = { statusMsg ->
                    mainHandler.post { AssistantRuntimeBus.updateLiveTranscript(statusMsg) }
                }
            ).also { audioRecordEngine = it }

            engine.start(
                apiKey = apiKey,
                model = settings.geminiModel,
                vadThresholdRms = settings.vadSensitivityRms
            )
        } else {
            audioRecordEngine?.stop()
            isYieldingToMedia = false
            AssistantRuntimeBus.updateActiveEngineLabel(
                systemEngineLabel(settings.autoYieldDuringMediaPlayback, yieldingNow = false)
            )
            AssistantRuntimeBus.updateLiveTranscript(systemReadyMessage(settings.listeningMode))
            promoteToForeground("隨時待命中 — 說出「嘿 Dwyane」即可下達指令")
            startSystemRecognizerCycle(delayMs = 100L)
        }
    }

    private fun stopStandbyAndSelf() {
        shouldContinueListening = false
        isYieldingToMedia = false
        mainHandler.removeCallbacksAndMessages(null)
        audioRecordEngine?.stop()
        destroyRecognizer()
        if (AssistantRuntimeBus.liveTranscript.value == MEDIA_YIELD_MESSAGE) {
            AssistantRuntimeBus.updateLiveTranscript("")
        }
        AssistantRuntimeBus.updateStandbyState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun isMediaCurrentlyPlaying(): Boolean {
        val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        return audioManager?.isMusicActive == true
    }

    private fun systemReadyMessage(mode: ListeningMode): String = when (mode) {
        ListeningMode.ALWAYS_ON -> "本機語音待命中（可正常使用）— 請直接說出指令…"
        else -> "本機語音待命中（可正常使用）— 說「嘿 Dwyane」即可喚醒…"
    }

    private fun systemEngineLabel(autoYield: Boolean, yieldingNow: Boolean): String = when {
        yieldingNow -> "系統語音引擎（影音播放中 · 已自動避讓）"
        autoYield -> "系統語音引擎（播音樂時自動避讓保護）"
        else -> "系統語音引擎（標準模式）"
    }

    private fun restoreReadyStateIfYielded(settings: AppSettings) {
        val currentText = AssistantRuntimeBus.liveTranscript.value
        if (isYieldingToMedia || currentText.isBlank() || currentText == MEDIA_YIELD_MESSAGE) {
            isYieldingToMedia = false
            AssistantRuntimeBus.updateActiveEngineLabel(
                systemEngineLabel(settings.autoYieldDuringMediaPlayback, yieldingNow = false)
            )
            AssistantRuntimeBus.updateLiveTranscript(systemReadyMessage(settings.listeningMode))
        }
    }

    private fun startSystemRecognizerCycle(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!shouldContinueListening && !isSingleShot) return@postDelayed

            if (!isSingleShot && AssistantRuntimeBus.isTtsSpeaking()) {
                scheduleRestartIfActive(700L)
                return@postDelayed
            }

            val settings = AssistantRuntimeBus.settings.value
            if (!isSingleShot && settings.autoYieldDuringMediaPlayback && isMediaCurrentlyPlaying()) {
                destroyRecognizer()
                isYieldingToMedia = true
                AssistantRuntimeBus.updateActiveEngineLabel(
                    systemEngineLabel(autoYield = true, yieldingNow = true)
                )
                AssistantRuntimeBus.updateLiveTranscript(MEDIA_YIELD_MESSAGE)
                scheduleRestartIfActive(2_500L)
                return@postDelayed
            }

            if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                AssistantRuntimeBus.updateLiveTranscript("此裝置尚未啟用 Google 語音辨識服務")
                stopStandbyAndSelf()
                return@postDelayed
            }

            restoreReadyStateIfYielded(settings)
            destroyRecognizer()
            val recognizer = SpeechRecognizer.createSpeechRecognizer(this)
            recognizer.setRecognitionListener(createRecognitionListener())
            speechRecognizer = recognizer

            val recognizerIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "zh-TW")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            runCatching { recognizer.startListening(recognizerIntent) }
                .onFailure { scheduleRestartIfActive(1_200L) }
        }, delayMs)
    }

    private fun createRecognitionListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!isSingleShot) {
                restoreReadyStateIfYielded(AssistantRuntimeBus.settings.value)
            }
        }
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                AssistantRuntimeBus.updateLiveTranscript(partial)
            }
        }

        override fun onResults(results: Bundle?) {
            val topTranscript = results
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()

            if (topTranscript.isNotEmpty()) {
                processRecognizedSpeech(topTranscript)
            }

            if (isSingleShot) {
                isSingleShot = false
                stopStandbyAndSelf()
            } else {
                scheduleRestartIfActive(350L)
            }
        }

        override fun onError(error: Int) {
            if (isSingleShot) {
                isSingleShot = false
                stopStandbyAndSelf()
                return
            }
            val backoff = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1_500L else 450L
            scheduleRestartIfActive(backoff)
        }
    }

    private fun processRecognizedSpeech(transcript: String) {
        val settings = AssistantRuntimeBus.settings.value
        val now = System.currentTimeMillis()
        val effectiveMode = when {
            isSingleShot -> ListeningMode.PUSH_TO_TALK
            now < awakeWindowUntilMs -> ListeningMode.ALWAYS_ON
            else -> settings.listeningMode
        }

        val wakeEval = WakeWordDetector.evaluate(
            transcript = transcript,
            mode = effectiveMode,
            customWakePhrases = settings.wakePhrases
        )

        if (!wakeEval.triggered) {
            return
        }

        triggerHapticTick()
        if (wakeEval.commandPayload.isBlank()) {
            awakeWindowUntilMs = now + 8_000L
            AssistantRuntimeBus.updateLiveTranscript("我在聽，請說指令…")
            AssistantRuntimeBus.speakIfEnabled("請說")
            return
        }

        awakeWindowUntilMs = 0L
        AssistantRuntimeBus.handleCommandTranscript(wakeEval.commandPayload)
    }

    private fun scheduleRestartIfActive(delayMs: Long) {
        if (shouldContinueListening) {
            startSystemRecognizerCycle(delayMs)
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
    }

    private fun triggerHapticTick() {
        runCatching {
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as VibratorManager
                vm.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                getSystemService(Context.VIBRATOR_SERVICE) as Vibrator
            }
            vibrator.vibrate(
                VibrationEffect.createOneShot(45L, VibrationEffect.DEFAULT_AMPLITUDE)
            )
        }
    }

    private fun promoteToForeground(contentText: String) {
        val notification = buildNotification(contentText)
        val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)
    }

    private fun buildNotification(contentText: String): Notification {
        val openIntent = Intent(this, MainActivity::class.java)
        val openPending = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, VoiceStandbyService::class.java).apply {
            action = ACTION_STOP_STANDBY
        }
        val stopPending = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_qs_mic)
            .setContentTitle("Dwyane Bot 語音待命中")
            .setContentText(contentText)
            .setContentIntent(openPending)
            .setOngoing(true)
            .addAction(0, "停止待命", stopPending)
            .build()
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.standby_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.standby_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "dwyane_voice_standby_channel"
        private const val NOTIFICATION_ID = 1008
        private const val MEDIA_YIELD_MESSAGE =
            "偵測到背景影音播放中，已自動避讓不打斷（請改點「單次收音」或下拉快速設定磚觸發）"
        const val ACTION_START_STANDBY = "com.dwyanelin.dwyanebot.START_STANDBY"
        const val ACTION_STOP_STANDBY = "com.dwyanelin.dwyanebot.STOP_STANDBY"
        const val ACTION_SINGLE_SHOT = "com.dwyanelin.dwyanebot.SINGLE_SHOT"

        fun startStandby(context: Context) {
            val intent = Intent(context, VoiceStandbyService::class.java).apply {
                action = ACTION_START_STANDBY
            }
            context.startForegroundService(intent)
        }

        fun startSingleShot(context: Context) {
            val intent = Intent(context, VoiceStandbyService::class.java).apply {
                action = ACTION_SINGLE_SHOT
            }
            context.startForegroundService(intent)
        }

        fun stopStandby(context: Context) {
            val intent = Intent(context, VoiceStandbyService::class.java).apply {
                action = ACTION_STOP_STANDBY
            }
            context.startService(intent)
        }
    }
}
