package com.dwyanelin.voiceshortcuts.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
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
import com.dwyanelin.voiceshortcuts.MainActivity
import com.dwyanelin.voiceshortcuts.R
import com.dwyanelin.voiceshortcuts.data.GeminiIntentClient
import com.dwyanelin.voiceshortcuts.domain.audio.MediaOutputRoute
import com.dwyanelin.voiceshortcuts.domain.audio.VoiceActivityBuffer
import com.dwyanelin.voiceshortcuts.domain.audio.VoiceLevelNormalizer
import com.dwyanelin.voiceshortcuts.domain.audio.ZeroInterruptCaptureAction
import com.dwyanelin.voiceshortcuts.domain.audio.ZeroInterruptRoutingPolicy
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.nlu.WakeWordDetector
import com.dwyanelin.voiceshortcuts.ui.UiDisplayLabels
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class VoiceStandbyService : Service() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var mediaAudioRouteMonitor: MediaAudioRouteMonitor
    private var speechRecognizer: SpeechRecognizer? = null
    private var audioRecordEngine: AudioRecordStandbyEngine? = null
    private val sessionState = StandbySessionState()
    private var isYieldingToMedia = false
    private var isZeroInterruptModeActive = false
    private var isZeroInterruptYieldingToSpeaker = false
    private var lastNotificationText: String? = null
    private var awakeWindowUntilMs = 0L

    private val resumeStandbyRunnable = Runnable {
        if (sessionState.shouldContinueListening && !sessionState.isSingleShot) {
            startAppropriateStandbyEngine(preserveTranscript = true)
        }
    }

    private val zeroInterruptResumeRunnable = Runnable {
        if (sessionState.shouldContinueListening && isZeroInterruptModeActive) {
            reconcileZeroInterruptRouting(allowImmediateResume = true)
        }
    }

    private val zeroInterruptReconcileRunnable = Runnable {
        if (sessionState.shouldContinueListening && isZeroInterruptModeActive) {
            reconcileZeroInterruptRouting(allowImmediateResume = false)
            schedulePeriodicZeroInterruptReconcile()
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        mediaAudioRouteMonitor = MediaAudioRouteMonitor(this)
        ensureNotificationChannel()
        observeListeningModeChanges()
    }

    private fun observeListeningModeChanges() {
        serviceScope.launch {
            AssistantRuntimeBus.settings
                .map { it.listeningMode to UiDisplayLabels.primaryWakePhrase(it.wakePhrases) }
                .distinctUntilChanged()
                .drop(1)
                .collect {
                    if (!sessionState.shouldContinueListening || sessionState.isSingleShot) return@collect
                    refreshActiveModePresentation()
                }
        }
    }

    private fun refreshActiveModePresentation() {
        val settings = AssistantRuntimeBus.settings.value
        if (isZeroInterruptModeActive) {
            reconcileZeroInterruptRouting(allowImmediateResume = false)
            return
        }
        val primaryWake = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases)
        promoteToForegroundIfChanged(
            UiDisplayLabels.systemStandbyNotificationText(
                mode = settings.listeningMode,
                primaryWakePhrase = primaryWake,
                yieldingToMedia = isYieldingToMedia
            )
        )
        if (!isYieldingToMedia) {
            val currentTranscript = AssistantRuntimeBus.liveTranscript.value
            if (currentTranscript.isBlank() || currentTranscript.startsWith(SYSTEM_READY_PREFIX)) {
                AssistantRuntimeBus.updateLiveTranscript(
                    UiDisplayLabels.systemReadyTranscript(settings.listeningMode, primaryWake)
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_STANDBY -> {
                stopStandbyAndSelf()
                return START_NOT_STICKY
            }
            ACTION_SINGLE_SHOT -> {
                mainHandler.removeCallbacks(resumeStandbyRunnable)
                sessionState.onStartSingleShot()
                stopZeroInterruptOrchestration()
                promoteToForeground("正在聆聽單次語音指令…")
                AssistantRuntimeBus.updateStandbyState(true)
                AssistantRuntimeBus.updateActiveEngineLabel("單次即時語音收音")
                startSystemRecognizerCycle(delayMs = 80L)
                return if (sessionState.resumeStandbyAfterSingleShot) START_STICKY else START_NOT_STICKY
            }
            else -> {
                mainHandler.removeCallbacks(resumeStandbyRunnable)
                sessionState.onStartStandby()
                startAppropriateStandbyEngine()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        sessionState.onStopAll()
        stopZeroInterruptOrchestration()
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        serviceScope.cancel()
        AssistantRuntimeBus.updateStandbyState(false)
        super.onDestroy()
    }

    private fun startAppropriateStandbyEngine(preserveTranscript: Boolean = false) {
        val settings = AssistantRuntimeBus.settings.value
        val apiKey = AssistantRuntimeBus.preferencesRepository.getGeminiApiKey()
        val useZeroInterrupt = settings.zeroInterruptAudioMode && apiKey.isNotBlank()

        AssistantRuntimeBus.updateStandbyState(true)

        if (useZeroInterrupt) {
            destroyRecognizer()
            isYieldingToMedia = false
            isZeroInterruptModeActive = true
            isZeroInterruptYieldingToSpeaker = false
            mediaAudioRouteMonitor.startObserving(mainHandler) {
                if (sessionState.shouldContinueListening && isZeroInterruptModeActive) {
                    reconcileZeroInterruptRouting(allowImmediateResume = false)
                }
            }
            reconcileZeroInterruptRouting(allowImmediateResume = true)
            schedulePeriodicZeroInterruptReconcile()
        } else {
            stopZeroInterruptOrchestration()
            isYieldingToMedia = false
            val primaryWake = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases)
            AssistantRuntimeBus.updateActiveEngineLabel(
                systemEngineLabel(yieldingNow = false)
            )
            if (!preserveTranscript) {
                AssistantRuntimeBus.updateLiveTranscript(
                    UiDisplayLabels.systemReadyTranscript(settings.listeningMode, primaryWake)
                )
            }
            promoteToForeground(
                UiDisplayLabels.systemStandbyNotificationText(
                    mode = settings.listeningMode,
                    primaryWakePhrase = primaryWake,
                    yieldingToMedia = false
                )
            )
            startSystemRecognizerCycle(delayMs = 100L)
        }
    }

    private fun stopZeroInterruptOrchestration() {
        isZeroInterruptModeActive = false
        isZeroInterruptYieldingToSpeaker = false
        mainHandler.removeCallbacks(zeroInterruptResumeRunnable)
        mainHandler.removeCallbacks(zeroInterruptReconcileRunnable)
        if (::mediaAudioRouteMonitor.isInitialized) {
            mediaAudioRouteMonitor.stopObserving()
        }
        audioRecordEngine?.stop()
        AssistantRuntimeBus.resetLiveAudioLevel()
    }

    private fun schedulePeriodicZeroInterruptReconcile() {
        mainHandler.removeCallbacks(zeroInterruptReconcileRunnable)
        mainHandler.postDelayed(zeroInterruptReconcileRunnable, ZERO_INTERRUPT_RECONCILE_MS)
    }

    private fun reconcileZeroInterruptRouting(allowImmediateResume: Boolean) {
        val settings = AssistantRuntimeBus.settings.value
        val apiKey = AssistantRuntimeBus.preferencesRepository.getGeminiApiKey()
        if (!settings.zeroInterruptAudioMode || apiKey.isBlank()) {
            startAppropriateStandbyEngine()
            return
        }

        val decision = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = mediaAudioRouteMonitor.isMediaCurrentlyPlaying(),
            outputRoute = mediaAudioRouteMonitor.currentMediaOutputRoute(),
            isOwnTtsSpeaking = AssistantRuntimeBus.isTtsSpeaking()
        )

        val primaryWake = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases)
        when (decision.action) {
            ZeroInterruptCaptureAction.PAUSE_FOR_OWN_TTS -> {
                mainHandler.removeCallbacks(zeroInterruptResumeRunnable)
                if (lastNotificationText == null) {
                    promoteToForegroundIfChanged(
                        UiDisplayLabels.zeroInterruptStandbyNotificationText(
                            mode = settings.listeningMode,
                            primaryWakePhrase = primaryWake
                        )
                    )
                }
            }
            ZeroInterruptCaptureAction.YIELD_FOR_SPEAKER_MEDIA -> {
                mainHandler.removeCallbacks(zeroInterruptResumeRunnable)
                audioRecordEngine?.stop()
                AssistantRuntimeBus.resetLiveAudioLevel()
                isZeroInterruptYieldingToSpeaker = true
                val displayModel = GeminiIntentClient.displayName(settings.geminiModel)
                AssistantRuntimeBus.updateActiveEngineLabel(
                    "零打斷座艙引擎（$displayModel · 喇叭外放自動避讓）"
                )
                AssistantRuntimeBus.updateLiveTranscript(SPEAKER_YIELD_MESSAGE)
                promoteToForegroundIfChanged(
                    UiDisplayLabels.zeroInterruptStandbyNotificationText(
                        mode = settings.listeningMode,
                        primaryWakePhrase = primaryWake,
                        yieldingToSpeaker = true
                    )
                )
            }
            ZeroInterruptCaptureAction.LISTEN_CONTINUOUSLY -> {
                val switchingToIsolatedHeadset =
                    decision.outputRoute == MediaOutputRoute.ISOLATED_EXTERNAL
                if (isZeroInterruptYieldingToSpeaker && !allowImmediateResume && !switchingToIsolatedHeadset) {
                    mainHandler.removeCallbacks(zeroInterruptResumeRunnable)
                    mainHandler.postDelayed(zeroInterruptResumeRunnable, SPEAKER_RESUME_DEBOUNCE_MS)
                    return
                }
                mainHandler.removeCallbacks(zeroInterruptResumeRunnable)
                val recoveredFromSpeakerYield = isZeroInterruptYieldingToSpeaker
                isZeroInterruptYieldingToSpeaker = false

                val activeExternalPlayback = decision.isMediaPlaying && switchingToIsolatedHeadset
                val displayModel = GeminiIntentClient.displayName(settings.geminiModel)
                val engineLabel = if (activeExternalPlayback) {
                    "零打斷座艙引擎（$displayModel · 耳機／外接音訊不中斷）"
                } else {
                    "零打斷座艙引擎（$displayModel · 自動偵測輸出）"
                }
                val notificationText = UiDisplayLabels.zeroInterruptStandbyNotificationText(
                    mode = settings.listeningMode,
                    primaryWakePhrase = primaryWake,
                    activeExternalPlayback = activeExternalPlayback
                )
                AssistantRuntimeBus.updateActiveEngineLabel(engineLabel)
                promoteToForegroundIfChanged(notificationText)

                val engine = ensureAudioRecordEngine()
                val baseVadRms = VoiceActivityBuffer.DEFAULT_BASE_THRESHOLD_RMS
                if (!engine.isRunningWith(apiKey, settings.geminiModel, baseVadRms)) {
                    engine.start(
                        apiKey = apiKey,
                        model = settings.geminiModel,
                        vadThresholdRms = baseVadRms
                    )
                }
                if (recoveredFromSpeakerYield) {
                    val resumeMsg = if (activeExternalPlayback) {
                        "已切換至耳機／外接音訊 — 零打斷待命已自動恢復…"
                    } else {
                        "喇叭外放已結束 — 零打斷待命已自動恢復…"
                    }
                    AssistantRuntimeBus.updateLiveTranscript(resumeMsg)
                }
            }
        }
    }

    private fun ensureAudioRecordEngine(): AudioRecordStandbyEngine {
        return audioRecordEngine ?: AudioRecordStandbyEngine(
            context = this,
            scope = serviceScope,
            onTranscriptReady = { transcript, usedModel ->
                mainHandler.post { processRecognizedSpeech(transcript, speechModel = usedModel) }
            },
            onStatusUpdate = { statusMsg ->
                mainHandler.post {
                    if (!isZeroInterruptYieldingToSpeaker) {
                        AssistantRuntimeBus.updateLiveTranscript(statusMsg)
                    }
                }
            },
            isOwnTtsSpeaking = { AssistantRuntimeBus.isTtsSpeaking() },
            onAudioLevelChanged = { level -> AssistantRuntimeBus.updateLiveAudioLevel(level) }
        ).also { audioRecordEngine = it }
    }

    private fun stopStandbyAndSelf() {
        sessionState.onStopAll()
        isYieldingToMedia = false
        lastNotificationText = null
        stopZeroInterruptOrchestration()
        mainHandler.removeCallbacksAndMessages(null)
        destroyRecognizer()
        val currentTranscript = AssistantRuntimeBus.liveTranscript.value
        if (currentTranscript == MEDIA_YIELD_MESSAGE || currentTranscript == SPEAKER_YIELD_MESSAGE) {
            AssistantRuntimeBus.updateLiveTranscript("")
        }
        AssistantRuntimeBus.updateStandbyState(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun finishSingleShot() {
        destroyRecognizer()
        when (sessionState.onCompleteSingleShot()) {
            SingleShotCompletionAction.RESUME_STANDBY -> {
                mainHandler.removeCallbacks(resumeStandbyRunnable)
                mainHandler.postDelayed(resumeStandbyRunnable, SINGLE_SHOT_RESUME_DELAY_MS)
            }
            SingleShotCompletionAction.STOP_SERVICE -> stopStandbyAndSelf()
        }
    }

    private fun isMediaCurrentlyPlaying(): Boolean = mediaAudioRouteMonitor.isMediaCurrentlyPlaying()

    private fun systemEngineLabel(yieldingNow: Boolean): String = if (yieldingNow) {
        "系統語音引擎（影音播放中 · 已自動避讓）"
    } else {
        "系統語音引擎（播音樂時自動避讓保護）"
    }

    private fun restoreReadyStateIfYielded(settings: AppSettings) {
        val currentText = AssistantRuntimeBus.liveTranscript.value
        val primaryWake = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases)
        if (isYieldingToMedia || currentText.isBlank() || currentText == MEDIA_YIELD_MESSAGE) {
            isYieldingToMedia = false
            AssistantRuntimeBus.updateActiveEngineLabel(
                systemEngineLabel(yieldingNow = false)
            )
            AssistantRuntimeBus.updateLiveTranscript(
                UiDisplayLabels.systemReadyTranscript(settings.listeningMode, primaryWake)
            )
            promoteToForegroundIfChanged(
                UiDisplayLabels.systemStandbyNotificationText(
                    mode = settings.listeningMode,
                    primaryWakePhrase = primaryWake,
                    yieldingToMedia = false
                )
            )
        }
    }

    private fun startSystemRecognizerCycle(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!sessionState.shouldContinueListening && !sessionState.isSingleShot) return@postDelayed

            if (!sessionState.isSingleShot && AssistantRuntimeBus.isTtsSpeaking()) {
                scheduleRestartIfActive(700L)
                return@postDelayed
            }

            val settings = AssistantRuntimeBus.settings.value
            if (!sessionState.isSingleShot && isMediaCurrentlyPlaying()) {
                destroyRecognizer()
                AssistantRuntimeBus.resetLiveAudioLevel()
                isYieldingToMedia = true
                AssistantRuntimeBus.updateActiveEngineLabel(
                    systemEngineLabel(yieldingNow = true)
                )
                AssistantRuntimeBus.updateLiveTranscript(MEDIA_YIELD_MESSAGE)
                promoteToForegroundIfChanged(
                    UiDisplayLabels.systemStandbyNotificationText(
                        mode = settings.listeningMode,
                        primaryWakePhrase = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases),
                        yieldingToMedia = true
                    )
                )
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
                .onFailure {
                    if (sessionState.isSingleShot) {
                        finishSingleShot()
                    } else {
                        scheduleRestartIfActive(1_200L)
                    }
                }
        }, delayMs)
    }

    private fun createRecognitionListener(): RecognitionListener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            if (!sessionState.isSingleShot) {
                restoreReadyStateIfYielded(AssistantRuntimeBus.settings.value)
            }
        }
        override fun onBeginningOfSpeech() = Unit
        override fun onRmsChanged(rmsdB: Float) {
            AssistantRuntimeBus.updateLiveAudioLevel(
                VoiceLevelNormalizer.fromSpeechRecognizerDb(rmsdB)
            )
        }
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() {
            AssistantRuntimeBus.resetLiveAudioLevel()
        }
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
                processRecognizedSpeech(topTranscript, speechModel = UiDisplayLabels.SPEECH_MODEL_SYSTEM)
            }

            if (sessionState.isSingleShot) {
                finishSingleShot()
            } else {
                scheduleRestartIfActive(350L)
            }
        }

        override fun onError(error: Int) {
            AssistantRuntimeBus.resetLiveAudioLevel()
            if (sessionState.isSingleShot) {
                finishSingleShot()
                return
            }
            val backoff = if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) 1_500L else 450L
            scheduleRestartIfActive(backoff)
        }
    }

    private fun processRecognizedSpeech(transcript: String, speechModel: String) {
        val normalizedTranscript = AndroidTranscriptNormalizer.normalize(transcript)
        if (normalizedTranscript.isBlank()) return
        val settings = AssistantRuntimeBus.settings.value
        val now = System.currentTimeMillis()
        val effectiveMode = when {
            sessionState.isSingleShot -> ListeningMode.PUSH_TO_TALK
            now < awakeWindowUntilMs -> ListeningMode.ALWAYS_ON
            else -> settings.listeningMode
        }

        val wakeEval = WakeWordDetector.evaluate(
            transcript = normalizedTranscript,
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
        AssistantRuntimeBus.handleCommandTranscript(
            commandText = wakeEval.commandPayload,
            speechModel = speechModel
        )
    }

    private fun scheduleRestartIfActive(delayMs: Long) {
        if (sessionState.shouldContinueListening) {
            startSystemRecognizerCycle(delayMs)
        }
    }

    private fun destroyRecognizer() {
        runCatching {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        }
        speechRecognizer = null
        AssistantRuntimeBus.resetLiveAudioLevel()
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

    private fun promoteToForegroundIfChanged(contentText: String) {
        if (lastNotificationText == contentText) return
        promoteToForeground(contentText)
    }

    private fun promoteToForeground(contentText: String) {
        lastNotificationText = contentText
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
            .setColor(GOOGLE_BLUE_NOTIFICATION_COLOR)
            .setContentTitle("語音捷徑 待命中")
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
        private const val CHANNEL_ID = "voice_shortcuts_standby_channel"
        private const val NOTIFICATION_ID = 1008
        private const val GOOGLE_BLUE_NOTIFICATION_COLOR = 0xFF4285F4.toInt()
        private const val SPEAKER_RESUME_DEBOUNCE_MS = 600L
        private const val SINGLE_SHOT_RESUME_DELAY_MS = 350L
        private const val ZERO_INTERRUPT_RECONCILE_MS = 1_500L
        private const val SYSTEM_READY_PREFIX = "本機語音待命中（可正常使用）"
        private const val MEDIA_YIELD_MESSAGE =
            "偵測到背景影音播放中，已自動避讓不打斷（請改點「單次收音」或下拉快速設定磚觸發）"
        private const val SPEAKER_YIELD_MESSAGE =
            "偵測到手機喇叭外放音樂，已自動暫停背景收音以防誤觸與浪費額度（戴上耳機或暫停音樂即自動恢復，也可點「單次收音」）"
        const val ACTION_START_STANDBY = "com.dwyanelin.voiceshortcuts.START_STANDBY"
        const val ACTION_STOP_STANDBY = "com.dwyanelin.voiceshortcuts.STOP_STANDBY"
        const val ACTION_SINGLE_SHOT = "com.dwyanelin.voiceshortcuts.SINGLE_SHOT"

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
