package com.dwyanelin.dwyanebot

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.core.content.ContextCompat
import com.dwyanelin.dwyanebot.service.AppUpdateUiState
import com.dwyanelin.dwyanebot.service.AssistantRuntimeBus
import com.dwyanelin.dwyanebot.service.DwyaneAccessibilityService
import com.dwyanelin.dwyanebot.service.VoiceStandbyService
import com.dwyanelin.dwyanebot.ui.CommandCenterTab
import com.dwyanelin.dwyanebot.ui.CommandCenterUiState
import com.dwyanelin.dwyanebot.ui.HistoryTab
import com.dwyanelin.dwyanebot.ui.MacrosAndAppsTab
import com.dwyanelin.dwyanebot.ui.SettingsAndGuideTab
import com.dwyanelin.dwyanebot.ui.SettingsCallbacks
import com.dwyanelin.dwyanebot.ui.SettingsUiState
import com.dwyanelin.dwyanebot.ui.UpdatePromptDialog
import com.dwyanelin.dwyanebot.ui.theme.DwyaneBotTheme

class MainActivity : ComponentActivity() {

    val playUpdateLauncher: ActivityResultLauncher<IntentSenderRequest> =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            AssistantRuntimeBus.onUpdateFlowResult(result.resultCode)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureLockScreenBehavior()
        enableEdgeToEdge()
        AssistantRuntimeBus.refreshInstalledApps()
        AssistantRuntimeBus.checkForAppUpdate(silent = true, force = true)

        val shouldInstantListen = isVoiceAssistLaunch(intent)
        setContent {
            DwyaneBotTheme {
                DwyaneBotAppRoot(
                    activity = this,
                    autoTriggerSingleShot = shouldInstantListen
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AssistantRuntimeBus.onUpdateHostResume()
        AssistantRuntimeBus.checkForAppUpdate(silent = true, force = false)
    }

    override fun onDestroy() {
        AssistantRuntimeBus.onUpdateHostDestroy()
        super.onDestroy()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (isVoiceAssistLaunch(intent) && hasAudioPermission()) {
            VoiceStandbyService.startSingleShot(this)
        }
    }

    private fun isVoiceAssistLaunch(launchIntent: Intent?): Boolean {
        val action = launchIntent?.action
        return launchIntent?.getBooleanExtra(EXTRA_INSTANT_LISTEN, false) == true ||
            action == Intent.ACTION_ASSIST ||
            action == Intent.ACTION_VOICE_COMMAND
    }

    fun hasAudioPermission(): Boolean = ContextCompat.checkSelfPermission(
        this,
        Manifest.permission.RECORD_AUDIO
    ) == PackageManager.PERMISSION_GRANTED

    private fun configureLockScreenBehavior() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
    }

    companion object {
        const val EXTRA_INSTANT_LISTEN = "extra_instant_listen"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DwyaneBotAppRoot(activity: MainActivity, autoTriggerSingleShot: Boolean) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val status by AssistantRuntimeBus.status.collectAsState()
    val isStandbyActive by AssistantRuntimeBus.isStandbyActive.collectAsState()
    val activeEngineLabel by AssistantRuntimeBus.activeEngineLabel.collectAsState()
    val liveTranscript by AssistantRuntimeBus.liveTranscript.collectAsState()
    val lastParsed by AssistantRuntimeBus.lastParsedCommand.collectAsState()
    val pendingConfirmation by AssistantRuntimeBus.pendingConfirmation.collectAsState()
    val settings by AssistantRuntimeBus.settings.collectAsState()
    val macros by AssistantRuntimeBus.macros.collectAsState()
    val history by AssistantRuntimeBus.history.collectAsState()
    val installedApps by AssistantRuntimeBus.installedApps.collectAsState()
    val updateState by AssistantRuntimeBus.updateState.collectAsState()
    val apiKeyState by AssistantRuntimeBus.apiKeyState.collectAsState()
    val notionTokenState by AssistantRuntimeBus.notionTokenState.collectAsState()
    val webhooks by AssistantRuntimeBus.webhooks.collectAsState()
    val contactAliases by AssistantRuntimeBus.contactAliases.collectAsState()
    val snackbarMessage by AssistantRuntimeBus.snackbarMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message = msg, duration = SnackbarDuration.Short)
        AssistantRuntimeBus.consumeSnackbarMessage()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val micGranted = results[Manifest.permission.RECORD_AUDIO] == true ||
            activity.hasAudioPermission()
        if (micGranted) {
            VoiceStandbyService.startStandby(activity)
        }
    }

