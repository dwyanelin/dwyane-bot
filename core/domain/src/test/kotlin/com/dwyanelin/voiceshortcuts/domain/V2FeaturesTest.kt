package com.dwyanelin.voiceshortcuts.domain

import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.WebhookShortcut
import com.dwyanelin.voiceshortcuts.domain.nlu.AppAliasCatalog
import com.dwyanelin.voiceshortcuts.domain.nlu.LocalIntentParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V2FeaturesTest {

    @Test
    fun `extracts custom reminder label when setting alarm`() {
        val cmd = LocalIntentParser.parse("定個下午5點的鬧鐘提醒我要去蝦皮店到店")
        assertEquals(CommandActionType.SET_ALARM, cmd.actionType)
        assertEquals(17, cmd.hour)
        assertEquals(0, cmd.minute)
        assertEquals("要去蝦皮店到店", cmd.query)
        assertTrue(cmd.spokenReply.contains("要去蝦皮店到店"))
    }

    @Test
    fun `parses Notion To-Do and Idea voice commands into separate buckets`() {
        val todoCmd = LocalIntentParser.parse("打開notion紀錄我等等要去藥局的toDoList")
        assertEquals(CommandActionType.NOTION_WRITE, todoCmd.actionType)
        assertEquals(LocalIntentParser.NOTION_TARGET_TODO, todoCmd.targetAppName)
        assertEquals("我等等要去藥局", todoCmd.query)

        val ideaCmd = LocalIntentParser.parse("存靈感進Notion 明天把介面改成深海藍")
        assertEquals(CommandActionType.NOTION_WRITE, ideaCmd.actionType)
        assertEquals(LocalIntentParser.NOTION_TARGET_IDEA, ideaCmd.targetAppName)
        assertEquals("明天把介面改成深海藍", ideaCmd.query)
    }

    @Test
    fun `routes media to RVX or user-configured default video and music packages`() {
        val installed = listOf(
            InstalledAppInfo("RVX", "app.rvx.android.youtube"),
            InstalledAppInfo("RVX Music", "app.rvx.android.apps.youtube.music")
        )
        val settings = AppSettings(
            defaultVideoPackage = "app.rvx.android.youtube",
            defaultMusicPackage = "app.rvx.android.apps.youtube.music"
        )

        val explicitRvx = LocalIntentParser.parse(
            rawTranscript = "用 RVX 播放周杰倫晴天",
            installedApps = installed
        )
        assertEquals(CommandActionType.MEDIA_SEARCH, explicitRvx.actionType)
        assertEquals("app.rvx.android.youtube", explicitRvx.targetPackage)
        assertEquals("周杰倫晴天", explicitRvx.query)

        val defaultMusic = LocalIntentParser.parse(
            rawTranscript = "我想聽告五人的歌",
            installedApps = installed,
            settings = settings
        )
        assertEquals(CommandActionType.MEDIA_SEARCH, defaultMusic.actionType)
        assertEquals("app.rvx.android.apps.youtube.music", defaultMusic.targetPackage)

        // Simplified Play -> Music, Watch -> Video auto-detection even without explicit Settings
        val playAutoMusic = LocalIntentParser.parse("播放周杰倫", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_SEARCH, playAutoMusic.actionType)
        assertEquals("app.rvx.android.apps.youtube.music", playAutoMusic.targetPackage)
        assertEquals("周杰倫", playAutoMusic.query)

        val watchAutoVideo = LocalIntentParser.parse("觀看周杰倫", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_SEARCH, watchAutoVideo.actionType)
        assertEquals("app.rvx.android.youtube", watchAutoVideo.targetPackage)
        assertEquals("周杰倫", watchAutoVideo.query)

        val wantToWatch = LocalIntentParser.parse("我想看蔡阿嘎的影片", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_SEARCH, wantToWatch.actionType)
        assertEquals("app.rvx.android.youtube", wantToWatch.targetPackage)
        assertEquals("蔡阿嘎", wantToWatch.query)

        // Bare single-char "看" does NOT falsely hijack casual speech; stays silent NO_OP
        val casualCheck = LocalIntentParser.parse("看一下明天台北天氣", installedApps = installed)
        assertEquals(CommandActionType.NO_OP, casualCheck.actionType)
        assertEquals("", casualCheck.spokenReply)

        // Fresh install without RVX falls back cleanly to stock YouTube Music / YouTube
        val stockMusic = LocalIntentParser.parse("播放周杰倫")
        assertEquals("com.google.android.apps.youtube.music", stockMusic.targetPackage)
        val stockVideo = LocalIntentParser.parse("觀看周杰倫")
        assertEquals("com.google.android.youtube", stockVideo.targetPackage)

        assertEquals(1, AppAliasCatalog.detectInstalledVideoApps(installed).size)
        assertEquals(1, AppAliasCatalog.detectInstalledMusicApps(installed).size)
    }

    @Test
    fun `parses local device controls and custom smart home webhooks`() {
        val torchOn = LocalIntentParser.parse("幫我開手電筒")
        assertEquals(CommandActionType.DEVICE_CONTROL, torchOn.actionType)
        assertEquals("flashlight_on", torchOn.query)

        val volSet = LocalIntentParser.parse("音量調到60%")
        assertEquals(CommandActionType.DEVICE_CONTROL, volSet.actionType)
        assertEquals("volume_set:60", volSet.query)

        val hotspot = LocalIntentParser.parse("開啟熱點")
        assertEquals(CommandActionType.DEVICE_CONTROL, hotspot.actionType)
        assertEquals("hotspot", hotspot.query)

        val hook = WebhookShortcut(
            id = "hk_ac",
            triggerPhrase = "開客廳冷氣",
            url = "https://ha.local/api/webhook/ac_on"
        )
        val hookCmd = LocalIntentParser.parse("開客廳冷氣", webhooks = listOf(hook))
        assertEquals(CommandActionType.WEBHOOK, hookCmd.actionType)
        assertEquals("hk_ac", hookCmd.query)
    }
}
