package com.dwyanelin.dwyanebot.data

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.dwyanelin.dwyanebot.BuildConfig
import com.dwyanelin.dwyanebot.service.AppUpdateUiState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * GitHub distribution flavor updater backed by GitHub Releases APK download + FileProvider install.
 */
object PlatformAppUpdater {

    private var lastCheckEpochMs: Long = 0L

    fun checkForUpdate(
        context: Context,
        scope: CoroutineScope,
        silent: Boolean,
        force: Boolean,
        currentState: () -> AppUpdateUiState,
        updateState: (AppUpdateUiState) -> Unit
    ) {
        val state = currentState()
        if (state.isChecking) return
        val now = System.currentTimeMillis()
        if (silent && !force && now - lastCheckEpochMs < 2 * 60 * 1_000L) return
        lastCheckEpochMs = now

        scope.launch {
            updateState(
                currentState().copy(
                    isChecking = true,
                    statusMessage = if (silent) {
                        currentState().statusMessage
                    } else {
                        "正在連線 GitHub 檢查最新版本…"
                    }
                )
            )
            val info = AppUpdateManager.checkLatestRelease(BuildConfig.VERSION_NAME)
            val msg = when {
                info == null && !silent -> "目前無法連線檢查更新，請稍後再試"
                info != null && info.isNewerThanCurrent ->
                    "發現新版本 v${info.latestVersion}，點擊即可一鍵下載更新"
                info != null && !silent -> "目前已是最新版本 (v${BuildConfig.VERSION_NAME})"
                else -> currentState().statusMessage
            }
            updateState(
                currentState().copy(
                    isChecking = false,
                    availableUpdate = if (info?.isNewerThanCurrent == true) info else null,
                    isReadyToInstall = false,
                    statusMessage = msg
                )
            )
        }
    }

    fun triggerOrCompleteUpdate(
        context: Context,
        scope: CoroutineScope,
        @Suppress("UNUSED_PARAMETER") launcher: ActivityResultLauncher<IntentSenderRequest>?,
        currentState: () -> AppUpdateUiState,
        updateState: (AppUpdateUiState) -> Unit
    ) {
        val state = currentState()
        val update = state.availableUpdate ?: return
        if (state.downloadProgress != null) return

        scope.launch {
            updateState(
                currentState().copy(
                    downloadProgress = 0,
                    statusMessage = "正在下載 v${update.latestVersion} 更新檔…"
                )
            )
            val file = AppUpdateManager.downloadApkToCache(
                context = context,
                downloadUrl = update.apkDownloadUrl,
                onProgress = { pct ->
                    updateState(currentState().copy(downloadProgress = pct))
                }
            )
            if (file == null) {
                updateState(
                    currentState().copy(
                        downloadProgress = null,
                        statusMessage = "下載失敗，請確認網路連線後重試"
                    )
                )
                return@launch
            }
            val started = AppUpdateManager.installDownloadedApk(context, file)
            updateState(
                currentState().copy(
                    downloadProgress = null,
                    statusMessage = if (started) {
                        "已開啟系統安裝視窗，請點擊「更新」完成升級"
                    } else {
                        "請先允許「安裝未知應用程式」權限，返回後再點一次更新"
                    }
                )
            )
        }
    }

    fun onHostResume(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") currentState: () -> AppUpdateUiState,
        @Suppress("UNUSED_PARAMETER") updateState: (AppUpdateUiState) -> Unit
    ) = Unit

    fun onHostDestroy() = Unit

    fun onUpdateFlowResult(
        @Suppress("UNUSED_PARAMETER") resultCode: Int,
        @Suppress("UNUSED_PARAMETER") currentState: () -> AppUpdateUiState,
        @Suppress("UNUSED_PARAMETER") updateState: (AppUpdateUiState) -> Unit
    ) = Unit
}
