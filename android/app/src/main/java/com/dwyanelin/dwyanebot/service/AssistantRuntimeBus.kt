package com.dwyanelin.dwyanebot.service

import android.content.Context
import android.provider.Settings
import android.speech.tts.TextToSpeech
import com.dwyanelin.dwyanebot.data.GeminiIntentClient
import com.dwyanelin.dwyanebot.data.InstalledAppsProvider
import com.dwyanelin.dwyanebot.data.PreferencesRepository
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.AssistantStatus
import com.dwyanelin.dwyanebot.domain.model.CommandHistoryEntry
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import com.dwyanelin.dwyanebot.domain.nlu.LocalIntentParser
import com.dwyanelin.dwyanebot.domain.nlu.SafetyGatePolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.UUID

data class PendingConfirmation(
    val command: ParsedCommand,
    val secondsRemaining: Int
)

object AssistantRuntimeBus {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var appContext: Context
    lateinit var preferencesRepository: PreferencesRepository
        private set
    private lateinit var installedAppsProvider: InstalledAppsProvider
    private lateinit var intentDispatcher: IntentDispatcher

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var confirmationJob: Job? = null

    private val _status = MutableStateFlow(AssistantStatus.IDLE)
    val status: StateFlow<AssistantStatus> = _status.asStateFlow()

    private val _isStandbyActive = MutableStateFlow(false)
    val isStandbyActive: StateFlow<Boolean> = _isStandbyActive.asStateFlow()

    private val _liveTranscript = MutableStateFlow("")
    val liveTranscript: StateFlow<String> = _liveTranscript.asStateFlow()

