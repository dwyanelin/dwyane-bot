package com.dwyanelin.voiceshortcuts.service

import com.dwyanelin.voiceshortcuts.BuildConfig
import com.dwyanelin.voiceshortcuts.data.NotionClient
import com.dwyanelin.voiceshortcuts.data.PreferencesRepository
import com.dwyanelin.voiceshortcuts.data.WebhookClient
import com.dwyanelin.voiceshortcuts.domain.automation.AppWorkflowRecipes
import com.dwyanelin.voiceshortcuts.domain.automation.MultiStepUiWorkflow
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut
import com.dwyanelin.voiceshortcuts.domain.nlu.LocalIntentParser
import com.dwyanelin.voiceshortcuts.domain.nlu.PlaybackSpeedIntentParser
import com.dwyanelin.voiceshortcuts.domain.update.AppUpdateInfo

data class PendingConfirmation(
    val command: ParsedCommand,
    val secondsRemaining: Int
)

data class AppUpdateUiState(
    val currentVersion: String = BuildConfig.VERSION_NAME,
    val availableUpdate: AppUpdateInfo? = null,
    val isChecking: Boolean = false,
    val downloadProgress: Int? = null,
    val isReadyToInstall: Boolean = false,
    val showAvailableDialog: Boolean = false,
    val showInstallReadyDialog: Boolean = false,
    val dismissedAvailableVersion: String? = null,
    val dismissedInstallReadyVersion: String? = null,
    val statusMessage: String? = null
)

data class ApiKeyUiState(
    val isApplied: Boolean = false,
    val maskedKey: String = "",
    val isValidating: Boolean = false,
    val errorMessage: String? = null
)

/**
 * Coordinates workflow planning and async cloud/local command dispatching
 * for AssistantRuntimeBus to keep runtime bus state management concise.
 */
object CommandExecutionCoordinator {

    fun resolveCommandTargetIfNeeded(
        command: ParsedCommand,
        installedApps: List<InstalledAppInfo>,
        settings: AppSettings,
        foregroundPackage: String?,
        lastActiveMediaPackage: String?
    ): ParsedCommand {
        if (command.actionType != CommandActionType.MEDIA_PLAYBACK_SPEED) return command
        val resolvedPkg = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = command.targetPackage,
            foregroundPackage = foregroundPackage,
            lastActiveMediaPackage = lastActiveMediaPackage,
            installedApps = installedApps,
            settings = settings
        )
        return command.copy(targetPackage = resolvedPkg)
    }

    fun buildWorkflowForCommand(command: ParsedCommand): MultiStepUiWorkflow? {
        val pkg = command.targetPackage ?: return null
        val recipient = command.recipient
        val query = command.query
        return when {
            command.actionType == CommandActionType.SEND_MESSAGE &&
                pkg == AppWorkflowRecipes.PKG_INSTAGRAM &&
                !recipient.isNullOrBlank() ->
                if (AppWorkflowRecipes.isValidInstagramHandle(recipient)) {
                    AppWorkflowRecipes.buildInstagramDirectDraftWorkflow(
                        recipient = recipient,
                        message = command.messageBody
                    )
                } else {
                    AppWorkflowRecipes.buildInstagramDmWorkflow(
                        recipient = recipient,
                        message = command.messageBody
                    )
                }
            command.actionType == CommandActionType.SEND_MESSAGE &&
                pkg == AppWorkflowRecipes.PKG_LINE &&
                !recipient.isNullOrBlank() ->
                AppWorkflowRecipes.buildLineMessageWorkflow(
                    recipient = recipient,
                    message = command.messageBody
                )
            command.actionType == CommandActionType.OPEN_APP &&
                pkg == AppWorkflowRecipes.PKG_SHOPEE &&
                !query.isNullOrBlank() ->
                AppWorkflowRecipes.buildShopeeSortOverlayWorkflow(
                    productQuery = query,
                    sortTag = command.targetAppName
                )
            command.actionType == CommandActionType.MEDIA_SEARCH &&
                AppWorkflowRecipes.isYouTubeMusicFamily(pkg) &&
                !query.isNullOrBlank() ->
                AppWorkflowRecipes.buildYouTubeMusicSearchPlayWorkflow(
                    packageName = pkg,
                    query = query
                )
            command.actionType == CommandActionType.MEDIA_SEARCH &&
                AppWorkflowRecipes.isYouTubeVideoFamily(pkg) &&
                !query.isNullOrBlank() ->
                AppWorkflowRecipes.buildYouTubeVideoSearchPlayWorkflow(
                    packageName = pkg,
                    query = query
                )
            command.actionType == CommandActionType.MEDIA_PLAYBACK_SPEED &&
                PlaybackSpeedIntentParser.isSupportedSpeedPackage(pkg) &&
                !query.isNullOrBlank() ->
                AppWorkflowRecipes.buildYouTubePlaybackSpeedWorkflow(
                    packageName = pkg,
                    speedSpec = query,
                    speedSummary = describeSpeedSpec(query)
                )
            else -> null
        }
    }

    private fun describeSpeedSpec(speedSpec: String): String = when {
        speedSpec == PlaybackSpeedIntentParser.SPEC_FASTER -> "加快一階"
        speedSpec == PlaybackSpeedIntentParser.SPEC_SLOWER -> "放慢一階"
        speedSpec.startsWith(PlaybackSpeedIntentParser.SPEC_SET_PREFIX) -> {
            val value = speedSpec.removePrefix(PlaybackSpeedIntentParser.SPEC_SET_PREFIX).toDoubleOrNull()
            if (value != null) PlaybackSpeedIntentParser.formatSpeedLabel(value) else speedSpec
        }
        else -> speedSpec
    }

    suspend fun dispatchCommandAsync(
        command: ParsedCommand,
        settings: AppSettings,
        webhooks: List<WebhookShortcut>,
        preferencesRepository: PreferencesRepository,
        intentDispatcher: IntentDispatcher
    ): Pair<Boolean, String?> {
        return when (command.actionType) {
            CommandActionType.NOTION_WRITE -> {
                val isTodo = command.targetAppName != LocalIntentParser.NOTION_TARGET_IDEA
                val targetUrl = if (isTodo) {
                    settings.notionTodoTarget
                } else {
                    settings.notionIdeaTarget.ifBlank { settings.notionTodoTarget }
                }
                val res = NotionClient.appendItem(
                    token = preferencesRepository.getNotionToken(),
                    targetUrlOrId = targetUrl,
                    content = command.query ?: command.cleanedCommand,
                    isTodo = isTodo
                )
                res.succeeded to res.message
            }
            CommandActionType.WEBHOOK -> {
                val hook = webhooks.firstOrNull { it.id == command.query }
                if (hook == null) {
                    false to "找不到對應的 Webhook 捷徑"
                } else {
                    val res = WebhookClient.fireWebhook(hook, command.rawTranscript)
                    res.succeeded to res.message
                }
            }
            else -> intentDispatcher.dispatch(command) to null
        }
    }
}
