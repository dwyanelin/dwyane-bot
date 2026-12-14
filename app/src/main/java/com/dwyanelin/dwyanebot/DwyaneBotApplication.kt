package com.dwyanelin.dwyanebot

import android.app.Application
import com.dwyanelin.dwyanebot.service.AssistantRuntimeBus

class DwyaneBotApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AssistantRuntimeBus.initialize(this)
    }
}
