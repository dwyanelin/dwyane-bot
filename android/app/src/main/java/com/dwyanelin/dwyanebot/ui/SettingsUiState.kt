package com.dwyanelin.dwyanebot.ui

import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.WebhookShortcut
import com.dwyanelin.dwyanebot.service.ApiKeyUiState
import com.dwyanelin.dwyanebot.service.AppUpdateUiState

data class SettingsUiState(
    val settings: AppSettings,
    val accessibilityActive: Boolean,
    val apiKeyState: ApiKeyUiState,
    val notionTokenState: ApiKeyUiState,
    val installedApps: List<InstalledAppInfo>,
    val webhooks: List<WebhookShortcut>,
    val updateState: AppUpdateUiState
)

data class SettingsCallbacks(
    val onUpdateSettings: (AppSettings, String?) -> Unit,
    val onApplyApiKey: (String) -> Unit,
    val onRemoveApiKey: () -> Unit,
    val onApplyNotionToken: (String) -> Unit,
    val onRemoveNotionToken: () -> Unit,
    val onSaveWebhooks: (List<WebhookShortcut>) -> Unit,
    val onTestWebhook: (WebhookShortcut) -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onOpenSecuritySettings: () -> Unit,
    val onCheckOrInstallUpdate: () -> Unit
)
