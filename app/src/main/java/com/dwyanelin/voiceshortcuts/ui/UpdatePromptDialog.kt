package com.dwyanelin.voiceshortcuts.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState
import com.dwyanelin.voiceshortcuts.ui.theme.VoiceShortcutsLogoMark

@Composable
fun UpdatePromptDialog(state: AppUpdateUiState, onStartUpdate: () -> Unit, onCompleteUpdate: () -> Unit, onDismiss: () -> Unit) {
    when {
        state.showInstallReadyDialog -> {
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                icon = { VoiceShortcutsLogoMark(size = 32.dp) },
                title = {
                    Text(
                        text = "新版本已下載完成",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Text(
                        text = "Google Play 已在背景完成下載，輕觸下方按鈕即可無縫重新啟動並套用更新。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(onClick = onCompleteUpdate) {
                        Text(text = "立即重新啟動安裝")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(text = "稍後再說")
                    }
                }
            )
        }

        state.showAvailableDialog -> {
            val versionLabel = state.availableUpdate?.latestVersion ?: return
            AlertDialog(
                onDismissRequest = onDismiss,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                icon = { VoiceShortcutsLogoMark(size = 32.dp) },
                title = {
                    Text(
                        text = "發現新版本（$versionLabel）",
                        style = MaterialTheme.typography.titleLarge
                    )
                },
                text = {
                    Text(
                        text = "Google Play 已提供新的「語音捷徑」版本，透過應用程式內柔性更新下載將完整保留所有設定與自訂捷徑。",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                confirmButton = {
                    Button(onClick = onStartUpdate) {
                        Text(text = "透過 Google Play 更新")
                    }
                },
                dismissButton = {
                    TextButton(onClick = onDismiss) {
                        Text(text = "稍後再說")
                    }
                }
            )
        }
    }
}
