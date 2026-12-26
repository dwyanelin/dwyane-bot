package com.dwyanelin.dwyanebot.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.dwyanebot.domain.model.AssistantStatus
import com.dwyanelin.dwyanebot.domain.model.ListeningMode
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.service.PendingConfirmation

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandCenterTab(
    uiState: CommandCenterUiState,
    onToggleStandby: () -> Unit,
    onSingleShotListen: () -> Unit,
    onChangeMode: (ListeningMode) -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onConfirmSafety: () -> Unit,
    onCancelSafety: () -> Unit,
    onInstallUpdate: () -> Unit = {}
) {
    val status = uiState.status
    val isStandbyActive = uiState.isStandbyActive
    val liveTranscript = uiState.liveTranscript
    val lastParsedCommand = uiState.lastParsedCommand
    val pendingConfirmation = uiState.pendingConfirmation
    val settings = uiState.settings
    var manualInput by remember { mutableStateOf("") }
    val quickSamples = listOf(
        "導航去台北 101",
        "在 YouTube 搜尋周杰倫晴天",
        "設定 5 分鐘計時器",
        "設明天早上七點半的鬧鐘",
        "打開 LINE",
        "打開蝦皮搜尋無線耳機"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val availableUpdate = uiState.updateState.availableUpdate
        if (availableUpdate != null || uiState.updateState.isReadyToInstall) {
            UpdateAvailableBanner(
                latestVersion = availableUpdate?.latestVersion ?: uiState.updateState.currentVersion,
                downloadProgress = uiState.updateState.downloadProgress,
                isReadyToInstall = uiState.updateState.isReadyToInstall,
                statusMessage = uiState.updateState.statusMessage,
                onInstallUpdate = onInstallUpdate
            )
            Spacer(modifier = Modifier.height(14.dp))
        }

        if (pendingConfirmation != null) {
            SafetyConfirmationCard(
                pending = pendingConfirmation,
                onConfirm = onConfirmSafety,
                onCancel = onCancelSafety
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        VoiceOrbSection(
            status = status,
            isStandbyActive = isStandbyActive,
            activeEngineLabel = uiState.activeEngineLabel,
            listeningMode = settings.listeningMode,
            onToggleStandby = onToggleStandby,
            onSingleShotListen = onSingleShotListen
        )

        Spacer(modifier = Modifier.height(16.dp))
        ModeSelectorRow(currentMode = settings.listeningMode, onChangeMode = onChangeMode)

        Spacer(modifier = Modifier.height(16.dp))
        TranscriptFeedbackCard(
            liveTranscript = liveTranscript,
            lastParsed = lastParsedCommand
        )

        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = manualInput,
            onValueChange = { manualInput = it },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            singleLine = true,
            label = { Text("文字模擬測試指令（開會靜音時也可直接輸入）") },
            trailingIcon = {
                IconButton(
                    onClick = {
                        if (manualInput.isNotBlank()) {
                            onSubmitTextCommand(manualInput)
                            manualInput = ""
                        }
                    }
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "送出指令")
                }
            }
        )

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "一鍵體驗常用指令",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.align(Alignment.Start)
        )
        Spacer(modifier = Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            quickSamples.forEach { sample ->
                AssistChip(
                    onClick = { onSubmitTextCommand(sample) },
                    label = { Text(sample) },
                    leadingIcon = {
                        Icon(
                            Icons.Default.Bolt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun UpdateAvailableBanner(
    latestVersion: String,
    downloadProgress: Int?,
    isReadyToInstall: Boolean,
    statusMessage: String?,
    onInstallUpdate: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = if (isReadyToInstall) {
                    "新版更新已下載就緒"
                } else {
                    "發現新版 Dwyane Bot（$latestVersion）"
                },
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            if (!statusMessage.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            if (downloadProgress != null) {
                LinearProgressIndicator(
                    progress = { downloadProgress / 100f },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "下載中 $downloadProgress%…",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            } else {
                Button(onClick = onInstallUpdate) {
                    Text(
                        if (isReadyToInstall) {
                            "重新啟動並完成更新"
                        } else {
                            "透過 Google Play 更新"
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceOrbSection(
    status: AssistantStatus,
    isStandbyActive: Boolean,
    activeEngineLabel: String,
    listeningMode: ListeningMode,
    onToggleStandby: () -> Unit,
    onSingleShotListen: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = if (isStandbyActive) 1.12f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(1300, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val orbColors = if (isStandbyActive) {
        listOf(Color(0xFF38BDF8), Color(0xFF6366F1), Color(0xFF0EA5E9))
    } else {
        listOf(Color(0xFF1E293B), Color(0xFF334155))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(top = 8.dp)
            .size(168.dp)
    ) {
        Box(
            modifier = Modifier
                .size(156.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(Brush.radialGradient(orbColors.map { it.copy(alpha = 0.28f) }))
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(124.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(orbColors))
                .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                .clickable { onToggleStandby() }
        ) {
            Icon(
                imageVector = if (isStandbyActive) Icons.Default.GraphicEq else Icons.Default.MicOff,
                contentDescription = if (isStandbyActive) "停止語音待命" else "啟動語音待命",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    val headline = when {
        status == AssistantStatus.EXECUTING -> "正在為你執行任務…"
        isStandbyActive && listeningMode == ListeningMode.WAKE_WORD ->
            "隨時待命中 · 說「嘿 Dwyane」喚醒"
        isStandbyActive -> "免喚醒詞連續聆聽中 · 直接開口即執行"
        else -> "點擊光球啟動背景語音隨時待命"
    }
    Text(
        text = headline,
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
    if (isStandbyActive) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = activeEngineLabel,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onToggleStandby) {
            Text(if (isStandbyActive) "停止背景待命" else "開啟隨時待命")
        }
        OutlinedButton(onClick = onSingleShotListen) {
            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("單次收音")
        }
    }
}

@Composable
private fun ModeSelectorRow(currentMode: ListeningMode, onChangeMode: (ListeningMode) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
    ) {
        FilterChip(
            selected = currentMode == ListeningMode.WAKE_WORD,
            onClick = { onChangeMode(ListeningMode.WAKE_WORD) },
            label = { Text("喚醒詞模式（防旁人誤觸）") }
        )
        FilterChip(
            selected = currentMode == ListeningMode.ALWAYS_ON,
            onClick = { onChangeMode(ListeningMode.ALWAYS_ON) },
            label = { Text("免喚醒詞直達（極速）") }
        )
    }
}

@Composable
private fun SafetyConfirmationCard(pending: PendingConfirmation, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF3B1D2A)),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Shield, contentDescription = null, tint = Color(0xFFFCA5A5))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "防誤觸安全鎖 · ${pending.secondsRemaining} 秒後自動執行",
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFFECACA)
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(text = pending.command.spokenReply, color = Color.White)
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981))
                ) {
                    Text("立即執行")
                }
                OutlinedButton(onClick = onCancel) {
                    Text("取消（或喊「取消」）")
                }
            }
        }
    }
}

@Composable
private fun TranscriptFeedbackCard(liveTranscript: String, lastParsed: ParsedCommand?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
        ),
        shape = RoundedCornerShape(18.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "即時語音辨識",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = liveTranscript.ifBlank { "等待語音輸入…（例如：「嘿 Dwyane，導航去台北 101」）" },
                style = MaterialTheme.typography.bodyLarge
            )
            if (lastParsed != null) {
                Spacer(modifier = Modifier.height(10.dp))
                val engineLabel = UiDisplayLabels.engineLabel(lastParsed.sourceEngine)
                val actionLabel = UiDisplayLabels.actionLabel(lastParsed.actionType)
                Text(
                    text = "解析引擎：$engineLabel · 動作：$actionLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = lastParsed.spokenReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
