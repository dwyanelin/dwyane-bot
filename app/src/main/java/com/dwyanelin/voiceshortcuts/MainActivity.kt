package com.dwyanelin.voiceshortcuts

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imeAnimationTarget
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandHistoryEntry
import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState
import com.dwyanelin.voiceshortcuts.service.AssistantRuntimeBus
import com.dwyanelin.voiceshortcuts.service.UiAutomationAccessibilityService
import com.dwyanelin.voiceshortcuts.service.VoiceStandbyService
import com.dwyanelin.voiceshortcuts.ui.CockpitOrbState
import com.dwyanelin.voiceshortcuts.ui.CommandCenterTab
import com.dwyanelin.voiceshortcuts.ui.CommandCenterUiState
import com.dwyanelin.voiceshortcuts.ui.ExternalBrowserLauncher
import com.dwyanelin.voiceshortcuts.ui.HistoryTab
import com.dwyanelin.voiceshortcuts.ui.MacrosAndAppsTab
import com.dwyanelin.voiceshortcuts.ui.SettingsAndGuideTab
import com.dwyanelin.voiceshortcuts.ui.SettingsCallbacks
import com.dwyanelin.voiceshortcuts.ui.SettingsUiState
import com.dwyanelin.voiceshortcuts.ui.UiDisplayLabels
import com.dwyanelin.voiceshortcuts.ui.UpdatePromptDialog
import com.dwyanelin.voiceshortcuts.ui.theme.LocalVoiceShortcutsBrandColors
import com.dwyanelin.voiceshortcuts.ui.theme.VoiceShortcutsLogoMark
import com.dwyanelin.voiceshortcuts.ui.theme.VoiceShortcutsTheme
import com.dwyanelin.voiceshortcuts.ui.theme.resolveDarkTheme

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
        if (savedInstanceState == null) {
            AssistantRuntimeBus.checkForAppUpdate(silent = true, force = true)
        }

        val shouldInstantListen = savedInstanceState == null && isVoiceAssistLaunch(intent)
        setContent {
            val settings by AssistantRuntimeBus.settings.collectAsState()
            val isDarkTheme = resolveDarkTheme(
                themeMode = settings.themeMode,
                systemInDarkTheme = isSystemInDarkTheme()
            )
            DisposableEffect(isDarkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(
                        AndroidColor.TRANSPARENT,
                        AndroidColor.TRANSPARENT
                    ) { isDarkTheme },
                    navigationBarStyle = SystemBarStyle.auto(
                        LIGHT_NAV_SCRIM,
                        DARK_NAV_SCRIM
                    ) { isDarkTheme }
                )
                onDispose {}
            }
            VoiceShortcutsTheme(
                darkTheme = isDarkTheme,
                dynamicColor = settings.dynamicColorEnabled
            ) {
                VoiceShortcutsAppRoot(
                    activity = this,
                    autoTriggerSingleShot = shouldInstantListen
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        AssistantRuntimeBus.onUpdateHostResume()
        AssistantRuntimeBus.refreshInstalledApps()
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
        private val LIGHT_NAV_SCRIM = AndroidColor.argb(0xe6, 0xFF, 0xFF, 0xFF)
        private val DARK_NAV_SCRIM = AndroidColor.argb(0x80, 0x1B, 0x1B, 0x1B)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceShortcutsAppRoot(activity: MainActivity, autoTriggerSingleShot: Boolean) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    val status by AssistantRuntimeBus.status.collectAsState()
    val isStandbyActive by AssistantRuntimeBus.isStandbyActive.collectAsState()
    val activeEngineLabel by AssistantRuntimeBus.activeEngineLabel.collectAsState()
    val liveTranscript by AssistantRuntimeBus.liveTranscript.collectAsState()
    val liveAudioLevel by AssistantRuntimeBus.liveAudioLevel.collectAsState()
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
    val snackbarPrompt by AssistantRuntimeBus.snackbarPrompt.collectAsState()
    val lastUiSnapshot by AssistantRuntimeBus.lastUiSnapshot.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()
    val focusManager = LocalFocusManager.current

    ClearFocusOnImeDismiss()

    val orbState = UiDisplayLabels.resolveOrbState(
        status = status,
        isStandbyActive = isStandbyActive,
        activeEngineLabel = activeEngineLabel,
        hasPendingConfirmation = pendingConfirmation != null
    )

    LaunchedEffect(snackbarPrompt?.id) {
        val prompt = snackbarPrompt ?: return@LaunchedEffect
        snackbarHostState.currentSnackbarData?.dismiss()
        val result = snackbarHostState.showSnackbar(
            message = prompt.message,
            actionLabel = prompt.actionLabel,
            duration = SnackbarDuration.Short
        )
        if (result == SnackbarResult.ActionPerformed) {
            prompt.onAction?.invoke()
        }
        AssistantRuntimeBus.consumeSnackbarPrompt(prompt.id)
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
        requestMicPermissionOrStart(activity, singleShot, permissionLauncher)
    }

    LaunchedEffect(autoTriggerSingleShot) {
        if (autoTriggerSingleShot && activity.hasAudioPermission()) {
            VoiceStandbyService.startSingleShot(activity)
        }
    }

    val commandCenterState = CommandCenterUiState(
        status = status,
        isStandbyActive = isStandbyActive,
        activeEngineLabel = activeEngineLabel,
        liveTranscript = liveTranscript,
        lastParsedCommand = lastParsed,
        pendingConfirmation = pendingConfirmation,
        settings = settings,
        liveAudioLevel = liveAudioLevel
    )
    val settingsUiState = SettingsUiState(
        settings = settings,
        accessibilityActive = AssistantRuntimeBus.isAccessibilityServiceEnabled(),
        apiKeyState = apiKeyState,
        notionTokenState = notionTokenState,
        installedApps = installedApps,
        webhooks = webhooks,
        contactAliases = contactAliases,
        updateState = updateState,
        lastUiSnapshot = lastUiSnapshot
    )

    Scaffold(
        modifier = Modifier
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .pointerInput(Unit) {
                detectTapGestures(onTap = { focusManager.clearFocus() })
            },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = { VoiceShortcutsTopAppBar(orbState = orbState, scrollBehavior = scrollBehavior) },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        bottomBar = {
            VoiceShortcutsBottomNavBar(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .consumeWindowInsets(innerPadding)
                .imePadding()
        ) {
            VoiceShortcutsTabContent(
                selectedTab = selectedTab,
                activity = activity,
                commandCenterState = commandCenterState,
                settingsUiState = settingsUiState,
                macros = macros,
                history = history,
                onSelectTab = { selectedTab = it },
                onRequestMicAndRun = requestMicAndRun
            )
        }
    }

    UpdatePromptHost(activity = activity, updateState = updateState)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClearFocusOnImeDismiss() {
    val focusManager = LocalFocusManager.current
    val windowInfo = LocalWindowInfo.current
    val density = LocalDensity.current
    val imeTargetInsets = WindowInsets.imeAnimationTarget
    val isImeTargetVisible by remember(imeTargetInsets, density) {
        derivedStateOf { imeTargetInsets.getBottom(density) > 0 }
    }
    var wasImeTargetVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isImeTargetVisible) {
        if (wasImeTargetVisible && !isImeTargetVisible && windowInfo.isWindowFocused) {
            focusManager.clearFocus()
        }
        wasImeTargetVisible = isImeTargetVisible
    }
}

private fun requestMicPermissionOrStart(
    activity: MainActivity,
    singleShot: Boolean,
    permissionLauncher: ActivityResultLauncher<Array<String>>
) {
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

@Composable
private fun VoiceShortcutsTabContent(
    selectedTab: Int,
    activity: MainActivity,
    commandCenterState: CommandCenterUiState,
    settingsUiState: SettingsUiState,
    macros: List<VoiceMacro>,
    history: List<CommandHistoryEntry>,
    onSelectTab: (Int) -> Unit,
    onRequestMicAndRun: (Boolean) -> Unit
) {
    val tabStateHolder = rememberSaveableStateHolder()
    tabStateHolder.SaveableStateProvider(key = selectedTab) {
        when (selectedTab) {
            0 -> CommandCenterTab(
                uiState = commandCenterState,
                onToggleStandby = {
                    if (commandCenterState.isStandbyActive) {
                        VoiceStandbyService.stopStandby(activity)
                    } else {
                        onRequestMicAndRun(false)
                    }
                },
                onSingleShotListen = { onRequestMicAndRun(true) },
                onChangeMode = { mode ->
                    AssistantRuntimeBus.updateSettings(commandCenterState.settings.copy(listeningMode = mode))
                },
                onSubmitTextCommand = { AssistantRuntimeBus.handleCommandTranscript(it) },
                onConfirmSafety = { AssistantRuntimeBus.confirmPendingImmediately() },
                onCancelSafety = { AssistantRuntimeBus.cancelPendingConfirmation() }
            )
            1 -> MacrosAndAppsTab(
                macros = macros,
                installedApps = settingsUiState.installedApps,
                onSaveMacros = { updated, feedback ->
                    AssistantRuntimeBus.saveMacros(updated)
                    if (!feedback.isNullOrBlank()) {
                        AssistantRuntimeBus.showSnackbar(feedback)
                    }
                },
                onRunCommand = {
                    onSelectTab(0)
                    AssistantRuntimeBus.handleCommandTranscript(it)
                }
            )
            2 -> HistoryTab(
                history = history,
                onReplay = {
                    onSelectTab(0)
                    AssistantRuntimeBus.handleCommandTranscript(it)
                },
                onDeleteEntry = { entry ->
                    val deleted = AssistantRuntimeBus.deleteHistoryEntry(entry.id)
                    if (deleted != null) {
                        AssistantRuntimeBus.showSnackbar(
                            message = "已刪除這筆執行紀錄",
                            actionLabel = "復原",
                            onAction = {
                                AssistantRuntimeBus.restoreHistoryEntry(deleted)
                            }
                        )
                    }
                },
                onClearHistory = {
                    AssistantRuntimeBus.clearHistory()
                    AssistantRuntimeBus.showSnackbar("已清除所有指令執行紀錄")
                }
            )
            else -> SettingsTabHost(
                activity = activity,
                isStandbyActive = commandCenterState.isStandbyActive,
                uiState = settingsUiState
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VoiceShortcutsTopAppBar(orbState: CockpitOrbState, scrollBehavior: TopAppBarScrollBehavior) {
    TopAppBar(
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = MaterialTheme.colorScheme.surface,
            scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                VoiceShortcutsLogoMark(size = 26.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "語音捷徑",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            }
        },
        actions = {
            StandbyStatusPill(
                orbState = orbState,
                modifier = Modifier.padding(end = 12.dp)
            )
        }
    )
}

@Composable
private fun StandbyStatusPill(orbState: CockpitOrbState, modifier: Modifier = Modifier) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    val dotColor = when (orbState) {
        CockpitOrbState.IDLE -> MaterialTheme.colorScheme.outline
        CockpitOrbState.STANDBY -> brandColors.statusGreen
        CockpitOrbState.SINGLE_SHOT -> brandColors.statusBlue
        CockpitOrbState.PROCESSING -> brandColors.statusBlueBright
        CockpitOrbState.YIELDING -> brandColors.statusYellow
        CockpitOrbState.SAFETY_COUNTDOWN -> brandColors.statusRed
        CockpitOrbState.EXECUTING -> brandColors.statusGreen
    }
    val containerColor = when (orbState) {
        CockpitOrbState.IDLE -> MaterialTheme.colorScheme.surfaceContainer
        CockpitOrbState.YIELDING -> brandColors.yellowContainer
        CockpitOrbState.SAFETY_COUNTDOWN -> brandColors.redContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val textColor = when (orbState) {
        CockpitOrbState.YIELDING -> brandColors.onYellowContainer
        CockpitOrbState.SAFETY_COUNTDOWN -> brandColors.onRedContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor,
        border = BorderStroke(
            width = 1.dp,
            color = dotColor.copy(alpha = if (orbState == CockpitOrbState.IDLE) 0.35f else 0.55f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = UiDisplayLabels.statusPillLabel(orbState),
                style = MaterialTheme.typography.labelSmall,
                color = textColor
            )
        }
    }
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
    val focusManager = LocalFocusManager.current
    val restartStandbyIfActive = {
        if (isStandbyActive && activity.hasAudioPermission()) {
            VoiceStandbyService.startStandby(activity)
        }
    }
    SettingsAndGuideTab(
        uiState = uiState,
        callbacks = SettingsCallbacks(
            onUpdateSettings = { updated, feedback ->
                val previous = uiState.settings
                focusManager.clearFocus()
                AssistantRuntimeBus.updateSettings(updated)
                if (!feedback.isNullOrBlank()) {
                    AssistantRuntimeBus.showSnackbar(feedback)
                }
                if (requiresStandbyRestart(previous, updated)) {
                    restartStandbyIfActive()
                }
            },
            onApplyApiKey = { key ->
                focusManager.clearFocus()
                AssistantRuntimeBus.validateAndApplyApiKey(key, onApplied = restartStandbyIfActive)
            },
            onRemoveApiKey = {
                focusManager.clearFocus()
                AssistantRuntimeBus.removeAppliedApiKey(onRemoved = restartStandbyIfActive)
            },
            onApplyNotionToken = { token ->
                focusManager.clearFocus()
                AssistantRuntimeBus.validateAndApplyNotionToken(token)
            },
            onRemoveNotionToken = {
                focusManager.clearFocus()
                AssistantRuntimeBus.removeAppliedNotionToken()
            },
            onSaveWebhooks = { updated ->
                focusManager.clearFocus()
                val isRemoval = updated.size < uiState.webhooks.size
                AssistantRuntimeBus.saveWebhooks(updated)
                AssistantRuntimeBus.showSnackbar(
                    if (isRemoval) "已刪除 Webhook 捷徑" else "已新增 Webhook 捷徑"
                )
            },
            onTestWebhook = { hook ->
                focusManager.clearFocus()
                AssistantRuntimeBus.testWebhook(hook)
            },
            onSaveContactAliases = { updated ->
                focusManager.clearFocus()
                val isRemoval = updated.size < uiState.contactAliases.size
                AssistantRuntimeBus.saveContactAliases(updated)
                AssistantRuntimeBus.showSnackbar(
                    if (isRemoval) "已刪除聯絡人別名" else "已新增聯絡人別名對應"
                )
            },
            onCaptureUiSnapshot = {
                focusManager.clearFocus()
                val started = UiAutomationAccessibilityService.requestDelayedUiSnapshot()
                AssistantRuntimeBus.showSnackbar(
                    if (started) {
                        "請在 5 秒內切到目標 App，擷取後會顯示於此卡片並可一鍵複製或分享"
                    } else {
                        "無障礙服務尚未就緒，請先確認已啟用"
                    }
                )
            },
            onCopyUiSnapshot = { snapshotText ->
                focusManager.clearFocus()
                AssistantRuntimeBus.showSnackbar("已複製完整快照（${snapshotText.length} 字）")
            },
            onShareUiSnapshot = { snapshotText ->
                focusManager.clearFocus()
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "語音捷徑 UI Snapshot")
                    putExtra(Intent.EXTRA_TEXT, snapshotText)
                }
                activity.startActivity(Intent.createChooser(shareIntent, "分享畫面元件快照"))
            },
            onClearUiSnapshot = {
                focusManager.clearFocus()
                AssistantRuntimeBus.updateLastUiSnapshot(null)
            },
            onOpenAccessibilitySettings = {
                focusManager.clearFocus()
                activity.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            },
            onOpenSecuritySettings = {
                focusManager.clearFocus()
                activity.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS))
            },
            onOpenExternalUrl = { url ->
                focusManager.clearFocus()
                val outcome = ExternalBrowserLauncher.openUrlInChromeOrBrowser(activity, url)
                if (outcome == ExternalBrowserLauncher.LaunchOutcome.NO_BROWSER_FOUND) {
                    AssistantRuntimeBus.showSnackbar("找不到外部瀏覽器，請先安裝 Chrome")
                }
            },
            onCheckOrInstallUpdate = {
                focusManager.clearFocus()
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
private fun VoiceShortcutsBottomNavBar(selectedTab: Int, onSelectTab: (Int) -> Unit) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 0.dp
    ) {
        NavigationBarItem(
            selected = selectedTab == 0,
            onClick = { onSelectTab(0) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 0) Icons.Filled.Mic else Icons.Outlined.Mic,
                    contentDescription = null
                )
            },
            label = { Text("待命中心") }
        )
        NavigationBarItem(
            selected = selectedTab == 1,
            onClick = { onSelectTab(1) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 1) {
                        Icons.Filled.AutoAwesome
                    } else {
                        Icons.Outlined.AutoAwesome
                    },
                    contentDescription = null
                )
            },
            label = { Text("自訂捷徑") }
        )
        NavigationBarItem(
            selected = selectedTab == 2,
            onClick = { onSelectTab(2) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 2) Icons.Filled.History else Icons.Outlined.History,
                    contentDescription = null
                )
            },
            label = { Text("紀錄") }
        )
        NavigationBarItem(
            selected = selectedTab == 3,
            onClick = { onSelectTab(3) },
            icon = {
                Icon(
                    imageVector = if (selectedTab == 3) Icons.Filled.Settings else Icons.Outlined.Settings,
                    contentDescription = null
                )
            },
            label = { Text("設定") }
        )
    }
}

internal fun requiresStandbyRestart(previous: AppSettings, updated: AppSettings): Boolean = previous.wakePhrases != updated.wakePhrases ||
    previous.listeningMode != updated.listeningMode ||
    previous.zeroInterruptAudioMode != updated.zeroInterruptAudioMode ||
    previous.autoYieldDuringMediaPlayback != updated.autoYieldDuringMediaPlayback ||
    previous.vadSensitivityRms != updated.vadSensitivityRms ||
    previous.geminiModel != updated.geminiModel
