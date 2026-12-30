package com.dwyanelin.voiceshortcuts.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandbySessionStateTest {

    @Test
    fun singleShotFromIdleStopsServiceOnCompletion() {
        val state = StandbySessionState()

        state.onStartSingleShot()
        assertTrue(state.isSingleShot)
        assertFalse(state.shouldContinueListening)
        assertFalse(state.resumeStandbyAfterSingleShot)

        assertEquals(SingleShotCompletionAction.STOP_SERVICE, state.onCompleteSingleShot())
        assertFalse(state.isSingleShot)
        assertFalse(state.shouldContinueListening)
    }

    @Test
    fun singleShotDuringStandbyResumesStandbyOnCompletion() {
        val state = StandbySessionState()
        state.onStartStandby()
        assertTrue(state.shouldContinueListening)

        state.onStartSingleShot()
        assertTrue(state.isSingleShot)
        assertFalse(state.shouldContinueListening)
        assertTrue(state.resumeStandbyAfterSingleShot)

        assertEquals(SingleShotCompletionAction.RESUME_STANDBY, state.onCompleteSingleShot())
        assertFalse(state.isSingleShot)
        assertTrue(state.shouldContinueListening)
        assertFalse(state.resumeStandbyAfterSingleShot)
    }

    @Test
    fun repeatedSingleShotDuringStandbyPreservesResumeIntent() {
        val state = StandbySessionState()
        state.onStartStandby()
        state.onStartSingleShot()
        // Triggering single-shot again before the first one finishes must still remember standby
        state.onStartSingleShot()
        assertTrue(state.resumeStandbyAfterSingleShot)

        assertEquals(SingleShotCompletionAction.RESUME_STANDBY, state.onCompleteSingleShot())
        assertTrue(state.shouldContinueListening)
    }

    @Test
    fun explicitStopDuringSingleShotClearsStandbyResumeIntent() {
        val state = StandbySessionState()
        state.onStartStandby()
        state.onStartSingleShot()
        state.onStopAll()

        assertFalse(state.isSingleShot)
        assertFalse(state.shouldContinueListening)
        assertFalse(state.resumeStandbyAfterSingleShot)
        assertEquals(SingleShotCompletionAction.STOP_SERVICE, state.onCompleteSingleShot())
    }
}
