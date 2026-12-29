package com.dwyanelin.voiceshortcuts.ui

import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.ContactAlias
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut
import com.dwyanelin.voiceshortcuts.service.ApiKeyUiState
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState
import com.dwyanelin.voiceshortcuts.service.UiSnapshotReport

data class SettingsUiState(
    val settings: AppSettings,
    val accessibilityActive: Boolean,
    val apiKeyState: ApiKeyUiState,
    val notionTokenState: ApiKeyUiState,
    val installedApps: List<InstalledAppInfo>,
    val webhooks: List<WebhookShortcut>,
    val contactAliases: List<ContactAlias>,
    val updateState: AppUpdateUiState,
    val lastUiSnapshot: UiSnapshotReport? = null
)

data class SettingsCallbacks(
    val onUpdateSettings: (AppSettings, String?) -> Unit,
    val onApplyApiKey: (String) -> Unit,
    val onRemoveApiKey: () -> Unit,
    val onApplyNotionToken: (String) -> Unit,
    val onRemoveNotionToken: () -> Unit,
    val onSaveWebhooks: (List<WebhookShortcut>) -> Unit,
    val onTestWebhook: (WebhookShortcut) -> Unit,
    val onSaveContactAliases: (List<ContactAlias>) -> Unit,
    val onCaptureUiSnapshot: () -> Unit,
    val onCopyUiSnapshot: (String) -> Unit,
    val onShareUiSnapshot: (String) -> Unit,
    val onClearUiSnapshot: () -> Unit,
    val onOpenAccessibilitySettings: () -> Unit,
    val onOpenSecuritySettings: () -> Unit,
    val onOpenExternalUrl: (String) -> Unit,
    val onCheckOrInstallUpdate: () -> Unit
)
