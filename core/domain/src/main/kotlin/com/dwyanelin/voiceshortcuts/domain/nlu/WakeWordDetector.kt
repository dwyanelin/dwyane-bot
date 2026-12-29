package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode

data class WakeDetectionResult(
    val triggered: Boolean,
    val commandPayload: String,
    val matchedWakePhrase: String? = null
)

object WakeWordDetector {

    private val defaultPhoneticAliases = listOf(
        "嘿語音捷徑",
        "嘿 語音捷徑",
        "黑語音捷徑",
        "呼叫語音捷徑",
        "語音捷徑",
        "嘿小助手",
        "呼叫小助手",
        "小助手",
        "嘿小幫手",
        "嘿 dwyane",
        "嘿dwyane",
        "hey dwyane",
        "heydwyane",
        "嘿 dwayne",
        "hey dwayne",
        "黑 dwyane",
        "嘿德韋恩"
    )

    fun evaluate(transcript: String, mode: ListeningMode, customWakePhrases: List<String> = emptyList()): WakeDetectionResult {
        val trimmed = transcript.trim()
        if (trimmed.isEmpty()) {
            return WakeDetectionResult(triggered = false, commandPayload = "")
        }

        if (mode == ListeningMode.ALWAYS_ON || mode == ListeningMode.PUSH_TO_TALK) {
            val stripped = stripWakePrefixIfPresent(trimmed, customWakePhrases)
            return WakeDetectionResult(
                triggered = stripped.command.isNotBlank(),
                commandPayload = stripped.command,
                matchedWakePhrase = stripped.matchedWake
            )
        }

        val stripped = stripWakePrefixIfPresent(trimmed, customWakePhrases)
        return if (stripped.matchedWake != null) {
            WakeDetectionResult(
                triggered = true,
                commandPayload = stripped.command,
                matchedWakePhrase = stripped.matchedWake
            )
        } else {
            WakeDetectionResult(triggered = false, commandPayload = "")
        }
    }

    private data class StripResult(val command: String, val matchedWake: String?)

    private fun stripWakePrefixIfPresent(input: String, customWakePhrases: List<String>): StripResult {
        val candidates = (customWakePhrases + defaultPhoneticAliases)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { normalizeForMatch(it) }
            .sortedByDescending { it.length }

        val normalizedInput = input.lowercase()
        for (phrase in candidates) {
            val lowerPhrase = phrase.lowercase()
            val compactPhrase = lowerPhrase.replace(" ", "")
            val matchedLength = when {
                normalizedInput.startsWith(lowerPhrase) -> lowerPhrase.length
                normalizedInput.replaceFirst(" ", "").startsWith(compactPhrase) &&
                    normalizedInput.length >= compactPhrase.length -> {
                    computePrefixLengthIgnoringSpaces(normalizedInput, compactPhrase)
                }
                else -> -1
            }

            if (matchedLength > 0) {
                val remainder = input.substring(matchedLength)
                    .trimStart(' ', ',', '，', '。', '！', '!', '、', ':', '：')
                    .trim()
                return StripResult(command = remainder, matchedWake = phrase)
            }
        }
        return StripResult(command = input, matchedWake = null)
    }

    private fun computePrefixLengthIgnoringSpaces(source: String, compactTarget: String): Int {
        var targetIdx = 0
        var sourceIdx = 0
        while (sourceIdx < source.length && targetIdx < compactTarget.length) {
            val ch = source[sourceIdx]
            if (ch == ' ') {
                sourceIdx++
                continue
            }
            if (ch != compactTarget[targetIdx]) {
                return -1
            }
            sourceIdx++
            targetIdx++
        }
        return if (targetIdx == compactTarget.length) sourceIdx else -1
    }

    private fun normalizeForMatch(text: String): String = text.lowercase().replace(" ", "")
}
