package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import com.dwyanelin.voiceshortcuts.domain.model.SafetyRiskLevel

object SafetyGatePolicy {

    fun requiresConfirmation(command: ParsedCommand, safetyGateEnabled: Boolean): Boolean {
        if (!safetyGateEnabled) return false
        if (command.riskLevel == SafetyRiskLevel.CONFIRM_REQUIRED) return true
        return when (command.actionType) {
            CommandActionType.CALL_PHONE -> true
            CommandActionType.MEDIA_SEARCH,
            CommandActionType.SEND_MESSAGE -> false
            else -> command.uiAutomationTask?.autoSubmit == true
        }
    }
}
