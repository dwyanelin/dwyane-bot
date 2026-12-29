package com.dwyanelin.voiceshortcuts.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.PauseCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.service.PendingConfirmation
import com.dwyanelin.voiceshortcuts.ui.theme.GoogleBrandColors
import com.dwyanelin.voiceshortcuts.ui.theme.tabular

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CommandCenterTab(
    uiState: CommandCenterUiState,
    onToggleStandby: () -> Unit,
    onSingleShotListen: () -> Unit,
    onChangeMode: (ListeningMode) -> Unit,
    onSubmitTextCommand: (String) -> Unit,
    onConfirmSafety: () -> Unit,
    onCancelSafety: () -> Unit
) {
    val isStandbyActive = uiState.isStandbyActive
    val liveTranscript = uiState.liveTranscript
    val lastParsedCommand = uiState.lastParsedCommand
    val pendingConfirmation = uiState.pendingConfirmation
    val settings = uiState.settings
    val focusManager = LocalFocusManager.current
    var manualInput by remember { mutableStateOf("") }

    val orbState = UiDisplayLabels.resolveOrbState(
        status = uiState.status,
        isStandbyActive = isStandbyActive,
        activeEngineLabel = uiState.activeEngineLabel,
        hasPendingConfirmation = pendingConfirmation != null
    )

    val quickSamples = listOf(
        "導航去台北 101",
        "在 YouTube 搜尋周杰倫晴天",
        "設定 5 分鐘計時器",
        "設明天早上七點半的鬧鐘",
        "打開 LINE",
        "打開蝦皮搜尋無線耳機"
    )

    val submitManualCommand = {
        val trimmed = manualInput.trim()
        if (trimmed.isNotEmpty()) {
            onSubmitTextCommand(trimmed)
            manualInput = ""
            focusManager.clearFocus()
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (pendingConfirmation != null) {
            SafetyConfirmationCard(
                pending = pendingConfirmation,
                onConfirm = onConfirmSafety,
                onCancel = onCancelSafety
            )
            Spacer(modifier = Modifier.height(16.dp))
        }

        VoiceOrbSection(
            orbState = orbState,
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
            orbState = orbState,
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
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { submitManualCommand() }),
            label = { Text("文字模擬測試指令（開會靜音時也可直接輸入）") },
            trailingIcon = {
                IconButton(
                    onClick = submitManualCommand,
                    enabled = manualInput.isNotBlank()
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "送出指令")
                }
            }
        )

        Spacer(modifier = Modifier.height(18.dp))
        Text(
            text = "一鍵體驗常用指令",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary,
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
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                )
            }
        }
    }
}

