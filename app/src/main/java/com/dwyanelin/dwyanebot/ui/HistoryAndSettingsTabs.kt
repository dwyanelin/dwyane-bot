package com.dwyanelin.dwyanebot.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.dwyanelin.dwyanebot.BuildConfig
import com.dwyanelin.dwyanebot.data.GeminiIntentClient
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.CommandHistoryEntry
import com.dwyanelin.dwyanebot.service.ApiKeyUiState
import com.dwyanelin.dwyanebot.service.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryTab(history: List<CommandHistoryEntry>, onReplay: (String) -> Unit, onClearHistory: () -> Unit) {
    val formatter = remember { SimpleDateFormat("MM/dd HH:mm:ss", Locale.TAIWAN) }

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
                text = "指令執行紀錄 (${history.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (history.isNotEmpty()) {
                OutlinedButton(onClick = onClearHistory) {
                    Text("清除紀錄")
                }
            }
        }
        Spacer(modifier = Modifier.height(10.dp))

        if (history.isEmpty()) {
            Text(
                text = "尚無執行紀錄。回首頁說一句指令或點選範例晶片即可體驗！",
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(history, key = { it.id }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = item.rawTranscript, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = item.resolvedSummary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = "${formatter.format(Date(item.timestampEpochMs))} · " +
                                        "${item.sourceEngine} · ${item.latencyMs}ms",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(onClick = { onReplay(item.rawTranscript) }) {
                                Icon(Icons.Default.Replay, contentDescription = "重新執行")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsAndGuideTab(uiState: SettingsUiState, callbacks: SettingsCallbacks) {
    val settings = uiState.settings
    var wakeWordsDraft by remember(settings.wakePhrases) {
        mutableStateOf(settings.wakePhrases.joinToString(", "))
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SmartUnlockGuideCard(onOpenSecuritySettings = callbacks.onOpenSecuritySettings)

        NotionIntegrationCard(
            notionTokenState = uiState.notionTokenState,
            settings = settings,
            onApplyToken = callbacks.onApplyNotionToken,
            onRemoveToken = callbacks.onRemoveNotionToken,
            onSaveTargets = { todoUrl, ideaUrl ->
                callbacks.onUpdateSettings(
                    settings.copy(notionTodoTarget = todoUrl, notionIdeaTarget = ideaUrl),
                    "已儲存 Notion 目標網址"
                )
            }
        )

        ContactAliasesCard(
            aliases = uiState.contactAliases,
            onSaveAliases = callbacks.onSaveContactAliases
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

        GeminiKeyCard(
            apiKeyState = uiState.apiKeyState,
            selectedModel = settings.geminiModel,
            onSelectModel = { model ->
                callbacks.onUpdateSettings(settings.copy(geminiModel = model), "已切換模型為 $model")
            },
            onApplyKey = callbacks.onApplyApiKey,
            onRemoveKey = callbacks.onRemoveApiKey
        )

        AudioEngineSettingsCard(
            settings = settings,
            hasGeminiKey = uiState.apiKeyState.isApplied,
            onUpdateSettings = { updated -> callbacks.onUpdateSettings(updated, null) }
        )

        WebhookShortcutsCard(
            webhooks = uiState.webhooks,
            onSaveWebhooks = callbacks.onSaveWebhooks,
            onTestWebhook = callbacks.onTestWebhook
        )

        SettingToggleCard(
            title = "語音播報回饋 (TTS)",
            subtitle = "不看螢幕也能聽見 Dwyane 回報執行進度",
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

        AccessibilitySetupCard(
            enabledInPrefs = settings.autoAccessibilityEnabled,
            serviceActive = uiState.accessibilityActive,
            onTogglePref = {
                callbacks.onUpdateSettings(settings.copy(autoAccessibilityEnabled = it), null)
            },
            onOpenSettings = callbacks.onOpenAccessibilitySettings,
            onCaptureUiSnapshot = callbacks.onCaptureUiSnapshot
        )

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("自訂喚醒詞（以逗號分隔）", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = wakeWordsDraft,
                    onValueChange = { wakeWordsDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val parsed = wakeWordsDraft.split(",", "，")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        if (parsed.isNotEmpty()) {
                            callbacks.onUpdateSettings(
                                settings.copy(wakePhrases = parsed),
                                "已儲存自訂喚醒詞"
                            )
                        }
                    }
                ) {
                    Text("儲存喚醒詞")
                }
            }
        }

        AppVersionUpdateCard(
            updateState = uiState.updateState,
            onCheckOrInstallUpdate = callbacks.onCheckOrInstallUpdate
        )
    }
}

@Composable
private fun AppVersionUpdateCard(updateState: AppUpdateUiState, onCheckOrInstallUpdate: () -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "App 版本與一鍵自動更新（目前 v${updateState.currentVersion}）",
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = updateState.statusMessage ?: if (BuildConfig.ENABLE_IN_APP_APK_INSTALL) {
                    "每次切回前景自動偵測 GitHub 最新版本，也可隨時點下方按鈕手動檢查。"
                } else {
                    "透過 Google Play 應用程式內更新自動檢查新版本，也可點下方按鈕手動檢查。"
                },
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
                Text("下載進度：$progress%", style = MaterialTheme.typography.labelSmall)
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
                            hasNew && BuildConfig.ENABLE_IN_APP_APK_INSTALL ->
                                "立即下載並安裝 v${updateState.availableUpdate?.latestVersion}"
                            hasNew -> "透過 Google Play 背景更新"
                            BuildConfig.ENABLE_IN_APP_APK_INSTALL -> "檢查 GitHub 最新版本"
                            else -> "檢查 Google Play 更新"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioEngineSettingsCard(settings: AppSettings, hasGeminiKey: Boolean, onUpdateSettings: (AppSettings) -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("背景收音與 YouTube 防打斷引擎", fontWeight = FontWeight.Bold)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("零打斷座艙引擎（不暫停 YouTube）", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (hasGeminiKey) {
                            "已啟用：底層 AudioRecord（不搶 AudioFocus）＋ Gemini 音訊直解"
                        } else {
                            "請於上方驗證並套用 Gemini API 金鑰後方可啟用"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(
                    checked = settings.zeroInterruptAudioMode,
                    onCheckedChange = {
                        onUpdateSettings(settings.copy(zeroInterruptAudioMode = it))
                    }
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("未設金鑰時：播音樂自動避讓", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = "偵測到 YouTube / Spotify 播放中時暫停系統收音循環，避免斷斷續續",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = settings.autoYieldDuringMediaPlayback,
                    onCheckedChange = {
                        onUpdateSettings(settings.copy(autoYieldDuringMediaPlayback = it))
                    }
                )
            }
            Text(
                text = "零打斷收音門檻：${settings.vadSensitivityRms} RMS（車內吵雜往右調高，安靜室內往左調低）",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Slider(
                value = settings.vadSensitivityRms.toFloat(),
                onValueChange = {
                    onUpdateSettings(settings.copy(vadSensitivityRms = it.toInt()))
                },
                valueRange = 400f..2500f
            )
        }
    }
}

@Composable
private fun SmartUnlockGuideCard(onOpenSecuritySettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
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
                text = "將住家位置、辦公室或隨身藍牙耳機/手錶加入系統「延伸解鎖 (Smart Lock)」，" +
                    "即可在安全環境下省去指紋解鎖，實現真正的零接觸開口即執行！",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Spacer(modifier = Modifier.height(10.dp))
            OutlinedButton(onClick = onOpenSecuritySettings) {
                Text("前往系統安全性設定")
            }
        }
    }
}

@Composable
private fun SettingToggleCard(title: String, subtitle: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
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
    enabledInPrefs: Boolean,
    serviceActive: Boolean,
    onTogglePref: (Boolean) -> Unit,
    onOpenSettings: () -> Unit,
    onCaptureUiSnapshot: () -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("多步驟無障礙自動操作（IG / LINE / 蝦皮 / Uber Eats）", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (serviceActive) "系統無障礙服務已啟用" else "尚未於系統無障礙設定中開啟",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(checked = enabledInPrefs, onCheckedChange = onTogglePref)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings, modifier = Modifier.fillMaxWidth()) {
                Text("開啟 Android 無障礙設定頁")
            }
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedButton(
                onClick = onCaptureUiSnapshot,
                enabled = serviceActive,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("5 秒後擷取目前畫面元件（App 改版對齊用）")
            }
        }
    }
}

@Composable
private fun GeminiKeyCard(
    apiKeyState: ApiKeyUiState,
    selectedModel: String,
    onSelectModel: (String) -> Unit,
    onApplyKey: (String) -> Unit,
    onRemoveKey: () -> Unit
) {
    var apiKeyDraft by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    Card(shape = RoundedCornerShape(20.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Gemini AI 金鑰與模型設定", fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "填入個人 Google AI Studio 金鑰後，即可解鎖「零打斷音訊直解引擎」（高負載自動備援）與複雜語意推理。",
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
                    AppliedApiKeyCard(
                        maskedKey = apiKeyState.maskedKey,
                        onRemoveKey = {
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
                        onApply = { onApplyKey(apiKeyDraft) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "選擇語音主力模型（高負載將自動切換至官方上一代語音備援 ${GeminiIntentClient.FALLBACK_AUDIO_MODEL}）：",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            GeminiIntentClient.supportedModels.forEach { (modelId, label) ->
                FilterChip(
                    selected = selectedModel == modelId,
                    onClick = { onSelectModel(modelId) },
                    label = { Text(label) }
                )
            }
        }
    }
}

@Composable
private fun AppliedApiKeyCard(maskedKey: String, onRemoveKey: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF0C2A25),
        border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.45f)),
        tonalElevation = 2.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.VerifiedUser,
                contentDescription = "已驗證",
                tint = Color(0xFF34D399),
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Gemini API 金鑰已套用",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFFD1FAE5)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = Color(0xFF065F46)
                    ) {
                        Text(
                            text = "已驗證",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6EE7B7),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = maskedKey,
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFA7F3D0)
                )
                Text(
                    text = "已由 Android Keystore 硬體加密鎖定",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6EE7B7).copy(alpha = 0.8f)
                )
            }
            IconButton(onClick = onRemoveKey) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "移除並取消套用 API 金鑰",
                    tint = Color(0xFFA7F3D0)
                )
            }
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
    onApply: () -> Unit
) {
    Column {
        OutlinedTextField(
            value = draft,
            onValueChange = onDraftChange,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            singleLine = true,
            enabled = !isValidating,
            isError = errorMessage != null,
            visualTransformation = if (passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            label = { Text("貼上 Gemini API Key（AIzaSy... 或 AQ....）") },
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
