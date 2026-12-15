package com.dwyanelin.dwyanebot.domain.nlu

import com.dwyanelin.dwyanebot.domain.audio.VoiceActivityBuffer
import com.dwyanelin.dwyanebot.domain.automation.AppWorkflowRecipes
import com.dwyanelin.dwyanebot.domain.model.AppSettings
import com.dwyanelin.dwyanebot.domain.model.CommandActionType
import com.dwyanelin.dwyanebot.domain.model.ContactAlias
import com.dwyanelin.dwyanebot.domain.model.InstalledAppInfo
import com.dwyanelin.dwyanebot.domain.model.ListeningMode
import com.dwyanelin.dwyanebot.domain.model.ParsedCommand
import com.dwyanelin.dwyanebot.domain.model.SafetyRiskLevel
import com.dwyanelin.dwyanebot.domain.model.UiAutomationTask
import com.dwyanelin.dwyanebot.domain.model.VoiceMacro
import com.dwyanelin.dwyanebot.domain.update.AppUpdateChecker
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DomainBehavioralCoverageTest {

    @Test
    fun localIntentParser_coversTimerAlarmAndNavigationVariants() {
        val secTimer = LocalIntentParser.parse("幫我倒數45秒")
        assertEquals(CommandActionType.SET_TIMER, secTimer.actionType)
        assertEquals(45, secTimer.durationSeconds)
        assertTrue(secTimer.spokenReply.contains("45 秒"))
        assertEquals("Dwyane 語音計時", secTimer.query)

        val labeledTimer = LocalIntentParser.parse("設一個3分鐘泡麵計時")
        assertEquals(CommandActionType.SET_TIMER, labeledTimer.actionType)
        assertEquals(180, labeledTimer.durationSeconds)
        assertEquals("泡麵", labeledTimer.query)

        val alarmNoLabel = LocalIntentParser.parse("設明天早上7點鬧鐘")
        assertEquals(CommandActionType.SET_ALARM, alarmNoLabel.actionType)
        assertEquals(7, alarmNoLabel.hour)
        assertNull(alarmNoLabel.query)

        val alarmWakeup = LocalIntentParser.parse("早上6點半叫我起床")
        assertEquals(CommandActionType.SET_ALARM, alarmWakeup.actionType)
        assertEquals("起床", alarmWakeup.query)

        val nearbyNav = LocalIntentParser.parse("附近哪裡有加油站")
        assertEquals(CommandActionType.NAVIGATE, nearbyNav.actionType)
        assertTrue(nearbyNav.query!!.contains("加油站"))

        val whereNav = LocalIntentParser.parse("台北101在哪裡")
        assertEquals(CommandActionType.NAVIGATE, whereNav.actionType)
        assertEquals("台北101在哪裡", whereNav.query)
    }

    @Test
    fun localIntentParser_coversCallMessageCameraSettingsAiOpenAppAndSearch() {
        val call = LocalIntentParser.parse("打電話給媽媽")
        assertEquals(CommandActionType.CALL_PHONE, call.actionType)
        assertEquals("媽媽", call.recipient)
        assertEquals(SafetyRiskLevel.CONFIRM_REQUIRED, call.riskLevel)

        val sms = LocalIntentParser.parse("傳簡訊給爸爸說晚點回家")
        assertEquals(CommandActionType.SEND_MESSAGE, sms.actionType)
        assertEquals("簡訊", sms.targetAppName)
        assertNull(sms.targetPackage)
        assertNull(sms.uiAutomationTask)
        assertEquals("晚點回家", sms.messageBody)

        val lineMsg = LocalIntentParser.parse(
            rawTranscript = "密Stacy說我快到了",
            contactAliases = listOf(ContactAlias("1", "Stacy", lineDisplayName = "Stacy Lin"))
        )
        assertEquals(CommandActionType.SEND_MESSAGE, lineMsg.actionType)
        assertEquals("LINE", lineMsg.targetAppName)
        assertEquals("Stacy Lin", lineMsg.recipient)
        assertNotNull(lineMsg.uiAutomationTask)

        val selfie = LocalIntentParser.parse("幫我自拍")
        assertEquals(CommandActionType.OPEN_CAMERA, selfie.actionType)
        assertEquals("selfie", selfie.query)

        val photo = LocalIntentParser.parse("拍照")
        assertEquals(CommandActionType.OPEN_CAMERA, photo.actionType)
        assertEquals("photo", photo.query)

        assertEquals("bluetooth", LocalIntentParser.parse("開啟藍牙設定").query)
        assertEquals("accessibility", LocalIntentParser.parse("打開無障礙設定").query)
        assertEquals("wifi", LocalIntentParser.parse("打開Wi-Fi設定").query)

        val askGemini = LocalIntentParser.parse("問Gemini台灣最高的山")
        assertEquals(CommandActionType.ASK_AI, askGemini.actionType)
        assertEquals("Gemini", askGemini.targetAppName)

        val askGpt = LocalIntentParser.parse("問ChatGPT如何煮咖哩")
        assertEquals(CommandActionType.ASK_AI, askGpt.actionType)
        assertEquals("ChatGPT", askGpt.targetAppName)

        val googleVerb = LocalIntentParser.parse("打開google搜尋台積電股價")
        assertEquals(CommandActionType.WEB_SEARCH, googleVerb.actionType)
        assertEquals("台積電股價", googleVerb.query)

        val openAppWithQuery = LocalIntentParser.parse("打開foodpanda找珍奶")
        assertEquals(CommandActionType.OPEN_APP, openAppWithQuery.actionType)
        assertEquals("foodpanda", openAppWithQuery.targetAppName)
        assertEquals("珍奶", openAppWithQuery.query)
        assertNotNull(openAppWithQuery.uiAutomationTask)

        val bareApp = LocalIntentParser.parse("Spotify")
        assertEquals(CommandActionType.OPEN_APP, bareApp.actionType)
        assertEquals("com.spotify.music", bareApp.targetPackage)

        val explicitSearch = LocalIntentParser.parse("查一下明天台北天氣")
        assertEquals(CommandActionType.WEB_SEARCH, explicitSearch.actionType)
        assertEquals("明天台北天氣", explicitSearch.query)

        val unrecognized = LocalIntentParser.parse("宇宙為什麼一直在膨脹呢")
        assertEquals(CommandActionType.NO_OP, unrecognized.actionType)
        assertEquals("", unrecognized.spokenReply)
        assertNull(unrecognized.query)
        assertEquals(0.0, unrecognized.confidence, 0.01)

        val casualCompound = CompoundCommandPlanner.plan("今天天氣很好然後明天要去吃飯")
        assertEquals(1, casualCompound.size)
        assertEquals(CommandActionType.NO_OP, casualCompound.first().command.actionType)

        val macroCmd = LocalIntentParser.parse(
            rawTranscript = "回家囉",
            macros = listOf(VoiceMacro("m1", "回家囉", "導航回家", "desc", enabled = true))
        )
        assertEquals("MACRO", macroCmd.sourceEngine)
        assertEquals(CommandActionType.NAVIGATE, macroCmd.actionType)
    }

    @Test
    fun safetyGatePolicy_coversEveryRiskAndActionBranch() {
        val safeNav = ParsedCommand(
            actionType = CommandActionType.NAVIGATE,
            rawTranscript = "導航回家",
            cleanedCommand = "導航回家",
            spokenReply = "ok"
        )
        assertFalse(SafetyGatePolicy.requiresConfirmation(safeNav, safetyGateEnabled = false))
        assertFalse(SafetyGatePolicy.requiresConfirmation(safeNav, safetyGateEnabled = true))

        val highRisk = safeNav.copy(riskLevel = SafetyRiskLevel.CONFIRM_REQUIRED)
        assertTrue(SafetyGatePolicy.requiresConfirmation(highRisk, safetyGateEnabled = true))
        assertFalse(SafetyGatePolicy.requiresConfirmation(highRisk, safetyGateEnabled = false))

        val call = safeNav.copy(actionType = CommandActionType.CALL_PHONE)
        assertTrue(SafetyGatePolicy.requiresConfirmation(call, safetyGateEnabled = true))

        val msg = safeNav.copy(actionType = CommandActionType.SEND_MESSAGE)
        assertFalse(SafetyGatePolicy.requiresConfirmation(msg, safetyGateEnabled = true))

        val media = safeNav.copy(actionType = CommandActionType.MEDIA_SEARCH)
        assertFalse(SafetyGatePolicy.requiresConfirmation(media, safetyGateEnabled = true))

        val autoSubmitApp = safeNav.copy(
            actionType = CommandActionType.OPEN_APP,
            uiAutomationTask = UiAutomationTask(targetPackage = "com.example", autoSubmit = true)
        )
        assertTrue(SafetyGatePolicy.requiresConfirmation(autoSubmitApp, safetyGateEnabled = true))

        val nonSubmitApp = safeNav.copy(
            actionType = CommandActionType.OPEN_APP,
            uiAutomationTask = UiAutomationTask(targetPackage = "com.example", autoSubmit = false)
        )
        assertFalse(SafetyGatePolicy.requiresConfirmation(nonSubmitApp, safetyGateEnabled = true))
    }

    @Test
    fun appAliasCatalog_handlesMergeFuzzyAndMediaDetection() {
        assertNull(AppAliasCatalog.findBestMatch("   "))

        val installed = listOf(
            InstalledAppInfo("YouTube", "com.google.android.youtube", listOf("影音")),
            InstalledAppInfo("My Custom Notes", "com.custom.notes", listOf("私人筆記")),
            InstalledAppInfo("RVX Extended", "app.rvx.android.youtube", emptyList()),
            InstalledAppInfo("RVX Music", "app.rvx.android.apps.youtube.music", emptyList())
        )
        val merged = AppAliasCatalog.mergeCatalogWithInstalled(installed)
        assertTrue(merged.any { it.packageName == "com.custom.notes" })

        val fuzzy = AppAliasCatalog.findBestMatch("我想用私人筆記app", installed)
        assertEquals("com.custom.notes", fuzzy?.packageName)

        val videoApps = AppAliasCatalog.detectInstalledVideoApps(installed)
        assertTrue(videoApps.any { it.packageName == "app.rvx.android.youtube" })
        assertTrue(AppAliasCatalog.detectInstalledVideoApps(emptyList()).isNotEmpty())

        val musicApps = AppAliasCatalog.detectInstalledMusicApps(installed)
        assertTrue(musicApps.any { it.packageName == "app.rvx.android.apps.youtube.music" })
        assertTrue(AppAliasCatalog.detectInstalledMusicApps(emptyList()).isNotEmpty())
    }

    @Test
    fun compoundCommandPlanner_handlesEmptyMacrosDelaysAndPriorities() {
        assertTrue(CompoundCommandPlanner.plan("   ").isEmpty())

        val disabledMacro = VoiceMacro("d1", "下班", "導航回家", "disabled", enabled = false)
        val (_, fromMacro) = CompoundCommandPlanner.splitClauses("下班", listOf(disabledMacro))
        assertFalse(fromMacro)

        val steps = CompoundCommandPlanner.plan(
            rawTranscript = "導航回家然後開Spotify接著播放周杰倫的歌再來設5分鐘計時"
        )
        assertEquals(4, steps.size)
        assertEquals(CommandActionType.SET_TIMER, steps[0].command.actionType)
        assertEquals(600L, steps[0].delayAfterMs)
        assertEquals(CommandActionType.MEDIA_SEARCH, steps[1].command.actionType)
        assertEquals(2_800L, steps[1].delayAfterMs)
        assertEquals(CommandActionType.OPEN_APP, steps[2].command.actionType)
        assertEquals(1_600L, steps[2].delayAfterMs)
        assertEquals(CommandActionType.NAVIGATE, steps[3].command.actionType)
        assertEquals(0L, steps[3].delayAfterMs)
    }

    @Test
    fun appWorkflowRecipes_coversOptionalBranches() {
        val igNoMsg = AppWorkflowRecipes.buildInstagramDmWorkflow(
            recipient = "stacy_lin",
            message = null
        )
        assertEquals(AppWorkflowRecipes.PKG_INSTAGRAM, igNoMsg.targetPackage)
        assertEquals(4, igNoMsg.steps.size)
        assertTrue(igNoMsg.steps.none { it.stepId.contains("send") })

        val lineNoMsg = AppWorkflowRecipes.buildLineMessageWorkflow(
            recipient = "Stacy",
            message = null
        )
        assertEquals(3, lineNoMsg.steps.size)
        assertTrue(lineNoMsg.steps.none { it.stepId.contains("send") })

        val shopeeNoSort = AppWorkflowRecipes.buildShopeeSearchWorkflow(
            productQuery = "藍牙耳機",
            sortByTopSales = false
        )
        assertEquals(3, shopeeNoSort.steps.size)

        assertTrue(AppWorkflowRecipes.isYouTubeMusicFamily(AppWorkflowRecipes.PKG_RVX_MUSIC))
        assertTrue(AppWorkflowRecipes.isYouTubeMusicFamily(AppWorkflowRecipes.PKG_REVANCED_MUSIC))
        assertTrue(AppWorkflowRecipes.isYouTubeMusicFamily(AppWorkflowRecipes.PKG_STOCK_YT_MUSIC))
        assertTrue(AppWorkflowRecipes.isYouTubeMusicFamily("custom.mod.youtube.music"))
        assertFalse(AppWorkflowRecipes.isYouTubeMusicFamily("com.spotify.music"))

        val rvxMusicWorkflow = AppWorkflowRecipes.buildYouTubeMusicSearchPlayWorkflow(
            packageName = AppWorkflowRecipes.PKG_RVX_MUSIC,
            query = "周杰倫"
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, rvxMusicWorkflow.targetPackage)
        assertEquals(1, rvxMusicWorkflow.steps.size)
        assertEquals(0, rvxMusicWorkflow.maxBackRecoveries)
        assertEquals("ytm_tap_play", rvxMusicWorkflow.steps[0].stepId)
        assertTrue(rvxMusicWorkflow.steps[0].viewIdHints.isEmpty())
        assertTrue("mini_player" in rvxMusicWorkflow.steps[0].excludeViewIdHints)
        assertTrue("隨機播放" in rvxMusicWorkflow.steps[0].descHints)

        assertTrue(AppWorkflowRecipes.isYouTubeVideoFamily(AppWorkflowRecipes.PKG_RVX_VIDEO))
        assertTrue(AppWorkflowRecipes.isYouTubeVideoFamily(AppWorkflowRecipes.PKG_REVANCED_VIDEO))
        assertTrue(AppWorkflowRecipes.isYouTubeVideoFamily(AppWorkflowRecipes.PKG_STOCK_YT_VIDEO))
        assertTrue(AppWorkflowRecipes.isYouTubeVideoFamily("custom.mod.youtube"))
        assertFalse(AppWorkflowRecipes.isYouTubeVideoFamily(AppWorkflowRecipes.PKG_RVX_MUSIC))

        val rvxVideoWorkflow = AppWorkflowRecipes.buildYouTubeVideoSearchPlayWorkflow(
            packageName = AppWorkflowRecipes.PKG_RVX_VIDEO,
            query = "周杰倫晴天"
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_VIDEO, rvxVideoWorkflow.targetPackage)
        assertEquals(1, rvxVideoWorkflow.steps.size)
        assertEquals(0, rvxVideoWorkflow.maxBackRecoveries)
        assertEquals("ytv_tap_first_video", rvxVideoWorkflow.steps[0].stepId)
        assertTrue("floaty_bar" in rvxVideoWorkflow.steps[0].excludeViewIdHints)
        assertTrue("觀看次數" in rvxVideoWorkflow.steps[0].descHints)

        assertTrue(AppWorkflowRecipes.isValidInstagramHandle("stacy_chen99"))
        assertTrue(AppWorkflowRecipes.isValidInstagramHandle("@dwyane.lin"))
        assertFalse(AppWorkflowRecipes.isValidInstagramHandle("媽媽"))
        assertFalse(AppWorkflowRecipes.isValidInstagramHandle("   "))

        assertNull(AppWorkflowRecipes.buildInstagramDirectDraftWorkflow("stacy_chen99", null))
        assertNull(AppWorkflowRecipes.buildInstagramDirectDraftWorkflow("stacy_chen99", "   "))
        val igDirectDraft = AppWorkflowRecipes.buildInstagramDirectDraftWorkflow("stacy_chen99", "我快到了")
        assertNotNull(igDirectDraft)
        assertEquals(2, igDirectDraft!!.steps.size)
        assertEquals(0, igDirectDraft.maxBackRecoveries)
        assertEquals("我快到了", igDirectDraft.steps[1].textPayload)
        assertTrue(igDirectDraft.steps.none { it.stepId.contains("send") })
    }

    @Test
    fun appUpdateChecker_coversMalformedFallbackAndRedirectBranches() {
        assertNull(AppUpdateChecker.parseGitHubReleaseJson("not-json", "2.1.0"))
        assertNull(AppUpdateChecker.parseGitHubReleaseJson("""{"body":"hi"}""", "2.1.0"))
        assertNull(
            AppUpdateChecker.parseGitHubReleaseJson(
                """{"tag_name":"v2.2.0","assets":[{"name":"SHA256SUMS.txt","browser_download_url":"https://x/s"}]}""",
                "2.1.0"
            )
        )

        val fallbackApk = AppUpdateChecker.parseGitHubReleaseJson(
            """{"tag_name":"V2.2.0","body":"notes","assets":[{"name":"custom-release.apk","browser_download_url":"https://x/a.apk"}]}""",
            "2.1.0"
        )
        assertNotNull(fallbackApk)
        assertEquals("2.2.0", fallbackApk!!.latestVersion)
        assertTrue(fallbackApk.isNewerThanCurrent)

        assertNull(AppUpdateChecker.parseRedirectLocationUrl("https://github.com/dwyanelin/dwyane-bot/releases", "2.1.0"))
        val redirect = AppUpdateChecker.parseRedirectLocationUrl(
            "https://github.com/dwyanelin/dwyane-bot/releases/tag/v2.2.0",
            "2.2.0"
        )
        assertNotNull(redirect)
        assertFalse(redirect!!.isNewerThanCurrent)
        assertTrue(AppUpdateChecker.isNewerVersion("2.1.0-debug", "v2.2"))
        assertFalse(AppUpdateChecker.isNewerVersion("2.2.0", "v2.1.9"))
    }

    @Test
    fun wakeWordDetectorAndVoiceActivityBuffer_coverEdgeCases() {
        val push = WakeWordDetector.evaluate("導航回家", ListeningMode.PUSH_TO_TALK, listOf("hey dwyane"))
        assertTrue(push.triggered)
        assertEquals("導航回家", push.commandPayload)

        val alwaysOn = WakeWordDetector.evaluate("導航回家", ListeningMode.ALWAYS_ON, listOf("hey dwyane"))
        assertTrue(alwaysOn.triggered)

        val wakeOnly = WakeWordDetector.evaluate("hey dwyane", ListeningMode.WAKE_WORD, listOf("hey dwyane"))
        assertTrue(wakeOnly.triggered)
        assertEquals("", wakeOnly.commandPayload)

        assertEquals(0.0, VoiceActivityBuffer.computeRms(ShortArray(0), 0), 0.001)

        val vad = VoiceActivityBuffer(
            sampleRate = 1_000,
            speechThresholdRms = 500,
            minSpeechMs = 100,
            silenceTailMs = 100,
            maxUtteranceMs = 300,
            preRollMs = 50
        )
        assertNull(vad.feedFrame(ShortArray(0), 0))
        val loud = ShortArray(100) { 2000 }
        assertNull(vad.feedFrame(loud))
        assertTrue(vad.isCurrentlySpeaking)
        assertNull(vad.feedFrame(loud))
        val flushedByMax = vad.feedFrame(loud)
        assertNotNull(flushedByMax)
        assertFalse(vad.isCurrentlySpeaking)
    }

    @Test
    fun extendedMatchers_coversDeviceControlAndMediaFallbacks() {
        val volMax = LocalIntentParser.parse("音量調到最大")
        assertEquals(CommandActionType.DEVICE_CONTROL, volMax.actionType)

        val volPct = LocalIntentParser.parse("音量調到50%")
        assertEquals(CommandActionType.DEVICE_CONTROL, volPct.actionType)

        val mute = LocalIntentParser.parse("手機靜音")
        assertEquals(CommandActionType.DEVICE_CONTROL, mute.actionType)

        val torchOn = LocalIntentParser.parse("打開手電筒")
        assertEquals(CommandActionType.DEVICE_CONTROL, torchOn.actionType)

        val torchOff = LocalIntentParser.parse("關閉手電筒")
        assertEquals(CommandActionType.DEVICE_CONTROL, torchOff.actionType)

        val dndOn = LocalIntentParser.parse("開啟勿擾模式")
        assertEquals(CommandActionType.DEVICE_CONTROL, dndOn.actionType)

        val hotspot = LocalIntentParser.parse("開啟熱點")
        assertEquals(CommandActionType.DEVICE_CONTROL, hotspot.actionType)

        val rvxDefaultRoute = LocalIntentParser.parse(
            rawTranscript = "用YouTube播放周杰倫",
            settings = AppSettings(defaultVideoPackage = "app.rvx.android.youtube")
        )
        assertEquals(CommandActionType.MEDIA_SEARCH, rvxDefaultRoute.actionType)
        assertEquals("app.rvx.android.youtube", rvxDefaultRoute.targetPackage)
    }
}