@Composable
private fun VoiceOrbSection(
    orbState: CockpitOrbState,
    isStandbyActive: Boolean,
    activeEngineLabel: String,
    listeningMode: ListeningMode,
    onToggleStandby: () -> Unit,
    onSingleShotListen: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "orb_pulse")
    val targetPulse = when (orbState) {
        CockpitOrbState.IDLE -> 1.02f
        CockpitOrbState.YIELDING -> 1.04f
        CockpitOrbState.STANDBY -> 1.11f
        CockpitOrbState.SINGLE_SHOT,
        CockpitOrbState.PROCESSING,
        CockpitOrbState.SAFETY_COUNTDOWN,
        CockpitOrbState.EXECUTING -> 1.15f
    }
    val pulseDuration = when (orbState) {
        CockpitOrbState.PROCESSING,
        CockpitOrbState.SAFETY_COUNTDOWN,
        CockpitOrbState.EXECUTING -> 750
        else -> 1400
    }
    val pulseScale by transition.animateFloat(
        initialValue = 1.0f,
        targetValue = targetPulse,
        animationSpec = infiniteRepeatable(
            animation = tween(pulseDuration, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
    )

    val orbGradient = resolveOrbGradient(orbState)
    val haloColors = resolveHaloGradient(orbState)
    val orbIcon = when (orbState) {
        CockpitOrbState.IDLE -> Icons.Default.MicOff
        CockpitOrbState.STANDBY -> Icons.Default.GraphicEq
        CockpitOrbState.YIELDING -> Icons.Default.PauseCircle
        CockpitOrbState.SINGLE_SHOT -> Icons.Default.Mic
        CockpitOrbState.PROCESSING -> Icons.Default.AutoAwesome
        CockpitOrbState.SAFETY_COUNTDOWN -> Icons.Default.Shield
        CockpitOrbState.EXECUTING -> Icons.Default.Bolt
    }
    val stateDesc = UiDisplayLabels.statusPillLabel(orbState)

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .padding(top = 6.dp)
            .size(172.dp)
    ) {
        Box(
            modifier = Modifier
                .size(160.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(Brush.radialGradient(haloColors))
        )
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(126.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(orbGradient))
                .border(
                    width = 2.dp,
                    brush = Brush.sweepGradient(
                        if (orbState == CockpitOrbState.IDLE) {
                            listOf(
                                MaterialTheme.colorScheme.outlineVariant,
                                MaterialTheme.colorScheme.outlineVariant
                            )
                        } else {
                            listOf(
                                GoogleBrandColors.Blue.copy(alpha = 0.7f),
                                GoogleBrandColors.Red.copy(alpha = 0.7f),
                                GoogleBrandColors.Yellow.copy(alpha = 0.7f),
                                GoogleBrandColors.Green.copy(alpha = 0.7f),
                                GoogleBrandColors.Blue.copy(alpha = 0.7f)
                            )
                        }
                    ),
                    shape = CircleShape
                )
                .semantics { stateDescription = stateDesc }
                .clickable(role = Role.Button) { onToggleStandby() }
        ) {
            Icon(
                imageVector = orbIcon,
                contentDescription = if (isStandbyActive) "停止語音待命" else "啟動語音待命",
                tint = if (orbState == CockpitOrbState.IDLE) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    Color.White
                },
                modifier = Modifier.size(48.dp)
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))
    val headline = when (orbState) {
        CockpitOrbState.SAFETY_COUNTDOWN -> "防誤觸安全確認倒數中…"
        CockpitOrbState.EXECUTING -> "正在為你執行任務…"
        CockpitOrbState.PROCESSING -> "正在解析語音指令…"
        CockpitOrbState.SINGLE_SHOT -> "正在聆聽單次語音指令…"
        CockpitOrbState.YIELDING -> "影音外放自動避讓中 · 戴耳機或停播即自動恢復"
        CockpitOrbState.STANDBY -> if (listeningMode == ListeningMode.WAKE_WORD) {
            "隨時待命中 · 說「嘿語音捷徑」喚醒"
        } else {
            "免喚醒詞連續聆聽中 · 直接開口即執行"
        }
        CockpitOrbState.IDLE -> "點擊光球啟動背景語音隨時待命"
    }
    Text(
        text = headline,
        style = MaterialTheme.typography.titleMedium,
        textAlign = TextAlign.Center
    )
    if (isStandbyActive) {
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = activeEngineLabel,
            style = MaterialTheme.typography.labelMedium,
            color = if (orbState == CockpitOrbState.YIELDING) {
                GoogleBrandColors.YellowDark
            } else {
                MaterialTheme.colorScheme.primary
            },
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Button(onClick = onToggleStandby) {
            Text(if (isStandbyActive) "停止背景待命" else "開啟隨時待命")
        }
        FilledTonalButton(onClick = onSingleShotListen) {
            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("單次收音")
        }
    }
}

