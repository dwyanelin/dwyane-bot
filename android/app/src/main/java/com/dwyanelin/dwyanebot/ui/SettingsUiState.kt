package com.dwyanelin.dwyanebot.ui

import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.service.ApiKeyUiState
import com.dwyanelin.dwyanebot.service.AppUpdateUiState

data class SettingsUiState(
    val settings: AppSettings,
    val accessibilityActive: Boolean,
    val apiKeyState: ApiKeyUiState,
    val updateState: AppUpdateUiState
)
