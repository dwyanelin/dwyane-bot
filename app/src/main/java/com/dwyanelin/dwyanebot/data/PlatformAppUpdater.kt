package com.dwyanelin.dwyanebot.data

import android.app.Activity
import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.dwyanelin.dwyanebot.BuildConfig
import com.dwyanelin.dwyanebot.domain.update.AppUpdateInfo
import com.dwyanelin.dwyanebot.service.AppUpdateUiState
import com.google.android.play.core.appupdate.AppUpdateInfo as PlayAppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.InstallState
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.CoroutineScope

/**
 * Google Play distribution flavor updater using the official Play In-App Updates API
 * (AppUpdateType.FLEXIBLE), with graceful handling for non-Play install sources.
 */
object PlatformAppUpdater {

    private var playManager: AppUpdateManager? = null
    private var cachedPlayInfo: PlayAppUpdateInfo? = null
    private var installListener: InstallStateUpdatedListener? = null
    private var lastCheckEpochMs: Long = 0L

    private fun manager(context: Context): AppUpdateManager {
        return playManager ?: AppUpdateManagerFactory.create(context.applicationContext).also {
            playManager = it
        }
    }

    fun checkForUpdate(
        context: Context,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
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

        updateState(
            state.copy(
                isChecking = true,
                statusMessage = if (silent) state.statusMessage else "正在檢查 Google Play 更新…"
            )
        )

        manager(context).appUpdateInfo
            .addOnSuccessListener { info ->
                handlePlayInfo(info, silent, currentState, updateState)
            }
            .addOnFailureListener { error ->
                cachedPlayInfo = null
                val friendlyMsg = if (silent) {
                    currentState().statusMessage
                } else {
                    mapPlayUpdateError(error)
                }
                updateState(
                    currentState().copy(
                        isChecking = false,
                        availableUpdate = null,
                        isReadyToInstall = false,
                        statusMessage = friendlyMsg
                    )
                )
            }
    }

    fun triggerOrCompleteUpdate(
        context: Context,
        @Suppress("UNUSED_PARAMETER") scope: CoroutineScope,
        launcher: ActivityResultLauncher<IntentSenderRequest>?,
        currentState: () -> AppUpdateUiState,
        updateState: (AppUpdateUiState) -> Unit
    ) {
        val mgr = manager(context)
        val state = currentState()
        if (state.isReadyToInstall) {
            updateState(state.copy(statusMessage = "正在重新啟動並套用 Google Play 更新…"))
            mgr.completeUpdate()
            return
        }

        val playInfo = cachedPlayInfo ?: return
        if (launcher == null) return

        registerListener(mgr, currentState, updateState)
        val started = runCatching {
            mgr.startUpdateFlowForResult(
                playInfo,
                launcher,
                AppUpdateOptions.defaultOptions(AppUpdateType.FLEXIBLE)
            )
        }.getOrDefault(false)

        if (!started) {
            updateState(
                currentState().copy(
                    downloadProgress = null,
                    statusMessage = "無法啟動 Google Play 更新流程，請直接前往 Play 商店更新"
                )
            )
        }
    }

    fun onHostResume(context: Context, currentState: () -> AppUpdateUiState, updateState: (AppUpdateUiState) -> Unit) {
        manager(context).appUpdateInfo.addOnSuccessListener { info ->
            if (info.installStatus() == InstallStatus.DOWNLOADED) {
                cachedPlayInfo = info
                updateState(
                    currentState().copy(
                        isChecking = false,
                        downloadProgress = null,
                        isReadyToInstall = true,
                        availableUpdate = buildDisplayInfo(info),
                        statusMessage = "新版已於背景下載完成，點擊即可重新啟動完成升級"
                    )
                )
            }
        }
    }

    fun onHostDestroy() {
        installListener?.let { listener ->
            playManager?.unregisterListener(listener)
        }
        installListener = null
    }