@Composable
private fun resolveOrbGradient(orbState: CockpitOrbState): List<Color> = when (orbState) {
    CockpitOrbState.IDLE -> listOf(
        MaterialTheme.colorScheme.surfaceContainerHigh,
        MaterialTheme.colorScheme.surfaceContainer
    )
    CockpitOrbState.STANDBY -> listOf(
        GoogleBrandColors.Blue,
        Color(0xFF1A73E8),
        Color(0xFF174EA6)
    )
    CockpitOrbState.SINGLE_SHOT -> listOf(
        GoogleBrandColors.Blue,
        GoogleBrandColors.Green
    )
    CockpitOrbState.PROCESSING -> listOf(
        GoogleBrandColors.Blue,
        GoogleBrandColors.Red,
        GoogleBrandColors.Yellow,
        GoogleBrandColors.Green
    )
    CockpitOrbState.YIELDING -> listOf(
        Color(0xFF7A5900),
        Color(0xFF4F3A00)
    )
    CockpitOrbState.SAFETY_COUNTDOWN -> listOf(
        GoogleBrandColors.Red,
        Color(0xFFB3261E)
    )
    CockpitOrbState.EXECUTING -> listOf(
        GoogleBrandColors.Green,
        Color(0xFF188038)
    )
}

@Composable
private fun resolveHaloGradient(orbState: CockpitOrbState): List<Color> = when (orbState) {
    CockpitOrbState.IDLE -> listOf(
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.25f),
        Color.Transparent
    )
    CockpitOrbState.STANDBY -> listOf(
        GoogleBrandColors.Blue.copy(alpha = 0.32f),
        GoogleBrandColors.Green.copy(alpha = 0.12f),
        Color.Transparent
    )
    CockpitOrbState.SINGLE_SHOT,
    CockpitOrbState.PROCESSING -> listOf(
        GoogleBrandColors.Blue.copy(alpha = 0.34f),
        GoogleBrandColors.Red.copy(alpha = 0.18f),
        Color.Transparent
    )
    CockpitOrbState.YIELDING -> listOf(
        GoogleBrandColors.Yellow.copy(alpha = 0.28f),
        Color.Transparent
    )
    CockpitOrbState.SAFETY_COUNTDOWN -> listOf(
        GoogleBrandColors.Red.copy(alpha = 0.36f),
        Color.Transparent
    )
    CockpitOrbState.EXECUTING -> listOf(
        GoogleBrandColors.Green.copy(alpha = 0.36f),
        Color.Transparent
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSelectorRow(currentMode: ListeningMode, onChangeMode: (ListeningMode) -> Unit) {
    val options = listOf(
        ListeningMode.WAKE_WORD to "喚醒詞模式（防誤觸）",
        ListeningMode.ALWAYS_ON to "免喚醒詞直達（極速）"
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = currentMode == mode,
                onClick = { onChangeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}

@Composable
private fun SafetyConfirmationCard(pending: PendingConfirmation, onConfirm: () -> Unit, onCancel: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = GoogleBrandColors.RedContainer),
        border = BorderStroke(1.dp, GoogleBrandColors.RedDark.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = GoogleBrandColors.RedDark
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "防誤觸安全鎖 · ${pending.secondsRemaining} 秒後自動執行",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = GoogleBrandColors.OnRedContainer
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = pending.command.spokenReply,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(
                    onClick = onConfirm,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = GoogleBrandColors.GreenDark,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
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
private fun TranscriptFeedbackCard(orbState: CockpitOrbState, liveTranscript: String, lastParsed: ParsedCommand?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "即時語音辨識",
                style = MaterialTheme.typography.labelMedium,
                color = if (orbState == CockpitOrbState.YIELDING) {
                    GoogleBrandColors.YellowDark
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = liveTranscript.ifBlank { "等待語音輸入…（例如：「嘿語音捷徑，導航去台北 101」）" },
                style = MaterialTheme.typography.bodyLarge,
                color = if (liveTranscript.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (lastParsed != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val engineLabel = UiDisplayLabels.engineLabel(lastParsed.sourceEngine)
                val actionLabel = UiDisplayLabels.actionLabel(lastParsed.actionType)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = actionLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Text(
                            text = engineLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = lastParsed.spokenReply,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.tertiary
                )
            }
        }
    }
}
