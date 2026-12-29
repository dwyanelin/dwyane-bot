package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.AssistantStatus
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.service.PendingConfirmation

data class CommandCenterUiState(
    val status: AssistantStatus,
    val isStandbyActive: Boolean,
    val activeEngineLabel: String,
    val liveTranscript: String,
    val lastParsedCommand: ParsedCommand?,
    val pendingConfirmation: PendingConfirmation?,
    val settings: AppSettings,
    val liveAudioLevel: Float = 0f
)
