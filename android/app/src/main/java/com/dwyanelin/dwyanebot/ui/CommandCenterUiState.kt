package com.dwyanelin.dwyanebot.ui

import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.AssistantStatus
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.service.AppUpdateUiState
import com.dwyanelin.dwyanebot.service.PendingConfirmation

data class CommandCenterUiState(
    val status: AssistantStatus,
    val isStandbyActive: Boolean,
    val activeEngineLabel: String,
    val liveTranscript: String,
    val lastParsedCommand: ParsedCommand?,
    val pendingConfirmation: PendingConfirmation?,
    val settings: AppSettings,
    val updateState: AppUpdateUiState = AppUpdateUiState()
)