    val requestMicAndRun: (singleShot: Boolean) -> Unit = { singleShot ->
        if (activity.hasAudioPermission()) {
            if (singleShot) {
                VoiceStandbyService.startSingleShot(activity)
            } else {
                VoiceStandbyService.startStandby(activity)
            }
        } else {
            val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS)
            } else {
                arrayOf(Manifest.permission.RECORD_AUDIO)
            }
            permissionLauncher.launch(perms)
        }
    }

    LaunchedEffect(autoTriggerSingleShot) {
        if (autoTriggerSingleShot && activity.hasAudioPermission()) {
            VoiceStandbyService.startSingleShot(activity)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(title = { Text(text = "Dwyane Bot", fontWeight = FontWeight.ExtraBold) })
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            DwyaneBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (selectedTab) {
                0 -> CommandCenterTab(
                    uiState = CommandCenterUiState(
                        status = status,
                        isStandbyActive = isStandbyActive,
                        activeEngineLabel = activeEngineLabel,
                        liveTranscript = liveTranscript,
                        lastParsedCommand = lastParsed,
                        pendingConfirmation = pendingConfirmation,
                        settings = settings
                    ),
                    onToggleStandby = {
                        if (isStandbyActive) {
                            VoiceStandbyService.stopStandby(activity)
                        } else {
                            requestMicAndRun(false)
                        }
                    },
                    onSingleShotListen = { requestMicAndRun(true) },
                    onChangeMode = { mode ->
                        AssistantRuntimeBus.updateSettings(settings.copy(listeningMode = mode))
                    },
                    onSubmitTextCommand = { AssistantRuntimeBus.handleCommandTranscript(it) },
                    onConfirmSafety = { AssistantRuntimeBus.confirmPendingImmediately() },
                    onCancelSafety = { AssistantRuntimeBus.cancelPendingConfirmation() }
                )
                1 -> MacrosAndAppsTab(
                    macros = macros,
                    installedApps = installedApps,
                    onSaveMacros = { AssistantRuntimeBus.saveMacros(it) },
                    onRunCommand = {
                        selectedTab = 0
                        AssistantRuntimeBus.handleCommandTranscript(it)
                    }
                )
                2 -> HistoryTab(
                    history = history,
                    onReplay = {
                        selectedTab = 0
                        AssistantRuntimeBus.handleCommandTranscript(it)
                    },
                    onClearHistory = { AssistantRuntimeBus.clearHistory() }
                )
                else -> SettingsTabHost(
                    activity = activity,
                    isStandbyActive = isStandbyActive,
                    uiState = SettingsUiState(
                        settings = settings,
                        accessibilityActive = AssistantRuntimeBus.isAccessibilityServiceEnabled(),
                        apiKeyState = apiKeyState,
                        notionTokenState = notionTokenState,
                        installedApps = installedApps,
                        webhooks = webhooks,
                        contactAliases = contactAliases,
                        updateState = updateState
                    )
                )
            }
        }
    }

    UpdatePromptHost(activity = activity, updateState = updateState)
}

@Composable
private fun UpdatePromptHost(activity: MainActivity, updateState: AppUpdateUiState) {
    if (!updateState.showAvailableDialog && !updateState.showInstallReadyDialog) return
    UpdatePromptDialog(
        state = updateState,
        onStartUpdate = {
            AssistantRuntimeBus.downloadAndInstallUpdate(activity.playUpdateLauncher)
        },
        onCompleteUpdate = {
            AssistantRuntimeBus.downloadAndInstallUpdate(activity.playUpdateLauncher)
        },
        onDismiss = { AssistantRuntimeBus.dismissUpdateDialog() }
    )
}

@Composable
private fun SettingsTabHost(activity: MainActivity, isStandbyActive: Boolean, uiState: SettingsUiState) {
    val restartStandbyIfActive = {
        if (isStandbyActive && activity.hasAudioPermission()) {
            VoiceStandbyService.startStandby(activity)
        }
    }
    SettingsAndGuideTab(
        uiState = uiState,
        callbacks = SettingsCallbacks(
            onUpdateSettings = { updated, feedback ->
                AssistantRuntimeBus.updateSettings(updated)
                if (!feedback.isNullOrBlank()) {
                    AssistantRuntimeBus.showSnackbar(feedback)
                }
                restartStandbyIfActive()
            },
            onApplyApiKey = { key ->
                AssistantRuntimeBus.validateAndApplyApiKey(key, onApplied = restartStandbyIfActive)
            },
            onRemoveApiKey = {
                AssistantRuntimeBus.removeAppliedApiKey(onRemoved = restartStandbyIfActive)
            },
            onApplyNotionToken = { token ->
                AssistantRuntimeBus.validateAndApplyNotionToken(token)
            },
            onRemoveNotionToken = {
                AssistantRuntimeBus.removeAppliedNotionToken()
            },
            onSaveWebhooks = { updated ->
                AssistantRuntimeBus.saveWebhooks(updated)
                AssistantRuntimeBus.showSnackbar("已更新 Webhook 捷徑")
            },
            onTestWebhook = { hook ->
                AssistantRuntimeBus.testWebhook(hook)
            },
            onSaveContactAliases = { updated ->
                AssistantRuntimeBus.saveContactAliases(updated)
                AssistantRuntimeBus.showSnackbar("已更新聯絡人別名對應表")
            },
            onCaptureUiSnapshot = {
                val started = DwyaneAccessibilityService.requestDelayedUiSnapshot()
                AssistantRuntimeBus.showSnackbar(
                    if (started) {
                        "請在 5 秒內切到目標 App，系統將自動擷取元件並複製到剪貼簿"
                    } else {
                        "無障礙服務尚未就緒，請先確認已啟用"
                    }
                )
            },
            onOpenAccessibilitySettings = {
                activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            onOpenSecuritySettings = {
                activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            },
            onCheckOrInstallUpdate = {
                if (uiState.updateState.availableUpdate != null || uiState.updateState.isReadyToInstall) {
                    AssistantRuntimeBus.downloadAndInstallUpdate(activity.playUpdateLauncher)
                } else {
                    AssistantRuntimeBus.checkForAppUpdate(silent = false)
                }
            }
        )
    )
}

@Composable
private fun DwyaneBottomNavBar(selectedTab: Int, onSelectTab: (Int) -> Unit) {
    NavigationBar {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            icon = { Icon(Icons.Default.Mic, contentDescription = null) },
            label = { Text("待命中心") }
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            icon = { Icon(Icons.Default.AutoAwesome, contentDescription = null) },
            label = { Text("語音捷徑") }
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            icon = { Icon(Icons.Default.History, contentDescription = null) },
            label = { Text("紀錄") }
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            icon = { Icon(Icons.Default.Settings, contentDescription = null) },
            label = { Text("設定") }
        )
    }
}
