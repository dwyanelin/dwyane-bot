package com.dwyanelin.dwyanebot.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.CommandHistoryEntry
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryTab(
    history: List<CommandHistoryEntry>,
    onReplay: (String) -> Unit,
    onClearHistory: () -> Unit
) {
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
fun SettingsAndGuideTab(
    settings: AppSettings,
    initialApiKey: String,
    accessibilityActive: Boolean,
    onUpdateSettings: (AppSettings) -> Unit,
    onSaveApiKey: (String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onOpenSecuritySettings: () -> Unit
) {
    var apiKeyDraft by remember(initialApiKey) { mutableStateOf(initialApiKey) }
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
        SmartUnlockGuideCard(onOpenSecuritySettings = onOpenSecuritySettings)

        SettingToggleCard(
            title = "語音播報回饋 (TTS)",
            subtitle = "不看螢幕也能聽見 Dwyane 回報執行進度",
            checked = settings.ttsEnabled,
            onCheckedChange = { onUpdateSettings(settings.copy(ttsEnabled = it)) }
        )

        SettingToggleCard(
            title = "3 秒防誤觸安全鎖",
            subtitle = "撥打電話或傳送訊息前保留 3 秒緩衝，防止背景雜音誤觸",
            checked = settings.safetyConfirmationEnabled,
            onCheckedChange = { onUpdateSettings(settings.copy(safetyConfirmationEnabled = it)) }
        )

        AccessibilitySetupCard(
            enabledInPrefs = settings.autoAccessibilityEnabled,
            serviceActive = accessibilityActive,
            onTogglePref = { onUpdateSettings(settings.copy(autoAccessibilityEnabled = it)) },
            onOpenSettings = onOpenAccessibilitySettings
        )

        Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("自訂喚醒詞（以逗號分隔）", fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                OutlinedTextField(
                    value = wakeWordsDraft,
                    onValueChange = { wakeWordsDraft = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(
                    onClick = {
                        val parsed = wakeWordsDraft.split(",", "，")
                            .map { it.trim() }
                            .filter { it.isNotEmpty() }
                        if (parsed.isNotEmpty()) {
                            onUpdateSettings(settings.copy(wakePhrases = parsed))
                        }
                    }
                ) {
                    Text("儲存喚醒詞")
                }
            }
        }

        GeminiKeyCard(
            apiKeyDraft = apiKeyDraft,
            onDraftChange = { apiKeyDraft = it },
            onSave = { onSaveApiKey(apiKeyDraft) }
        )
    }
}

@Composable
private fun SmartUnlockGuideCard(onOpenSecuritySettings: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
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
private fun SettingToggleCard(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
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
    onOpenSettings: () -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("App 內自動填入搜尋輔助 (選配)", fontWeight = FontWeight.SemiBold)
                    Text(
                        text = if (serviceActive) "系統無障礙服務已啟用" else "尚未於系統無障礙設定中開啟",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Switch(checked = enabledInPrefs, onCheckedChange = onTogglePref)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(onClick = onOpenSettings) {
                Text("開啟 Android 無障礙設定頁")
            }
        }
    }
}

@Composable
private fun GeminiKeyCard(
    apiKeyDraft: String,
    onDraftChange: (String) -> Unit,
    onSave: () -> Unit
) {
    Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Gemini 2.5 Flash AI 智慧大腦 (選配)", fontWeight = FontWeight.Bold)
            Text(
                text = "不填寫亦可 100% 免費離線使用內建繁中引擎；填入個人 Google AI Studio 金鑰後，複雜口語句子將自動升級 AI 推理（以 Android Keystore 硬體加密儲存於本機）。",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = apiKeyDraft,
                onValueChange = onDraftChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                label = { Text("AIzaSy... (Google Gemini API Key)") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            Button(onClick = onSave) {
                Text("加密儲存金鑰")
            }
        }
    }
}
