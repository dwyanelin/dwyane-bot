package com.dwyanelin.voiceshortcuts.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import com.dwyanelin.voiceshortcuts.ui.theme.ConfirmDestructiveDialog
import com.dwyanelin.voiceshortcuts.ui.theme.SectionHeader
import com.dwyanelin.voiceshortcuts.ui.theme.tabular
import java.util.UUID

@Composable
fun MacrosAndAppsTab(
    macros: List<VoiceMacro>,
    installedApps: List<InstalledAppInfo>,
    onSaveMacros: (List<VoiceMacro>, String?) -> Unit,
    onRunCommand: (String) -> Unit
) {
    var triggerInput by rememberSaveable { mutableStateOf("") }
    var targetCommandInput by rememberSaveable { mutableStateOf("") }
    var appSearchQuery by rememberSaveable { mutableStateOf("") }
    var pendingEditMacro by remember { mutableStateOf<VoiceMacro?>(null) }
    var pendingDeleteMacro by remember { mutableStateOf<VoiceMacro?>(null) }
    val listState = rememberLazyListState()
    val focusManager = LocalFocusManager.current

    val filteredApps = remember(installedApps, appSearchQuery) {
        val q = appSearchQuery.trim()
        if (q.isEmpty()) {
            installedApps
        } else {
            installedApps.filter {
                it.appName.contains(q, ignoreCase = true) ||
                    it.packageName.contains(q, ignoreCase = true)
            }
        }
    }

    val handleAddMacro = {
        if (triggerInput.isNotBlank() && targetCommandInput.isNotBlank()) {
            val added = VoiceMacro(
                id = UUID.randomUUID().toString(),
                triggerPhrase = triggerInput.trim(),
                targetCommand = targetCommandInput.trim(),
                description = "自訂語音捷徑"
            )
            onSaveMacros(listOf(added) + macros, "已新增語音捷徑「${added.triggerPhrase}」")
            triggerInput = ""
            targetCommandInput = ""
            focusManager.clearFocus()
        }
    }

    LazyColumn(
        state = listState,
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeader(title = "自訂語音捷徑（一句暗號執行完整指令）")
            Spacer(modifier = Modifier.height(8.dp))
            AddMacroCard(
                triggerInput = triggerInput,
                targetCommandInput = targetCommandInput,
                onTriggerChange = { triggerInput = it },
                onTargetChange = { targetCommandInput = it },
                onAdd = handleAddMacro
            )
        }

        if (macros.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    )
                ) {
                    Text(
                        text = "尚未建立自訂語音捷徑。可在上方輸入常用口令（例如「下班模式」），一鍵串聯導航與音樂播放。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }
        } else {
            items(macros, key = { it.id }) { macro ->
                MacroItemCard(
                    macro = macro,
                    onToggle = { enabled ->
                        onSaveMacros(
                            macros.map { if (it.id == macro.id) it.copy(enabled = enabled) else it },
                            null
                        )
                    },
                    onRun = { onRunCommand(macro.triggerPhrase) },
                    onRequestEdit = { pendingEditMacro = macro },
                    onRequestDelete = { pendingDeleteMacro = macro }
                )
            }
        }

        item {
            AppSearchHeader(
                count = filteredApps.size,
                query = appSearchQuery,
                onQueryChange = { appSearchQuery = it }
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            InstalledAppRowCard(
                app = app,
                onOpen = { onRunCommand("打開 ${app.appName}") }
            )
        }
    }

    val macroToEdit = pendingEditMacro
    if (macroToEdit != null) {
        EditMacroDialog(
            macro = macroToEdit,
            onSave = { newTrigger, newTargetCommand ->
                val updated = updateVoiceMacro(
                    macros = macros,
                    targetId = macroToEdit.id,
                    newTriggerPhrase = newTrigger,
                    newTargetCommand = newTargetCommand
                )
                if (updated != null) {
                    onSaveMacros(updated, "已更新語音捷徑「${newTrigger.trim()}」")
                }
                pendingEditMacro = null
            },
            onDismiss = { pendingEditMacro = null }
        )
    }

    val macroToDelete = pendingDeleteMacro
    if (macroToDelete != null) {
        ConfirmDestructiveDialog(
            title = "刪除語音捷徑",
            message = "確定要刪除「${macroToDelete.triggerPhrase}」語音捷徑嗎？此操作無法復原。",
            confirmLabel = "確認刪除",
            onConfirm = {
                onSaveMacros(
                    macros.filterNot { it.id == macroToDelete.id },
                    "已刪除語音捷徑「${macroToDelete.triggerPhrase}」"
                )
                pendingDeleteMacro = null
            },
            onDismiss = { pendingDeleteMacro = null }
        )
    }
}

