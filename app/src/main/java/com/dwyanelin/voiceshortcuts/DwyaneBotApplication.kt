package com.dwyanelin.voiceshortcuts

import android.app.Application
import com.dwyanelin.voiceshortcuts.service.AssistantRuntimeBus

class DwyaneBotApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AssistantRuntimeBus.initialize(this)
    }
}
