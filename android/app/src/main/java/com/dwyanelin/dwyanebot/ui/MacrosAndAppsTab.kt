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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import java.util.UUID

@Composable
fun MacrosAndAppsTab(
    macros: List<VoiceMacro>,
    installedApps: List<InstalledAppInfo>,
    onSaveMacros: (List<VoiceMacro>) -> Unit,
    onRunCommand: (String) -> Unit
) {
    var triggerInput by remember { mutableStateOf("") }
    var targetCommandInput by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(
                text = "個人語音捷徑 (一句暗號執行完整指令)",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
            AddMacroCard(
                triggerInput = triggerInput,
                targetCommandInput = targetCommandInput,
                onTriggerChange = { triggerInput = it },
                onTargetChange = { targetCommandInput = it },
                onAdd = {
                    if (triggerInput.isNotBlank() && targetCommandInput.isNotBlank()) {
                        val added = VoiceMacro(
                            id = UUID.randomUUID().toString(),
                            triggerPhrase = triggerInput.trim(),
                            targetCommand = targetCommandInput.trim(),
                            description = "自訂個人語音捷徑"
                        )
                        onSaveMacros(listOf(added) + macros)
                        triggerInput = ""
                        targetCommandInput = ""
                    }
                }
            )
        }

        items(macros, key = { it.id }) { macro ->
            MacroItemCard(
                macro = macro,
                onToggle = { enabled ->
                    onSaveMacros(
                        macros.map { if (it.id == macro.id) it.copy(enabled = enabled) else it }
                    )
                },
                onRun = { onRunCommand(macro.triggerPhrase) },
                onDelete = { onSaveMacros(macros.filterNot { it.id == macro.id }) }
            )
        }

        item {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "本機可語音開啟的應用程式 (${installedApps.size})",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        items(installedApps.take(40), key = { it.packageName }) { app ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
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
                    IconButton(onClick = { onRunCommand("打開 ${app.appName}") }) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "開啟 ${app.appName}")
                    }
                }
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
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            OutlinedTextField(
                value = triggerInput,
                onValueChange = onTriggerChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("當我說出…（例：回家模式）") }
            )
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = targetCommandInput,
                onValueChange = onTargetChange,
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                label = { Text("自動轉換執行…（例：導航去信義區）") }
            )
            Spacer(modifier = Modifier.height(10.dp))
            Button(onClick = onAdd, modifier = Modifier.align(Alignment.End)) {
                Icon(Icons.Default.Add, contentDescription = null)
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
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = "「${macro.triggerPhrase}」", fontWeight = FontWeight.Bold)
                Text(
                    text = "➔ ${macro.targetCommand}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(onClick = onRun) {
                Icon(Icons.Default.PlayArrow, contentDescription = "立即測試")
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Default.Delete, contentDescription = "刪除")
            }
            Switch(checked = macro.enabled, onCheckedChange = onToggle)
        }
    }
}
