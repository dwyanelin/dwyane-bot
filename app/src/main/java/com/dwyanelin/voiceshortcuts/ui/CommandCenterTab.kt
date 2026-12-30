package com.dwyanelin.voiceshortcuts.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.service.PendingConfirmation
import com.dwyanelin.voiceshortcuts.ui.theme.LocalVoiceShortcutsBrandColors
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
    var manualInput by rememberSaveable { mutableStateOf("") }

    val orbState = UiDisplayLabels.resolveOrbState(
        status = uiState.status,
        isStandbyActive = isStandbyActive,
        activeEngineLabel = uiState.activeEngineLabel,
        hasPendingConfirmation = pendingConfirmation != null
    )

    val quickSamples = listOf(
        "導航去台北 101",
        "播放Sabrina Carpenter",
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
            liveAudioLevel = uiState.liveAudioLevel,
            activeEngineLabel = uiState.activeEngineLabel,
            listeningMode = settings.listeningMode,
            primaryWakePhrase = UiDisplayLabels.primaryWakePhrase(settings.wakePhrases),
            onToggleStandby = onToggleStandby,
            onSingleShotListen = onSingleShotListen
        )

        Spacer(modifier = Modifier.height(16.dp))
        ModeSelectorRow(currentMode = settings.listeningMode, onChangeMode = onChangeMode)

        Spacer(modifier = Modifier.height(16.dp))
        TranscriptFeedbackCard(
            orbState = orbState,
            listeningMode = settings.listeningMode,
            primaryWakePhrase = settings.wakePhrases.firstOrNull(),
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
            label = { Text("文字指令（靜音場所）") },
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
    liveAudioLevel: Float,
    activeEngineLabel: String,
    listeningMode: ListeningMode,
    primaryWakePhrase: String,
    onToggleStandby: () -> Unit,
    onSingleShotListen: () -> Unit
) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    GoldenFluidVoiceOrb(
        orbState = orbState,
        isStandbyActive = isStandbyActive,
        liveAudioLevel = liveAudioLevel,
        onToggleStandby = onToggleStandby
    )

    Spacer(modifier = Modifier.height(6.dp))
    val headline = when (orbState) {
        CockpitOrbState.SAFETY_COUNTDOWN -> "防誤觸安全確認倒數中…"
        CockpitOrbState.EXECUTING -> "正在為你執行任務…"
        CockpitOrbState.PROCESSING -> "正在解析語音指令…"
        CockpitOrbState.SINGLE_SHOT -> "正在聆聽單次語音指令…"
        CockpitOrbState.YIELDING -> UiDisplayLabels.commandCenterYieldingHeadline(activeEngineLabel)
        CockpitOrbState.STANDBY -> UiDisplayLabels.commandCenterStandbyHeadline(
            mode = listeningMode,
            primaryWakePhrase = primaryWakePhrase
        )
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
            color = when (orbState) {
                CockpitOrbState.SAFETY_COUNTDOWN -> brandColors.statusRed
                CockpitOrbState.YIELDING -> brandColors.statusYellow
                else -> brandColors.goldAccent
            },
            textAlign = TextAlign.Center
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (isStandbyActive) {
            OutlinedButton(
                onClick = onToggleStandby,
                border = BorderStroke(1.dp, brandColors.goldBorder.copy(alpha = 0.72f)),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = brandColors.goldContainer,
                    contentColor = brandColors.onGoldContainer
                )
            ) {
                Text("停止背景待命")
            }
        } else {
            Button(
                onClick = onToggleStandby,
                colors = ButtonDefaults.buttonColors(
                    containerColor = brandColors.goldPrimary,
                    contentColor = brandColors.onGoldPrimary
                )
            ) {
                Text("開啟隨時待命")
            }
        }
        FilledTonalButton(onClick = onSingleShotListen) {
            Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("單次收音")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSelectorRow(currentMode: ListeningMode, onChangeMode: (ListeningMode) -> Unit) {
    val options = listOf(
        ListeningMode.WAKE_WORD,
        ListeningMode.ALWAYS_ON
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = currentMode == mode,
                onClick = { onChangeMode(mode) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                label = {
                    Text(
                        text = UiDisplayLabels.listeningModeLabel(mode),
                        style = MaterialTheme.typography.labelMedium
                    )
                }
            )
        }
    }
}

@Composable
private fun SafetyConfirmationCard(pending: PendingConfirmation, onConfirm: () -> Unit, onCancel: () -> Unit) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = brandColors.redContainer),
        border = BorderStroke(1.dp, brandColors.statusRed.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = null,
                    tint = brandColors.statusRed
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "防誤觸安全鎖 · ${pending.secondsRemaining} 秒後自動執行",
                    style = MaterialTheme.typography.titleSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = brandColors.onRedContainer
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
                        containerColor = brandColors.statusGreen,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TranscriptFeedbackCard(
    orbState: CockpitOrbState,
    listeningMode: ListeningMode,
    primaryWakePhrase: String?,
    liveTranscript: String,
    lastParsed: ParsedCommand?
) {
    val brandColors = LocalVoiceShortcutsBrandColors.current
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
                    brandColors.statusYellow
                } else {
                    MaterialTheme.colorScheme.primary
                }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = liveTranscript.ifBlank {
                    UiDisplayLabels.transcriptPlaceholder(listeningMode, primaryWakePhrase)
                },
                style = MaterialTheme.typography.bodyLarge,
                color = if (liveTranscript.isBlank()) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                }
            )
            if (lastParsed != null) {
                Spacer(modifier = Modifier.height(12.dp))
                val actionLabel = UiDisplayLabels.actionLabel(lastParsed.actionType)
                val speechModelLabel = UiDisplayLabels.speechModelLabel(lastParsed.speechModel)
                val sourceBadge = UiDisplayLabels.commandSourceBadge(
                    sourceEngine = lastParsed.sourceEngine,
                    actionType = lastParsed.actionType
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TranscriptBadgePill(
                        text = actionLabel,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    if (speechModelLabel != null) {
                        TranscriptBadgePill(
                            text = speechModelLabel,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                    }
                    if (sourceBadge != null) {
                        TranscriptBadgePill(
                            text = sourceBadge,
                            containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.align(Alignment.CenterVertically)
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

@Composable
private fun TranscriptBadgePill(text: String, containerColor: Color, contentColor: Color, modifier: Modifier = Modifier) {
    val badgeTextStyle = MaterialTheme.typography.labelSmall.copy(
        lineHeight = 16.sp,
        platformStyle = PlatformTextStyle(includeFontPadding = false),
        lineHeightStyle = LineHeightStyle(
            alignment = LineHeightStyle.Alignment.Center,
            trim = LineHeightStyle.Trim.None
        )
    )
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = containerColor,
        modifier = modifier.defaultMinSize(minHeight = 24.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Text(
                text = text,
                style = badgeTextStyle,
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
