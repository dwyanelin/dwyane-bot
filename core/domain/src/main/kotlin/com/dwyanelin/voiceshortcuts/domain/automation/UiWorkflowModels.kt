package com.dwyanelin.voiceshortcuts.domain.automation

enum class UiStepAction {
    CLICK_NODE,
    INPUT_TEXT,
    SUBMIT_SEARCH,
    CLICK_RESULT_TEXT,
    CLICK_OPTIONAL,
    CLICK_TOP_RIGHT_HEADER_BUTTON,
    CLICK_OVERLAY_ROW,
    SELECT_PLAYBACK_SPEED
}

data class UiStepRule(
    val stepId: String,
    val description: String,
    val action: UiStepAction,
    val textHints: List<String> = emptyList(),
    val descHints: List<String> = emptyList(),
    val viewIdHints: List<String> = emptyList(),
    val excludeViewIdHints: List<String> = emptyList(),
    val textPayload: String? = null,
    val settleDelayMs: Long = 700L,
    val maxWaitMs: Long = 6_500L,
    val optional: Boolean = false
)

data class MultiStepUiWorkflow(
    val id: String,
    val label: String,
    val targetPackage: String,
    val steps: List<UiStepRule>,
    val expiresAtEpochMs: Long,
    val maxBackRecoveries: Int = 3
)