@Composable
private fun AppSearchHeader(count: Int, query: String, onQueryChange: (String) -> Unit) {
    val focusManager = LocalFocusManager.current
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = "本機可語音開啟的應用程式（$count）",
        style = MaterialTheme.typography.labelLarge.tabular(),
        color = MaterialTheme.colorScheme.primary
    )
    Spacer(modifier = Modifier.height(8.dp))
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
        leadingIcon = {
            Icon(Icons.Default.Search, contentDescription = null)
        },
        trailingIcon = if (query.isNotEmpty()) {
            {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Close, contentDescription = "清除搜尋")
                }
            }
        } else {
            null
        },
        placeholder = { Text("搜尋應用程式名稱或套件…") }
    )
}

@Composable
private fun InstalledAppRowCard(app: InstalledAppInfo, onOpen: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = app.appName, fontWeight = FontWeight.Medium)
                Text(
                    text = app.packageName,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onOpen) {
                Icon(
                    imageVector = Icons.Default.PlayArrow,
                    contentDescription = "開啟 ${app.appName}",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun AddMacroCard(
    triggerInput: String,
    targetCommandInput: String,
    onTriggerChange: (String) -> Unit,
    onTargetChange: (String) -> Unit,
    onAdd: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = triggerInput,
                onValueChange = onTriggerChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                label = { Text("當我說出…（例：回家模式）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = targetCommandInput,
                onValueChange = onTargetChange,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { onAdd() }),
                label = { Text("自動轉換執行…（例：導航去信義區）") }
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onAdd,
                enabled = triggerInput.isNotBlank() && targetCommandInput.isNotBlank(),
                modifier = Modifier.align(Alignment.End)
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("新增捷徑")
            }
        }
    }
}

@Composable
private fun MacroItemCard(
    macro: VoiceMacro,
    onToggle: (Boolean) -> Unit,
    onRun: () -> Unit,
    onRequestEdit: () -> Unit,
    onRequestDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestEdit)
                    .padding(start = 16.dp, end = 14.dp, top = 14.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "「${macro.triggerPhrase}」", fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "➔ ${macro.targetCommand}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Switch(checked = macro.enabled, onCheckedChange = onToggle)
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                modifier = Modifier.padding(horizontal = 14.dp)
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onRun) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("執行")
                }
                TextButton(onClick = onRequestEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("編輯")
                }
                IconButton(onClick = onRequestDelete) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "刪除語音捷徑",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun EditMacroDialog(macro: VoiceMacro, onSave: (triggerPhrase: String, targetCommand: String) -> Unit, onDismiss: () -> Unit) {
    var triggerDraft by remember(macro.id) { mutableStateOf(macro.triggerPhrase) }
    var targetDraft by remember(macro.id) { mutableStateOf(macro.targetCommand) }
    val trimmedTrigger = triggerDraft.trim()
    val trimmedTarget = targetDraft.trim()
    val hasChanges = trimmedTrigger != macro.triggerPhrase || trimmedTarget != macro.targetCommand
    val canSave = trimmedTrigger.isNotEmpty() && trimmedTarget.isNotEmpty() && hasChanges

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(text = "編輯語音捷徑", style = MaterialTheme.typography.titleLarge)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = triggerDraft,
                    onValueChange = { triggerDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    label = { Text("觸發口令") }
                )
                OutlinedTextField(
                    value = targetDraft,
                    onValueChange = { targetDraft = it },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    minLines = 2,
                    maxLines = 4,
                    label = { Text("自動轉換執行指令") }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(trimmedTrigger, trimmedTarget) },
                enabled = canSave
            ) {
                Text("儲存變更")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        }
    )
}

internal fun updateVoiceMacro(
    macros: List<VoiceMacro>,
    targetId: String,
    newTriggerPhrase: String,
    newTargetCommand: String
): List<VoiceMacro>? {
    val cleanedTrigger = newTriggerPhrase.trim()
    val cleanedCommand = newTargetCommand.trim()
    if (cleanedTrigger.isEmpty() || cleanedCommand.isEmpty()) return null
    if (macros.none { it.id == targetId }) return null
    return macros.map { item ->
        if (item.id == targetId) {
            item.copy(
                triggerPhrase = cleanedTrigger,
                targetCommand = cleanedCommand
            )
        } else {
            item
        }
    }
}
