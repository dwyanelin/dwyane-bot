package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel

object SafetyGatePolicy {

    fun requiresConfirmation(
        command: ParsedCommand,
        safetyGateEnabled: Boolean
    ): Boolean {
        if (!safetyGateEnabled) return false
        if (command.riskLevel == SafetyRiskLevel.CONFIRM_REQUIRED) return true
        return when (command.actionType) {
            CommandActionType.CALL_PHONE,
            CommandActionType.SEND_MESSAGE -> true
            CommandActionType.MEDIA_SEARCH -> false
            else -> command.uiAutomationTask?.autoSubmit == true
        }
    }
}
