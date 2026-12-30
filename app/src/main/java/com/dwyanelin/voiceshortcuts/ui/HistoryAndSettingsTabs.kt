package com.dwyanelin.voiceshortcuts.ui

import android.os.Build
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.voiceshortcuts.data.GeminiIntentClient
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandHistoryEntry
import com.dwyanelin.voiceshortcuts.domain.model.ThemeMode
import com.dwyanelin.voiceshortcuts.service.ApiKeyUiState
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState
import com.dwyanelin.voiceshortcuts.service.UiSnapshotReport
import com.dwyanelin.voiceshortcuts.ui.theme.ConfirmDestructiveDialog
import com.dwyanelin.voiceshortcuts.ui.theme.LocalVoiceShortcutsBrandColors
import com.dwyanelin.voiceshortcuts.ui.theme.SectionHeader
import com.dwyanelin.voiceshortcuts.ui.theme.VerifiedCredentialBanner
import com.dwyanelin.voiceshortcuts.ui.theme.tabular
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryTab(
    history: List<CommandHistoryEntry>,
    onReplay: (String) -> Unit,
    onDeleteEntry: (CommandHistoryEntry) -> Unit,
    onClearHistory: () -> Unit
) {
    val formatter = remember { SimpleDateFormat("MM/dd HH:mm:ss", Locale.TAIWAN) }
    val listState = rememberLazyListState()
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "指令執行紀錄（${history.size}）",
                style = MaterialTheme.typography.titleMedium.tabular(),
                fontWeight = FontWeight.Bold
            )
            if (history.isNotEmpty()) {
                OutlinedButton(onClick = { showClearConfirm = true }) {
                    Text("清除紀錄")
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))

        if (history.isEmpty()) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Outlined.History,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(36.dp)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "尚無指令執行紀錄",
                        style = MaterialTheme.typography.titleSmall
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "回到待命中心說一句語音指令，或直接點選範例指令即可立即體驗。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                }
            }
        } else {
            LazyColumn(
                state = listState,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(history, key = { it.id }) { item ->
                    HistoryEntryCard(
                        item = item,
                        formattedTime = formatter.format(Date(item.timestampEpochMs)),
                        onReplay = { onReplay(item.rawTranscript) },
                        onDelete = { onDeleteEntry(item) }
                    )
                }
            }
        }
    }

    if (showClearConfirm) {
        ConfirmDestructiveDialog(
            title = "清除所有執行紀錄",
            message = "確定要清除全部 ${history.size} 筆指令執行紀錄嗎？此操作無法復原。",
            confirmLabel = "確認清除",
            onConfirm = {
                showClearConfirm = false
                onClearHistory()
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun HistoryEntryCard(item: CommandHistoryEntry, formattedTime: String, onReplay: () -> Unit, onDelete: () -> Unit) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    val currentOnDelete by rememberUpdatedState(onDelete)
    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { targetValue ->
            if (targetValue == SwipeToDismissBoxValue.EndToStart) {
                currentOnDelete()
                true
            } else {
                false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        modifier = Modifier.semantics {
            customActions = listOf(
                CustomAccessibilityAction(label = "刪除這筆紀錄") {
                    currentOnDelete()
                    true
                }
            )
        },
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        backgroundContent = {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.errorContainer)
                    .padding(horizontal = 20.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = item.rawTranscript, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = item.resolvedSummary,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (item.succeeded) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            brandColors.statusYellow
                        }
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "$formattedTime · " +
                            "${UiDisplayLabels.historyActionLabel(item.actionType, item.stepActionTypes)} · " +
                            "${UiDisplayLabels.historySourceLabel(item.sourceEngine, item.speechModel)} · ${item.latencyMs}ms",
                        style = MaterialTheme.typography.labelSmall.tabular(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onReplay) {
                    Icon(
                        imageVector = Icons.Default.Replay,
                        contentDescription = "重新執行",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
fun SettingsAndGuideTab(uiState: SettingsUiState, callbacks: SettingsCallbacks) {
    val settings = uiState.settings
    var wakeWordsDraft by rememberSaveable(settings.wakePhrases) {
        mutableStateOf(settings.wakePhrases.joinToString(", "))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SectionHeader(title = "語音待命與 Google AI 引擎")

        SmartUnlockGuideCard(onOpenSecuritySettings = callbacks.onOpenSecuritySettings)

        VoiceEngineSettingsCard(
            apiKeyState = uiState.apiKeyState,
            settings = settings,
            onToggleZeroInterrupt = { enabled ->
                callbacks.onUpdateSettings(
                    settings.copy(zeroInterruptAudioMode = enabled),
                    if (enabled) "已啟用零打斷座艙引擎" else "已暫切回免費系統語音（播音樂自動避讓）"
                )
            },
            onSelectModel = { model ->
                val displayModel = GeminiIntentClient.displayName(model)
                callbacks.onUpdateSettings(settings.copy(geminiModel = model), "已切換模型為 $displayModel")
            },
            onApplyKey = callbacks.onApplyApiKey,
            onRemoveKey = callbacks.onRemoveApiKey,
            onOpenExternalUrl = callbacks.onOpenExternalUrl
        )

        WakeWordsCard(
            wakeWordsDraft = wakeWordsDraft,
            savedPhrases = settings.wakePhrases,
            onDraftChange = { wakeWordsDraft = it },
            onSave = { parsed ->
                callbacks.onUpdateSettings(
                    settings.copy(wakePhrases = parsed),
                    "已儲存自訂喚醒詞"
                )
            }
        )

        SectionHeader(title = "個人生產力與預設應用程式")

        NotionIntegrationCard(
            notionTokenState = uiState.notionTokenState,
            settings = settings,
            onApplyToken = callbacks.onApplyNotionToken,
            onRemoveToken = callbacks.onRemoveNotionToken,
            onOpenExternalUrl = callbacks.onOpenExternalUrl,
            onSaveTargets = { todoUrl, ideaUrl, feedback ->
                callbacks.onUpdateSettings(
                    settings.copy(notionTodoTarget = todoUrl, notionIdeaTarget = ideaUrl),
                    feedback
                )
            }
        )

        MediaDefaultsCard(
            settings = settings,
            installedApps = uiState.installedApps,
            onSelectVideoPackage = { pkg, name ->
                callbacks.onUpdateSettings(
                    settings.copy(defaultVideoPackage = pkg),
                    "已將預設影片 App 設為 $name"
                )
            },
            onSelectMusicPackage = { pkg, name ->
                callbacks.onUpdateSettings(
                    settings.copy(defaultMusicPackage = pkg),
                    "已將預設音樂 App 設為 $name"
                )
            }
        )

        ContactAliasesCard(
            aliases = uiState.contactAliases,
            onSaveAliases = callbacks.onSaveContactAliases
        )

        SectionHeader(title = "無障礙自動化、智慧家庭與安全防護")

        AccessibilitySetupCard(
            settings = settings,
            serviceActive = uiState.accessibilityActive,
            lastUiSnapshot = uiState.lastUiSnapshot,
            callbacks = callbacks
        )

        SettingToggleCard(
            title = "語音播報回饋（TTS）",
            subtitle = "不看螢幕也能聽見語音捷徑回報執行進度",
            checked = settings.ttsEnabled,
            onCheckedChange = { callbacks.onUpdateSettings(settings.copy(ttsEnabled = it), null) }
        )

        SettingToggleCard(
            title = "3 秒防誤觸安全鎖",
            subtitle = "撥打電話或傳送訊息前保留 3 秒緩衝，防止背景雜音誤觸",
            checked = settings.safetyConfirmationEnabled,
            onCheckedChange = {
                callbacks.onUpdateSettings(settings.copy(safetyConfirmationEnabled = it), null)
            }
        )

        WebhookShortcutsCard(
            webhooks = uiState.webhooks,
            onSaveWebhooks = callbacks.onSaveWebhooks,
            onTestWebhook = callbacks.onTestWebhook
        )

        SectionHeader(title = "外觀與主題")

        AppearanceSettingsCard(
            themeMode = settings.themeMode,
            dynamicColorEnabled = settings.dynamicColorEnabled,
            supportsDynamicColor = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
            onSelectThemeMode = { mode ->
                if (mode != settings.themeMode) {
                    callbacks.onUpdateSettings(
                        settings.copy(themeMode = mode),
                        UiDisplayLabels.themeModeAppliedMessage(mode)
                    )
                }
            },
            onToggleDynamicColor = { enabled ->
                callbacks.onUpdateSettings(
                    settings.copy(dynamicColorEnabled = enabled),
                    if (enabled) "已開啟 Material You 動態色彩" else "已切回 Google 原生色票"
                )
            }
        )

        SectionHeader(title = "版本資訊與自動更新")

        AppVersionUpdateCard(
            updateState = uiState.updateState,
            onCheckOrInstallUpdate = callbacks.onCheckOrInstallUpdate
        )
    }
}

@Composable
private fun WakeWordsCard(
    wakeWordsDraft: String,
    savedPhrases: List<String>,
    onDraftChange: (String) -> Unit,
    onSave: (List<String>) -> Unit
) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    val focusManager = LocalFocusManager.current
    val formState = remember(wakeWordsDraft, savedPhrases) {
        SettingsFormValidation.evaluateWakeWords(wakeWordsDraft, savedPhrases)
    }
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("自訂喚醒詞（以逗號分隔）", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = wakeWordsDraft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                isError = formState.isEmptyError,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(
                    onDone = {
                        focusManager.clearFocus()
                        if (formState.canSave) {
                            onSave(formState.parsedPhrases)
                        }
                    }
                ),
                trailingIcon = when {
                    formState.isEmptyError -> {
                        {
                            Icon(
                                imageVector = Icons.Default.ErrorOutline,
                                contentDescription = "喚醒詞不可為空",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                    formState.isSaved -> {
                        {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = "已儲存喚醒詞",
                                tint = brandColors.statusGreen
                            )
                        }
                    }
                    else -> null
                },
                supportingText = {
                    Text(
                        text = formState.supportingText,
                        color = when {
                            formState.isEmptyError -> MaterialTheme.colorScheme.error
                            formState.isSaved -> brandColors.statusGreen
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(
                onClick = {
                    focusManager.clearFocus()
                    onSave(formState.parsedPhrases)
                },
                enabled = formState.canSave,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                if (formState.isSaved) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                }
                Text(formState.buttonLabel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSettingsCard(
    themeMode: ThemeMode,
    dynamicColorEnabled: Boolean,
    supportsDynamicColor: Boolean,
    onSelectThemeMode: (ThemeMode) -> Unit,
    onToggleDynamicColor: (Boolean) -> Unit
) {
    val themeOptions = listOf(ThemeMode.SYSTEM, ThemeMode.LIGHT, ThemeMode.DARK)
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = "主題模式", fontWeight = FontWeight.Bold)
            Text(
                text = "預設跟隨系統設定，也可隨時一鍵切換為淺色或深色介面",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                themeOptions.forEachIndexed { index, mode ->
                    val selected = themeMode == mode
                    val modeIcon = when (mode) {
                        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
                        ThemeMode.LIGHT -> Icons.Outlined.LightMode
                        ThemeMode.DARK -> Icons.Outlined.DarkMode
                    }
                    SegmentedButton(
                        selected = selected,
                        onClick = { onSelectThemeMode(mode) },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = themeOptions.size),
                        icon = {
                            SegmentedButtonDefaults.Icon(
                                active = selected,
                                inactiveContent = {
                                    Icon(
                                        imageVector = modeIcon,
                                        contentDescription = null,
                                        modifier = Modifier.size(SegmentedButtonDefaults.IconSize)
                                    )
                                }
                            )
                        },
                        label = {
                            Text(
                                text = UiDisplayLabels.themeModeLabel(mode),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    )
                }
            }
            if (supportsDynamicColor) {
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = "動態色彩（跟隨桌布）", fontWeight = FontWeight.SemiBold)
                        Text(
                            text = "套用 Android 桌布 Material You 色系，關閉時使用 Google 原生色票",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = dynamicColorEnabled,
                        onCheckedChange = onToggleDynamicColor
                    )
                }
            }
        }
    }
}

@Composable
private fun AppVersionUpdateCard(updateState: AppUpdateUiState, onCheckOrInstallUpdate: () -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "App 版本與一鍵自動更新（目前 v${updateState.currentVersion}）",
                style = MaterialTheme.typography.titleSmall.tabular(),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = updateState.statusMessage
                    ?: "透過 Google Play 應用程式內更新自動檢查新版本，也可點下方按鈕手動檢查。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(10.dp))
            val progress = updateState.downloadProgress
            if (progress != null) {
                LinearProgressIndicator(
                    progress = { progress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "下載進度：$progress%",
                    style = MaterialTheme.typography.labelSmall.tabular()
                )
            } else {
                val hasNew = updateState.availableUpdate != null
                Button(
                    onClick = onCheckOrInstallUpdate,
                    enabled = !updateState.isChecking
                ) {
                    Text(
                        when {
                            updateState.isChecking -> "檢查中…"
                            updateState.isReadyToInstall -> "重新啟動並完成更新"
                            hasNew -> "透過 Google Play 背景更新"
                            else -> "檢查 Google Play 更新"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun SmartUnlockGuideCard(onOpenSecuritySettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "免按指紋黃金秘訣：開啟 Android 延伸解鎖",
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "將住家位置、辦公室或隨身藍牙耳機／手錶加入系統「延伸解鎖（Smart Lock）」，" +
                    "即可在安全環境下省去指紋解鎖，實現真正的零接觸開口即執行！",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenSecuritySettings) {
                Text("前往系統安全性設定", color = MaterialTheme.colorScheme.onPrimaryContainer)
            }
        }
    }
}

@Composable
private fun SettingToggleCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, fontWeight = FontWeight.SemiBold)
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(checked = checked, onCheckedChange = onCheckedChange)
        }
    }
}

@Composable
private fun AccessibilitySetupCard(
    settings: AppSettings,
    serviceActive: Boolean,
    lastUiSnapshot: UiSnapshotReport?,
    callbacks: SettingsCallbacks
) {
    val enabledInPrefs = settings.autoAccessibilityEnabled
    val brandColors = LocalVoiceShortcutsBrandColors.current
    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("多步驟無障礙自動操作（IG / LINE / 蝦皮 / Uber Eats）", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (serviceActive) "系統無障礙服務已啟用" else "尚未於系統無障礙設定中開啟",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (serviceActive) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            brandColors.statusYellow
                        }
                    )
                }
                Switch(
                    checked = enabledInPrefs,
                    onCheckedChange = {
                        callbacks.onUpdateSettings(
                            settings.copy(autoAccessibilityEnabled = it),
                            null
                        )
                    }
                )
            }
            if (enabledInPrefs && !serviceActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = brandColors.yellowContainer,
                    border = BorderStroke(1.dp, brandColors.statusYellow.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.WarningAmber,
                            contentDescription = null,
                            tint = brandColors.statusYellow,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "已開啟偏好設定，但尚未於 Android 系統無障礙設定授權啟用服務。",
                            style = MaterialTheme.typography.bodySmall,
                            color = brandColors.onYellowContainer
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = callbacks.onOpenAccessibilitySettings, modifier = Modifier.fillMaxWidth()) {
                Text("開啟 Android 無障礙設定頁")
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = callbacks.onCaptureUiSnapshot,
                enabled = serviceActive,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("5 秒後擷取目前畫面元件（App 改版對齊用）")
            }
            if (lastUiSnapshot != null) {
                Spacer(modifier = Modifier.height(12.dp))
                UiSnapshotPreviewPanel(
                    snapshot = lastUiSnapshot,
                    onCopy = { callbacks.onCopyUiSnapshot(lastUiSnapshot.text) },
                    onShare = { callbacks.onShareUiSnapshot(lastUiSnapshot.text) },
                    onClear = callbacks.onClearUiSnapshot
                )
            }
        }
    }
}

@Composable
private fun UiSnapshotPreviewPanel(snapshot: UiSnapshotReport, onCopy: () -> Unit, onShare: () -> Unit, onClear: () -> Unit) {
    val clipboardManager = LocalClipboardManager.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "最近擷取：${snapshot.nodeCount} 個元件／${snapshot.windowCount} 個視窗（${snapshot.text.length} 字）",
                    style = MaterialTheme.typography.labelMedium.tabular(),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear) {
                    Text("清除")
                }
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp),
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                SelectionContainer {
                    Text(
                        text = snapshot.text,
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(10.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(snapshot.text))
                        onCopy()
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("複製快照", maxLines = 1, softWrap = false)
                }
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("分享快照", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun VoiceEngineSettingsCard(
    apiKeyState: ApiKeyUiState,
    settings: AppSettings,
    onToggleZeroInterrupt: (Boolean) -> Unit,
    onSelectModel: (String) -> Unit,
    onApplyKey: (String) -> Unit,
    onRemoveKey: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("語音引擎與 Gemini 設定", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            VoiceEngineStatusBanner(
                hasGeminiKey = apiKeyState.isApplied,
                zeroInterruptEnabled = settings.zeroInterruptAudioMode
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = "填入個人 Google AI Studio 金鑰後，即可解鎖「零打斷座艙引擎」（耳機／車機播歌不中斷，手機外放自動避讓，收音靈敏度隨環境自動調節）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))

            AnimatedContent(
                targetState = apiKeyState.isApplied,
                transitionSpec = { fadeIn() togetherWith fadeOut() },
                label = "api_key_state_transition"
            ) { applied ->
                if (applied) {
                    VerifiedCredentialBanner(
                        title = "Gemini API 金鑰已套用",
                        maskedValue = apiKeyState.maskedKey,
                        subtitle = "已由 Android Keystore 硬體加密鎖定",
                        removeContentDescription = "移除並取消套用 API 金鑰",
                        onRemove = {
                            apiKeyDraft = ""
                            onRemoveKey()
                        }
                    )
                } else {
                    ApiKeyInputForm(
                        draft = apiKeyDraft,
                        passwordVisible = passwordVisible,
                        isValidating = apiKeyState.isValidating,
                        errorMessage = apiKeyState.errorMessage,
                        onDraftChange = { apiKeyDraft = it },
                        onToggleVisibility = { passwordVisible = !passwordVisible },
                        onApply = { onApplyKey(apiKeyDraft) },
                        onOpenGetKeyPage = {
                            onOpenExternalUrl(ExternalBrowserLauncher.GEMINI_API_KEY_URL)
                        }
                    )
                }
            }

            AnimatedVisibility(
                visible = apiKeyState.isApplied,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Spacer(modifier = Modifier.height(12.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("零打斷座艙引擎（不暫停 YouTube）", fontWeight = FontWeight.SemiBold)
                            Text(
                                text = if (settings.zeroInterruptAudioMode) {
                                    "耳機／車機播歌不中斷，手機喇叭外放自動避讓；收音靈敏度隨環境自動調節"
                                } else {
                                    "已暫切回免費系統語音（播音樂自動避讓），不消耗 Gemini API 額度"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = settings.zeroInterruptAudioMode,
                            onCheckedChange = onToggleZeroInterrupt
                        )
                    }

                    AnimatedVisibility(
                        visible = settings.zeroInterruptAudioMode,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Column {
                            Spacer(modifier = Modifier.height(12.dp))
                            val fallbackModelLabel = GeminiIntentClient.displayName(
                                GeminiIntentClient.resolveAudioModelPair(settings.geminiModel).last()
                            )
                            Text(
                                text = "選擇語音主力模型（高負載將自動備援至 $fallbackModelLabel）：",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                GeminiIntentClient.supportedModels.forEach { (modelId, label) ->
                                    FilterChip(
                                        selected = settings.geminiModel == modelId,
                                        onClick = { onSelectModel(modelId) },
                                        label = { Text(label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceEngineStatusBanner(hasGeminiKey: Boolean, zeroInterruptEnabled: Boolean) {
    val isZeroInterruptActive = hasGeminiKey && zeroInterruptEnabled
    val containerColor = if (isZeroInterruptActive) {
        MaterialTheme.colorScheme.tertiaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = if (isZeroInterruptActive) {
        MaterialTheme.colorScheme.onTertiaryContainer
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusText = when {
        isZeroInterruptActive -> "目前引擎：零打斷座艙引擎 · 播歌不中斷 · 自動環境抗噪"
        hasGeminiKey -> "目前引擎：免費系統語音 · 播音樂自動避讓（不消耗 API 額度）"
        else -> "目前引擎：免費系統語音 · 播音樂自動避讓"
    }
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (isZeroInterruptActive) Icons.Default.GraphicEq else Icons.Default.Shield,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelMedium,
                color = contentColor
            )
        }
    }
}

@Composable
private fun ApiKeyInputForm(
    draft: String,
    passwordVisible: Boolean,
    isValidating: Boolean,
    errorMessage: String?,
    onDraftChange: (String) -> Unit,
    onToggleVisibility: () -> Unit,
    onApply: () -> Unit,
    onOpenGetKeyPage: () -> Unit
) {
    val focusManager = LocalFocusManager.current
    Column {
        OutlinedButton(
            onClick = onOpenGetKeyPage,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("前往 Google AI Studio 取得金鑰")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            enabled = !isValidating,
            isError = errorMessage != null,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(
                onDone = {
                    focusManager.clearFocus()
                    if (draft.isNotBlank() && !isValidating) {
                        onApply()
                    }
                }
            ),
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            label = { Text("貼上 Gemini API 金鑰（AIzaSy... 或 AQ....）") },
            supportingText = if (errorMessage != null) {
                { Text(text = errorMessage, color = MaterialTheme.colorScheme.error) }
            } else {
                null
            },
            trailingIcon = {
                IconButton(onClick = onToggleVisibility) {
                    Icon(
                        imageVector = if (passwordVisible) {
                            Icons.Default.VisibilityOff
                        } else {
                            Icons.Default.Visibility
                        },
                        contentDescription = if (passwordVisible) "隱藏金鑰" else "顯示金鑰"
                    )
                }
            }
        )
        Spacer(modifier = Modifier.height(10.dp))
        Button(
            onClick = onApply,
            enabled = draft.isNotBlank() && !isValidating,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        ) {
            if (isValidating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = MaterialTheme.colorScheme.onPrimary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("正在向 Google 驗證金鑰…")
            } else {
                Text("驗證並套用金鑰")
            }
        }
    }
}