    private val _lastParsedCommand = MutableStateFlow<ParsedCommand?>(null)
    val lastParsedCommand: StateFlow<ParsedCommand?> = _lastParsedCommand.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _settings = MutableStateFlow(AppSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _macros = MutableStateFlow<List<VoiceMacro>>(emptyList())
    val macros: StateFlow<List<VoiceMacro>> = _macros.asStateFlow()

    private val _history = MutableStateFlow<List<CommandHistoryEntry>>(emptyList())
    val history: StateFlow<List<CommandHistoryEntry>> = _history.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _pendingUiAutomation = MutableStateFlow<UiAutomationTask?>(null)
    val pendingUiAutomation: StateFlow<UiAutomationTask?> = _pendingUiAutomation.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow("尚未啟動待命")
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

    fun initialize(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        preferencesRepository = PreferencesRepository(appContext)
        installedAppsProvider = InstalledAppsProvider(appContext)
        intentDispatcher = IntentDispatcher(appContext)

        _settings.value = preferencesRepository.loadSettings()
        _macros.value = preferencesRepository.loadMacros()
        _history.value = preferencesRepository.loadHistory()

        scope.launch(Dispatchers.IO) {
            _installedApps.value = installedAppsProvider.queryInstalledApps()
        }

        tts = TextToSpeech(appContext) { initStatus ->
            if (initStatus == TextToSpeech.SUCCESS) {
                val res = tts?.setLanguage(Locale.TRADITIONAL_CHINESE)
                ttsReady = res != TextToSpeech.LANG_MISSING_DATA &&
                    res != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    fun refreshInstalledApps() {
        scope.launch(Dispatchers.IO) {
            _installedApps.value = installedAppsProvider.queryInstalledApps()
        }
    }

    fun updateStandbyState(active: Boolean) {
        _isStandbyActive.value = active
        _status.value = if (active) AssistantStatus.STANDBY_LISTENING else AssistantStatus.IDLE
        if (!active) {
            _activeEngineLabel.value = "尚未啟動待命"
        }
    }

    fun updateActiveEngineLabel(label: String) {
        _activeEngineLabel.value = label
    }

    fun updateLiveTranscript(partial: String) {
        _liveTranscript.value = partial
    }

    fun updateSettings(newSettings: AppSettings) {
        _settings.value = newSettings
        preferencesRepository.saveSettings(newSettings)
    }

    fun saveMacros(updated: List<VoiceMacro>) {
        _macros.value = updated
        preferencesRepository.saveMacros(updated)
    }

    fun clearHistory() {
        preferencesRepository.clearHistory()
        _history.value = emptyList()
    }

    fun enqueueUiAutomation(task: UiAutomationTask?) {
        _pendingUiAutomation.value = task
    }

    fun consumeUiAutomationIfValid(packageName: String): UiAutomationTask? {
        val task = _pendingUiAutomation.value ?: return null
        if (System.currentTimeMillis() > task.expiresAtEpochMs) {
            _pendingUiAutomation.value = null
            return null
        }
        if (task.targetPackage != packageName) return null
        _pendingUiAutomation.value = null
        return task
    }

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            appContext.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ).orEmpty()
        return enabledServices.contains(appContext.packageName)
    }

    fun handleCommandTranscript(commandText: String) {
        if (commandText.isBlank()) return
        val lower = commandText.trim().lowercase()
        val cancelWords = setOf("取消", "不要", "停", "cancel")
        if (_pendingConfirmation.value != null && lower in cancelWords) {
            cancelPendingConfirmation("已為你取消執行")
            return
        }

        scope.launch {
            val startMs = System.currentTimeMillis()
            _liveTranscript.value = commandText
            _status.value = AssistantStatus.PROCESSING_INTENT

            val localResult = LocalIntentParser.parse(
                rawTranscript = commandText,
                macros = _macros.value,
                installedApps = _installedApps.value,
                nowEpochMs = startMs
            )

            val apiKey = preferencesRepository.getGeminiApiKey()
            val finalCommand = if (localResult.confidence < 0.80 && apiKey.isNotBlank()) {
                GeminiIntentClient.resolveWithGemini(
                    transcript = commandText,
                    apiKey = apiKey,
                    model = _settings.value.geminiModel,
                    installedApps = _installedApps.value
                ) ?: localResult
            } else {
                localResult
            }

            val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
            _lastParsedCommand.value = finalCommand

            if (SafetyGatePolicy.requiresConfirmation(
                    finalCommand,
                    _settings.value.safetyConfirmationEnabled
                )
            ) {
                startSafetyConfirmationCountdown(finalCommand, elapsedMs)
            } else {
                executeCommandNow(finalCommand, elapsedMs)
            }
        }
    }

    fun confirmPendingImmediately() {
        val pending = _pendingConfirmation.value ?: return
        confirmationJob?.cancel()
        _pendingConfirmation.value = null
        executeCommandNow(pending.command, latencyMs = 10L)
    }

    fun cancelPendingConfirmation(reason: String = "已取消指令") {
        confirmationJob?.cancel()
        _pendingConfirmation.value = null
        _statusBanner.value = reason
        speakIfEnabled(reason)
        _status.value = if (_isStandbyActive.value) {
            AssistantStatus.STANDBY_LISTENING
        } else {
            AssistantStatus.IDLE
        }
    }

    private fun startSafetyConfirmationCountdown(command: ParsedCommand, latencyMs: Long) {
        confirmationJob?.cancel()
        _status.value = AssistantStatus.AWAITING_CONFIRMATION
        speakIfEnabled(command.spokenReply)

        confirmationJob = scope.launch {
            for (sec in 3 downTo 1) {
                _pendingConfirmation.value = PendingConfirmation(command, sec)
                delay(1_000L)
            }
            _pendingConfirmation.value = null
            executeCommandNow(command, latencyMs, alreadySpoke = true)
        }
    }

    private fun executeCommandNow(
        command: ParsedCommand,
        latencyMs: Long,
        alreadySpoke: Boolean = false
    ) {
        _status.value = AssistantStatus.EXECUTING
        if (!alreadySpoke) {
            speakIfEnabled(command.spokenReply)
        }

        if (_settings.value.autoAccessibilityEnabled && command.uiAutomationTask != null) {
            enqueueUiAutomation(
                command.uiAutomationTask.copy(
                    expiresAtEpochMs = System.currentTimeMillis() + 8_000L
                )
            )
        }

        val ok = intentDispatcher.dispatch(command)
        _statusBanner.value = if (ok) command.spokenReply else "找不到對應應用程式，已改用網頁開啟"

        val entry = CommandHistoryEntry(
            id = UUID.randomUUID().toString(),
            timestampEpochMs = System.currentTimeMillis(),
            rawTranscript = command.rawTranscript,
            resolvedSummary = command.spokenReply,
            actionType = command.actionType,
            sourceEngine = command.sourceEngine,
            latencyMs = latencyMs,
            succeeded = ok
        )
        preferencesRepository.appendHistory(entry)
        _history.value = preferencesRepository.loadHistory()

        _status.value = if (_isStandbyActive.value) {
            AssistantStatus.STANDBY_LISTENING
        } else {
            AssistantStatus.IDLE
        }
    }

    fun speakIfEnabled(message: String) {
        if (!_settings.value.ttsEnabled || !ttsReady || message.isBlank()) return
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "dwyane_utterance")
    }
}
