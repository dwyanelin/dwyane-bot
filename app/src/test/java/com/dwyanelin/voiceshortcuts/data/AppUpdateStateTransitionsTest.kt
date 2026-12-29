package com.dwyanelin.voiceshortcuts.data

import com.dwyanelin.voiceshortcuts.domain.update.AppUpdateInfo
import com.dwyanelin.voiceshortcuts.service.AppUpdateUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateStateTransitionsTest {

    private val sampleUpdate = AppUpdateInfo(
        latestVersion = "Play #288",
        releaseNotes = "",
        apkDownloadUrl = "",
        isNewerThanCurrent = true
    )

    @Test
    fun silentAvailableShowsDialogOnceAndRespectsDismissalUntilManualCheck() {
        val initial = AppUpdateUiState(currentVersion = "2.5.287")
        val shown = AppUpdateStateTransitions.onUpdateAvailable(initial, sampleUpdate, silent = true)
        assertTrue(shown.showAvailableDialog)
        assertFalse(shown.showInstallReadyDialog)

        val dismissed = AppUpdateStateTransitions.onDismissDialog(shown)
        assertFalse(dismissed.showAvailableDialog)
        assertEquals("Play #288", dismissed.dismissedAvailableVersion)

        val silentRecheck = AppUpdateStateTransitions.onUpdateAvailable(dismissed, sampleUpdate, silent = true)
        assertFalse(silentRecheck.showAvailableDialog)

        val manualRecheck = AppUpdateStateTransitions.onUpdateAvailable(silentRecheck, sampleUpdate, silent = false)
        assertTrue(manualRecheck.showAvailableDialog)
        assertNull(manualRecheck.dismissedAvailableVersion)
    }

    @Test
    fun startDownloadThenCompleteTransitionsModalCleanly() {
        val available = AppUpdateStateTransitions.onUpdateAvailable(
            AppUpdateUiState(currentVersion = "2.5.287"),
            sampleUpdate,
            silent = true
        )
        val started = AppUpdateStateTransitions.onStartUpdateFlow(available)
        assertFalse(started.showAvailableDialog)

        val downloading = AppUpdateStateTransitions.onDownloadProgress(started, 42)
        assertEquals(42, downloading.downloadProgress)
        assertFalse(downloading.showAvailableDialog)

        val downloaded = AppUpdateStateTransitions.onUpdateDownloaded(
            downloading,
            sampleUpdate,
            fromLiveListener = true
        )
        assertTrue(downloaded.isReadyToInstall)
        assertTrue(downloaded.showInstallReadyDialog)
        assertNull(downloaded.downloadProgress)

        val completing = AppUpdateStateTransitions.onCompleteUpdate(downloaded)
        assertFalse(completing.showInstallReadyDialog)
    }

    @Test
    fun dismissedInstallReadyDialogDoesNotReopenOnResumeButDoesOnFreshDownload() {
        val downloaded = AppUpdateStateTransitions.onUpdateDownloaded(
            AppUpdateUiState(currentVersion = "2.5.287"),
            sampleUpdate,
            fromLiveListener = true
        )
        val dismissed = AppUpdateStateTransitions.onDismissDialog(downloaded)
        assertFalse(dismissed.showInstallReadyDialog)
        assertEquals("Play #288", dismissed.dismissedInstallReadyVersion)

        val resumed = AppUpdateStateTransitions.onUpdateDownloaded(
            dismissed,
            sampleUpdate,
            fromLiveListener = false
        )
        assertFalse(resumed.showInstallReadyDialog)

        val liveEvent = AppUpdateStateTransitions.onUpdateDownloaded(
            resumed,
            sampleUpdate,
            fromLiveListener = true
        )
        assertTrue(liveEvent.showInstallReadyDialog)
    }

    @Test
    fun upToDateAndFailureClearDialogs() {
        val shown = AppUpdateStateTransitions.onUpdateAvailable(
            AppUpdateUiState(currentVersion = "2.5.287"),
            sampleUpdate,
            silent = false
        )
        val upToDate = AppUpdateStateTransitions.onUpToDate(shown, silent = false, currentVersionName = "2.5.287")
        assertFalse(upToDate.showAvailableDialog)
        assertFalse(upToDate.showInstallReadyDialog)
        assertNull(upToDate.availableUpdate)

        val failed = AppUpdateStateTransitions.onCheckFailed(shown, silent = false, errorMessage = "error")
        assertFalse(failed.showAvailableDialog)
        assertEquals("error", failed.statusMessage)
    }
}