    fun onUpdateFlowResult(resultCode: Int, currentState: () -> AppUpdateUiState, updateState: (AppUpdateUiState) -> Unit) {
        if (resultCode != Activity.RESULT_OK) {
            updateState(
                currentState().copy(
                    downloadProgress = null,
                    statusMessage = "已取消本次 Google Play 更新"
                )
            )
        }
    }

    private fun handlePlayInfo(
        info: PlayAppUpdateInfo,
        silent: Boolean,
        currentState: () -> AppUpdateUiState,
        updateState: (AppUpdateUiState) -> Unit
    ) {
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
            cachedPlayInfo = info
            updateState(
                currentState().copy(
                    isChecking = false,
                    downloadProgress = null,
                    isReadyToInstall = true,
                    availableUpdate = buildDisplayInfo(info),
                    statusMessage = "新版已於背景下載完成，點擊即可重新啟動完成升級"
                )
            )
            return
        }

        val hasFlexibleUpdate = info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE &&
            info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
        if (hasFlexibleUpdate) {
            cachedPlayInfo = info
            updateState(
                currentState().copy(
                    isChecking = false,
                    isReadyToInstall = false,
                    availableUpdate = buildDisplayInfo(info),
                    statusMessage = "Google Play 發現新版本，點擊即可於背景下載更新"
                )
            )
            return
        }

        cachedPlayInfo = null
        val msg = if (silent) {
            currentState().statusMessage
        } else {
            "目前已是 Google Play 最新版本 (v${BuildConfig.VERSION_NAME})"
        }
        updateState(
            currentState().copy(
                isChecking = false,
                availableUpdate = null,
                isReadyToInstall = false,
                statusMessage = msg
            )
        )
    }

    private fun registerListener(mgr: AppUpdateManager, currentState: () -> AppUpdateUiState, updateState: (AppUpdateUiState) -> Unit) {
        installListener?.let { mgr.unregisterListener(it) }
        val listener = InstallStateUpdatedListener { state: InstallState ->
            when (state.installStatus()) {
                InstallStatus.DOWNLOADING -> {
                    val total = state.totalBytesToDownload()
                    val pct = if (total > 0L) {
                        ((state.bytesDownloaded() * 100L) / total).toInt().coerceIn(0, 100)
                    } else {
                        0
                    }
                    updateState(
                        currentState().copy(
                            downloadProgress = pct,
                            statusMessage = "Google Play 背景下載更新中 ($pct%)…"
                        )
                    )
                }
                InstallStatus.DOWNLOADED -> {
                    updateState(
                        currentState().copy(
                            downloadProgress = null,
                            isReadyToInstall = true,
                            statusMessage = "新版已於背景下載完成，點擊即可重新啟動完成升級"
                        )
                    )
                }
                InstallStatus.FAILED,
                InstallStatus.CANCELED -> {
                    updateState(
                        currentState().copy(
                            downloadProgress = null,
                            statusMessage = "Google Play 更新未完成，請稍後重試"
                        )
                    )
                }
                else -> Unit
            }
        }
        installListener = listener
        mgr.registerListener(listener)
    }

    private fun buildDisplayInfo(info: PlayAppUpdateInfo): AppUpdateInfo = AppUpdateInfo(
        latestVersion = "Play #${info.availableVersionCode()}",
        releaseNotes = "",
        apkDownloadUrl = "",
        isNewerThanCurrent = true
    )

    private fun mapPlayUpdateError(error: Throwable): String {
        val code = (error as? InstallException)?.errorCode
        return when (code) {
            InstallErrorCode.ERROR_APP_NOT_OWNED,
            InstallErrorCode.ERROR_INSTALL_NOT_ALLOWED,
            InstallErrorCode.ERROR_API_NOT_AVAILABLE ->
                "此裝置非由 Google Play 商店安裝，請改由 Play 商店檢查更新"
            else -> "目前無法連線 Google Play 檢查更新，請稍後再試"
        }
    }
}
