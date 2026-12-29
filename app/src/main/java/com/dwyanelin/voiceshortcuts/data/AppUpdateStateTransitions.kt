package com.dwyanelin.voiceshortcuts.data

import com.dwyanelin.voiceshortcuts.domain.update.AppUpdateInfo
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState

/**
 * Pure state transitions for the Google Play Flexible In-App Update modal prompt.
 */
object AppUpdateStateTransitions {

    fun onUpdateAvailable(state: AppUpdateUiState, info: AppUpdateInfo, silent: Boolean): AppUpdateUiState {
        val shouldShowDialog = !silent || state.dismissedAvailableVersion != info.latestVersion
        return state.copy(
            isChecking = false,
            isReadyToInstall = false,
            availableUpdate = info,
            showAvailableDialog = shouldShowDialog,
            showInstallReadyDialog = false,
            dismissedAvailableVersion = if (!silent) null else state.dismissedAvailableVersion,
            statusMessage = "Google Play 發現新版本，輕觸即可於背景下載更新"
        )
    }

    fun onUpdateDownloaded(state: AppUpdateUiState, info: AppUpdateInfo, fromLiveListener: Boolean): AppUpdateUiState {
        val shouldShowDialog = fromLiveListener || state.dismissedInstallReadyVersion != info.latestVersion
        return state.copy(
            isChecking = false,
            downloadProgress = null,
            isReadyToInstall = true,
            availableUpdate = info,
            showAvailableDialog = false,
            showInstallReadyDialog = shouldShowDialog,
            dismissedInstallReadyVersion = if (fromLiveListener) null else state.dismissedInstallReadyVersion,
            statusMessage = "新版已於背景下載完成，輕觸即可重新啟動完成升級"
        )
    }

    fun onStartUpdateFlow(state: AppUpdateUiState): AppUpdateUiState = state.copy(
        showAvailableDialog = false
    )

    fun onCompleteUpdate(state: AppUpdateUiState): AppUpdateUiState = state.copy(
        showInstallReadyDialog = false,
        statusMessage = "正在重新啟動並套用 Google Play 更新…"
    )

    fun onDownloadProgress(state: AppUpdateUiState, percent: Int): AppUpdateUiState = state.copy(
        downloadProgress = percent,
        showAvailableDialog = false,
        statusMessage = "Google Play 背景下載更新中（$percent%）…"
    )

    fun onDownloadFailedOrCanceled(state: AppUpdateUiState): AppUpdateUiState = state.copy(
        downloadProgress = null,
        showAvailableDialog = false,
        showInstallReadyDialog = false,
        statusMessage = "Google Play 更新未完成，請稍後重試"
    )

    fun onDismissDialog(state: AppUpdateUiState): AppUpdateUiState {
        val version = state.availableUpdate?.latestVersion
        return state.copy(
            showAvailableDialog = false,
            showInstallReadyDialog = false,
            dismissedAvailableVersion = if (state.showAvailableDialog) {
                version
            } else {
                state.dismissedAvailableVersion
            },
            dismissedInstallReadyVersion = if (state.showInstallReadyDialog) {
                version
            } else {
                state.dismissedInstallReadyVersion
            }
        )
    }

    fun onUpToDate(state: AppUpdateUiState, silent: Boolean, currentVersionName: String): AppUpdateUiState = state.copy(
        isChecking = false,
        availableUpdate = null,
        isReadyToInstall = false,
        showAvailableDialog = false,
        showInstallReadyDialog = false,
        statusMessage = if (silent) {
            state.statusMessage
        } else {
            "目前已是 Google Play 最新版本（v$currentVersionName）"
        }
    )

    fun onCheckFailed(state: AppUpdateUiState, silent: Boolean, errorMessage: String): AppUpdateUiState = state.copy(
        isChecking = false,
        availableUpdate = null,
        isReadyToInstall = false,
        showAvailableDialog = false,
        showInstallReadyDialog = false,
        statusMessage = if (silent) state.statusMessage else errorMessage
    )
}
