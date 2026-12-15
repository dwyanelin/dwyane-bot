package com.dwyanelin.dwyanebot.service

import android.content.Context
import android.provider.Settings
import android.speech.tts.TextToSpeech
import com.dwyanelin.dwyanebot.BuildConfig
import com.dwyanelin.dwyanebot.data.AppUpdateManager
import com.dwyanelin.dwyanebot.data.GeminiIntentClient
import com.dwyanelin.dwyanebot.data.InstalledAppsProvider
import com.dwyanelin.dwyanebot.data.NotionClient
import com.dwyanelin.dwyanebot.data.PreferencesRepository
import com.dwyanelin.dwyanebot.data.WebhookClient
import com.dwyanelin.dwyanebot.domain.automation.MultiStepUiWorkflow
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.AssistantStatus
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.CommandHistoryEntry
import com.dwyanelin.dwyanebot.domain.model.ContactAlias
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import com.dwyanelin.dwyanebot.domain.model.WebhookShortcut
import com.dwyanelin.dwyanebot.domain.nlu.CompoundCommandPlanner
import com.dwyanelin.dwyanebot.domain.nlu.LocalIntentParser
import com.dwyanelin.dwyanebot.domain.nlu.PlannedCommandStep
import com.dwyanelin.dwyanebot.domain.nlu.SafetyGatePolicy
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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
    private var lastUpdateCheckEpochMs = 0L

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

    private val _pendingMultiStepWorkflow = MutableStateFlow<MultiStepUiWorkflow?>(null)

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeEngineLabel = MutableStateFlow("尚未啟動待命")
    val activeEngineLabel: StateFlow<String> = _activeEngineLabel.asStateFlow()

    private val _updateState = MutableStateFlow(AppUpdateUiState())
    val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

    private val _apiKeyState = MutableStateFlow(ApiKeyUiState())
    val apiKeyState: StateFlow<ApiKeyUiState> = _apiKeyState.asStateFlow()

    private val _notionTokenState = MutableStateFlow(ApiKeyUiState())
    val notionTokenState: StateFlow<ApiKeyUiState> = _notionTokenState.asStateFlow()

    private val _webhooks = MutableStateFlow<List<WebhookShortcut>>(emptyList())
    val webhooks: StateFlow<List<WebhookShortcut>> = _webhooks.asStateFlow()

    private val _contactAliases = MutableStateFlow<List<ContactAlias>>(emptyList())
    val contactAliases: StateFlow<List<ContactAlias>> = _contactAliases.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    fun initialize(context: Context) {
        if (::appContext.isInitialized) return
        appContext = context.applicationContext
        preferencesRepository = PreferencesRepository(appContext)
        installedAppsProvider = InstalledAppsProvider(appContext)
        intentDispatcher = IntentDispatcher(appContext)

        _settings.value = preferencesRepository.loadSettings()
        _macros.value = preferencesRepository.loadMacros()
        _history.value = preferencesRepository.loadHistory()
        _webhooks.value = preferencesRepository.loadWebhooks()
        _contactAliases.value = preferencesRepository.loadContactAliases()
        refreshApiKeyState()
        refreshNotionTokenState()

        scope.launch(Dispatchers.IO) {
            _installedApps.value = installedAppsProvider.queryInstalledApps()
        }
        checkForAppUpdate(silent = true)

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

    fun consumeSnackbarMessage() {
        _snackbarMessage.value = null
    }

    fun showSnackbar(message: String) {
        _snackbarMessage.value = message
    }

    fun updateStatusBanner(message: String) {
        _statusBanner.value = message
    }

    fun saveContactAliases(updated: List<ContactAlias>) {
        _contactAliases.value = updated
        preferencesRepository.saveContactAliases(updated)
    }

    fun enqueueMultiStepWorkflow(workflow: MultiStepUiWorkflow?) {
        _pendingMultiStepWorkflow.value = workflow
    }

    fun hasPendingMultiStepWorkflow(): Boolean {
        val wf = _pendingMultiStepWorkflow.value ?: return false
        return System.currentTimeMillis() <= wf.expiresAtEpochMs
    }

    fun consumeMultiStepWorkflowIfValid(packageName: String): MultiStepUiWorkflow? {
        val wf = _pendingMultiStepWorkflow.value ?: return null
        if (System.currentTimeMillis() > wf.expiresAtEpochMs) {
            _pendingMultiStepWorkflow.value = null
            return null
        }
        if (wf.targetPackage != packageName) return null
        _pendingMultiStepWorkflow.value = null
        return wf
    }

    fun refreshApiKeyState() {
        val key = preferencesRepository.getGeminiApiKey()
        _apiKeyState.value = ApiKeyUiState(
            isApplied = key.isNotBlank(),
            maskedKey = GeminiIntentClient.maskApiKey(key)
        )
    }

    fun validateAndApplyApiKey(rawKey: String, onApplied: () -> Unit) {
        val trimmed = rawKey.trim()
        if (_apiKeyState.value.isValidating) return
        scope.launch {
            _apiKeyState.value = _apiKeyState.value.copy(
                isValidating = true,
                errorMessage = null
            )
            val result = GeminiIntentClient.validateApiKey(trimmed)
            if (result.isValid) {
                preferencesRepository.setGeminiApiKey(trimmed)
                _apiKeyState.value = ApiKeyUiState(
                    isApplied = true,
                    maskedKey = GeminiIntentClient.maskApiKey(trimmed),
                    isValidating = false,
                    errorMessage = null
                )
                _snackbarMessage.value = result.message
                onApplied()
            } else {
                _apiKeyState.value = _apiKeyState.value.copy(
                    isValidating = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun removeAppliedApiKey(onRemoved: () -> Unit) {
        preferencesRepository.setGeminiApiKey("")
        _apiKeyState.value = ApiKeyUiState(isApplied = false, maskedKey = "")
        _snackbarMessage.value = "已移除 API 金鑰並取消套用，恢復免費本地引擎"
        onRemoved()
    }

    fun refreshNotionTokenState() {
        val token = preferencesRepository.getNotionToken()
        _notionTokenState.value = ApiKeyUiState(
            isApplied = token.isNotBlank(),
            maskedKey = GeminiIntentClient.maskApiKey(token)
        )
    }

    fun validateAndApplyNotionToken(rawToken: String) {
        val trimmed = rawToken.trim()
        if (_notionTokenState.value.isValidating) return
        scope.launch {
            _notionTokenState.value = _notionTokenState.value.copy(
                isValidating = true,
                errorMessage = null
            )
            val result = NotionClient.validateToken(trimmed)
            if (result.isValid) {
                preferencesRepository.setNotionToken(trimmed)
                _notionTokenState.value = ApiKeyUiState(
                    isApplied = true,
                    maskedKey = GeminiIntentClient.maskApiKey(trimmed),
                    isValidating = false,
                    errorMessage = null
                )
                _snackbarMessage.value = result.message
            } else {
                _notionTokenState.value = _notionTokenState.value.copy(
                    isValidating = false,
                    errorMessage = result.message
                )
            }
        }
    }

    fun removeAppliedNotionToken() {
        preferencesRepository.setNotionToken("")
        _notionTokenState.value = ApiKeyUiState(isApplied = false, maskedKey = "")
        _snackbarMessage.value = "已移除 Notion Token 並取消直寫綁定"
    }

    fun saveWebhooks(updated: List<WebhookShortcut>) {
        _webhooks.value = updated
        preferencesRepository.saveWebhooks(updated)
    }

    fun testWebhook(shortcut: WebhookShortcut) {
        scope.launch {
            val res = WebhookClient.fireWebhook(shortcut, shortcut.triggerPhrase)
            _snackbarMessage.value = res.message
        }
    }

    fun checkForAppUpdate(silent: Boolean = false, force: Boolean = !silent) {
        if (!BuildConfig.ENABLE_IN_APP_APK_INSTALL) {
            if (!silent) {
                _updateState.value = _updateState.value.copy(
                    statusMessage = "此版本透過 Google Play 商店自動管理更新 (v${BuildConfig.VERSION_NAME})"
                )
            }
            return
        }
        if (_updateState.value.isChecking || _updateState.value.downloadProgress != null) return
        val now = System.currentTimeMillis()
        if (!force && now - lastUpdateCheckEpochMs < 60_000L) return
        lastUpdateCheckEpochMs = now
        scope.launch {
            _updateState.value = _updateState.value.copy(
                isChecking = true,
                statusMessage = if (silent) {
                    _updateState.value.statusMessage
                } else {
                    "正在連線 GitHub 檢查最新版本…"
                }
            )
            val info = AppUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            val msg = when {
                info == null && !silent -> "目前無法連線檢查更新，請稍後再試"
                info != null && info.isNewerThanCurrent ->
                    "發現新版本 v${info.latestVersion}，點擊即可一鍵下載更新"
                info != null && !silent -> "目前已是最新版本 (v${BuildConfig.VERSION_NAME})"
                else -> _updateState.value.statusMessage
            }
            _updateState.value = _updateState.value.copy(
                isChecking = false,
                availableUpdate = if (info?.isNewerThanCurrent == true) info else null,
                statusMessage = msg
            )
        }
    }

    fun downloadAndInstallUpdate() {
        if (!BuildConfig.ENABLE_IN_APP_APK_INSTALL) return
        val update = _updateState.value.availableUpdate ?: return
        if (_updateState.value.downloadProgress != null) return
        scope.launch {
            _updateState.value = _updateState.value.copy(
                downloadProgress = 0,
                statusMessage = "正在下載 v${update.latestVersion} 更新檔…"
            )
            val file = AppUpdateManager.downloadApkToCache(
                context = appContext,
                downloadUrl = update.apkDownloadUrl,
                onProgress = { pct ->
                    _updateState.value = _updateState.value.copy(downloadProgress = pct)
                }
            )
            if (file == null) {
                _updateState.value = _updateState.value.copy(
                    downloadProgress = null,
                    statusMessage = "下載失敗，請確認網路連線後重試"
                )
                return@launch
            }
            val started = AppUpdateManager.installDownloadedApk(appContext, file)
            _updateState.value = _updateState.value.copy(
                downloadProgress = null,
                statusMessage = if (started) {
                    "已開啟系統安裝視窗，請點擊「更新」完成升級"
                } else {
                    "請先允許「安裝未知應用程式」權限，返回後再點一次更新"
                }
            )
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

            val plannedSteps = CompoundCommandPlanner.plan(
                rawTranscript = commandText,
                macros = _macros.value,
                installedApps = _installedApps.value,
                nowEpochMs = startMs,
                settings = _settings.value,
                webhooks = _webhooks.value,
                contactAliases = _contactAliases.value
            )

            if (plannedSteps.size > 1) {
                executeCompoundSteps(commandText, plannedSteps, startMs)
                return@launch
            }

            val localResult = plannedSteps.firstOrNull()?.command ?: LocalIntentParser.parse(
                rawTranscript = commandText,
                macros = _macros.value,
                installedApps = _installedApps.value,
                nowEpochMs = startMs,
                settings = _settings.value,
                webhooks = _webhooks.value,
                contactAliases = _contactAliases.value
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

            if (finalCommand.actionType == CommandActionType.NO_OP) {
                _status.value = if (_isStandbyActive.value) {
                    AssistantStatus.STANDBY_LISTENING
                } else {
                    AssistantStatus.IDLE
                }
                return@launch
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

    private suspend fun executeCompoundSteps(rawTranscript: String, steps: List<PlannedCommandStep>, startMs: Long) {
        _status.value = AssistantStatus.EXECUTING
        val summary = steps.joinToString(" ➔ ") { it.command.spokenReply }
        speakIfEnabled("收到，將依序為你執行 ${steps.size} 個任務")

        var allOk = true
        for (step in steps) {
            val cmd = step.command
            _lastParsedCommand.value = cmd
            prepareAccessibilityAutomation(cmd)
            val (stepOk, _) = CommandExecutionCoordinator.dispatchCommandAsync(
                command = cmd,
                settings = _settings.value,
                webhooks = _webhooks.value,
                preferencesRepository = preferencesRepository,
                intentDispatcher = intentDispatcher
            )
            if (!stepOk) {
                allOk = false
            }
            if (step.delayAfterMs > 0L) {
                delay(step.delayAfterMs)
            }
        }

        val elapsedMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L)
        _statusBanner.value = summary
        val entry = CommandHistoryEntry(
            id = UUID.randomUUID().toString(),
            timestampEpochMs = System.currentTimeMillis(),
            rawTranscript = rawTranscript,
            resolvedSummary = summary,
            actionType = steps.last().command.actionType,
            sourceEngine = "${steps.first().command.sourceEngine}_MULTI",
            latencyMs = elapsedMs,
            succeeded = allOk
        )
        preferencesRepository.appendHistory(entry)
        _history.value = preferencesRepository.loadHistory()
        _status.value = if (_isStandbyActive.value) {
            AssistantStatus.STANDBY_LISTENING
        } else {
            AssistantStatus.IDLE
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

    private fun executeCommandNow(command: ParsedCommand, latencyMs: Long, alreadySpoke: Boolean = false) {
        scope.launch {
            _status.value = AssistantStatus.EXECUTING
            val isAsyncCloud = command.actionType == CommandActionType.NOTION_WRITE ||
                command.actionType == CommandActionType.WEBHOOK
            if (!alreadySpoke && !isAsyncCloud) {
                speakIfEnabled(command.spokenReply)
            }

            prepareAccessibilityAutomation(command)

            val (ok, resultBanner) = CommandExecutionCoordinator.dispatchCommandAsync(
                command = command,
                settings = _settings.value,
                webhooks = _webhooks.value,
                preferencesRepository = preferencesRepository,
                intentDispatcher = intentDispatcher
            )
            val resolvedReply = resultBanner ?: if (ok) {
                command.spokenReply
            } else {
                "找不到對應應用程式，已改用網頁開啟"
            }
            if (isAsyncCloud) {
                speakIfEnabled(resolvedReply)
            }
            _statusBanner.value = resolvedReply

            val entry = CommandHistoryEntry(
                id = UUID.randomUUID().toString(),
                timestampEpochMs = System.currentTimeMillis(),
                rawTranscript = command.rawTranscript,
                resolvedSummary = resolvedReply,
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
    }

    private fun prepareAccessibilityAutomation(command: ParsedCommand) {
        val workflow = CommandExecutionCoordinator.buildWorkflowForCommand(command)
        if (workflow != null) {
            if (isAccessibilityServiceEnabled()) {
                enqueueMultiStepWorkflow(workflow)
            } else {
                showSnackbar("尚未開啟系統無障礙服務，已先開啟目標 App（啟用後即可全自動操作）")
            }
            return
        }
        val uiTask = command.uiAutomationTask
        val isDeepLinkedShopping = uiTask?.targetPackage ==
            com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes.PKG_SHOPEE ||
            uiTask?.targetPackage ==
            com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes.PKG_UBER_EATS
        if (_settings.value.autoAccessibilityEnabled && uiTask != null && !isDeepLinkedShopping) {
            enqueueUiAutomation(
                uiTask.copy(
                    expiresAtEpochMs = System.currentTimeMillis() + 8_000L
                )
            )
        }
    }

    fun isTtsSpeaking(): Boolean = tts?.isSpeaking == true

    fun speakIfEnabled(message: String) {
        if (!_settings.value.ttsEnabled || !ttsReady || message.isBlank()) return
        tts?.speak(message, TextToSpeech.QUEUE_FLUSH, null, "dwyane_utterance")
    }
}
