package com.dwyanelin.voiceshortcuts

import android.app.Application
import com.dwyanelin.voiceshortcuts.service.AssistantRuntimeBus

class VoiceShortcutsApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AssistantRuntimeBus.initialize(this)
    }
}
