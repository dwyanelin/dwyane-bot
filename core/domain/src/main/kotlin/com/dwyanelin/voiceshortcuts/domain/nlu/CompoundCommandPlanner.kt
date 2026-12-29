package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.ContactAlias
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.domain.model.VoiceMacro
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut

data class PlannedCommandStep(
    val command: ParsedCommand,
    val delayAfterMs: Long
)

object CompoundCommandPlanner {

    private val splitRegex = Regex(
        """(?:\s*(?:並且|然後|接著|再來|同時|順便|還有|[+＋&])\s*|\s+and\s+|\s+then\s+|""" +
            """並(?=(?:幫我|開啟|打開|播放|觀看|放|導航|設|設定|打|傳|叫|查|搜尋|去|開|聽|調|切|改|加|減|降|恢復|回復)))""",
        RegexOption.IGNORE_CASE
    )

    fun splitClauses(rawTranscript: String, macros: List<VoiceMacro> = emptyList()): Pair<List<String>, Boolean> {
        val trimmed = TranscriptNormalizer.normalize(rawTranscript)
        if (trimmed.isEmpty()) return emptyList<String>() to false

        val normalized = trimmed.lowercase().replace(" ", "")
        val matchedMacro = macros.firstOrNull { macro ->
            macro.enabled && macro.triggerPhrase.isNotBlank() &&
                normalized == macro.triggerPhrase.trim().lowercase().replace(" ", "")
        }

        val expanded = matchedMacro?.targetCommand?.trim() ?: trimmed
        val parts = expanded
            .split(splitRegex)
            .map { it.trim().trimStart('，', ',', '、', '再') }
            .filter { it.length >= 2 }

        val isSortModifierTail = parts.size == 2 &&
            listOf("排序", "熱銷", "月銷", "銷量").any { parts[1].contains(it) } &&
            expanded.contains("蝦皮")
        val finalParts = if (parts.size >= 2 && !isSortModifierTail) parts else listOf(expanded)
        return finalParts to (matchedMacro != null)
    }

    fun plan(
        rawTranscript: String,
        macros: List<VoiceMacro> = emptyList(),
        installedApps: List<InstalledAppInfo> = emptyList(),
        nowEpochMs: Long = System.currentTimeMillis(),
        settings: AppSettings = AppSettings(),
        webhooks: List<WebhookShortcut> = emptyList(),
        contactAliases: List<ContactAlias> = emptyList()
    ): List<PlannedCommandStep> {
        val (clauses, fromMacro) = splitClauses(rawTranscript, macros)
        if (clauses.isEmpty()) return emptyList()

        val parsed = clauses.map { clause ->
            val cmd = LocalIntentParser.parse(
                rawTranscript = clause,
                macros = emptyList(),
                installedApps = installedApps,
                nowEpochMs = nowEpochMs,
                settings = settings,
                webhooks = webhooks,
                contactAliases = contactAliases
            )
            if (fromMacro) cmd.copy(sourceEngine = "MACRO") else cmd
        }

        val actionable = parsed.filter { it.actionType != CommandActionType.NO_OP }
        val effective = when {
            actionable.isEmpty() -> listOf(parsed.first())
            else -> actionable
        }

        val ordered = if (effective.size > 1) {
            effective.sortedBy { executionPriority(it.actionType) }
        } else {
            effective
        }

        return ordered.mapIndexed { index, cmd ->
            val isLast = index == ordered.lastIndex
            val delayMs = when {
                isLast -> 0L
                cmd.actionType == CommandActionType.MEDIA_SEARCH -> 2_800L
                cmd.actionType == CommandActionType.SET_TIMER ||
                    cmd.actionType == CommandActionType.SET_ALARM ||
                    cmd.actionType == CommandActionType.NOTION_WRITE ||
                    cmd.actionType == CommandActionType.DEVICE_CONTROL ||
                    cmd.actionType == CommandActionType.WEBHOOK -> 600L
                else -> 1_600L
            }
            PlannedCommandStep(command = cmd, delayAfterMs = delayMs)
        }
    }

    private fun executionPriority(actionType: CommandActionType): Int = when (actionType) {
        CommandActionType.SET_TIMER,
        CommandActionType.SET_ALARM,
        CommandActionType.NOTION_WRITE,
        CommandActionType.DEVICE_CONTROL,
        CommandActionType.WEBHOOK -> 0
        CommandActionType.MEDIA_SEARCH -> 1
        CommandActionType.NAVIGATE -> 3
        else -> 2
    }
}
