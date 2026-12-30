package com.dwyanelin.voiceshortcuts.service

internal enum class SingleShotCompletionAction {
    RESUME_STANDBY,
    STOP_SERVICE
}

/**
 * Tracks continuous standby vs single-shot voice capture lifecycle so a single-shot
 * request triggered during standby restores standby upon completion instead of stopping it.
 */
internal class StandbySessionState {
    var shouldContinueListening: Boolean = false
        private set
    var isSingleShot: Boolean = false
        private set
    var resumeStandbyAfterSingleShot: Boolean = false
        private set

    fun onStartStandby() {
        isSingleShot = false
        resumeStandbyAfterSingleShot = false
        shouldContinueListening = true
    }

    fun onStartSingleShot() {
        resumeStandbyAfterSingleShot = shouldContinueListening || resumeStandbyAfterSingleShot
        isSingleShot = true
        shouldContinueListening = false
    }

    fun onCompleteSingleShot(): SingleShotCompletionAction {
        isSingleShot = false
        return if (resumeStandbyAfterSingleShot) {
            resumeStandbyAfterSingleShot = false
            shouldContinueListening = true
            SingleShotCompletionAction.RESUME_STANDBY
        } else {
            shouldContinueListening = false
            SingleShotCompletionAction.STOP_SERVICE
        }
    }

    fun onStopAll() {
        isSingleShot = false
        resumeStandbyAfterSingleShot = false
        shouldContinueListening = false
    }
}
