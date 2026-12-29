package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.automation.AppWorkflowRecipes
import com.dwyanelin.voiceshortcuts.domain.automation.UiStepAction
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackSpeedIntentParserTest {

    private val installed = listOf(
        InstalledAppInfo("RVX", AppWorkflowRecipes.PKG_RVX_VIDEO),
        InstalledAppInfo("RVX Music", AppWorkflowRecipes.PKG_RVX_MUSIC),
        InstalledAppInfo("YouTube", AppWorkflowRecipes.PKG_STOCK_YT_VIDEO)
    )

    @Test
    fun `parses absolute numeric and Chinese spoken speeds cleanly`() {
        val cases = listOf(
            "1.5倍速" to "set:1.5",
            "調成 1.25 倍" to "set:1.25",
            "兩倍速" to "set:2",
            "一點五倍速" to "set:1.5",
            "一點二五倍" to "set:1.25",
            "零點七五倍速" to "set:0.75",
            "半倍速" to "set:0.5",
            "一倍半" to "set:1.5",
            "兩倍半" to "set:2.5",
            "播放速度調到 1.75" to "set:1.75",
            "恢復正常速度" to "set:1",
            "正常倍速" to "set:1",
            "2x" to "set:2"
        )

        for ((phrase, expectedSpec) in cases) {
            val parsed = LocalIntentParser.parse(
                rawTranscript = phrase,
                installedApps = installed,
                settings = AppSettings()
            )
            assertEquals("Failed for phrase: $phrase", CommandActionType.MEDIA_PLAYBACK_SPEED, parsed.actionType)
            assertEquals("Wrong spec for phrase: $phrase", expectedSpec, parsed.query)
            assertNull("Unspecified app should keep targetPackage null for foreground-first: $phrase", parsed.targetPackage)
        }
    }

    @Test
    fun `parses relative faster and slower speed commands`() {
        val fasterPhrases = listOf("播快一點", "播放加速", "調快一點", "影片快一點", "音樂加速", "加快播放速度")
        val slowerPhrases = listOf("播慢一點", "降速播放", "調慢一點", "影片慢一點", "音樂調慢", "放慢播放速度")

        for (phrase in fasterPhrases) {
            val parsed = LocalIntentParser.parse(phrase, installedApps = installed)
            assertEquals("Expected speed action for $phrase", CommandActionType.MEDIA_PLAYBACK_SPEED, parsed.actionType)
            assertEquals(PlaybackSpeedIntentParser.SPEC_FASTER, parsed.query)
        }
        for (phrase in slowerPhrases) {
            val parsed = LocalIntentParser.parse(phrase, installedApps = installed)
            assertEquals("Expected speed action for $phrase", CommandActionType.MEDIA_PLAYBACK_SPEED, parsed.actionType)
            assertEquals(PlaybackSpeedIntentParser.SPEC_SLOWER, parsed.query)
        }
    }

    @Test
    fun `does not falsely trigger on casual speech or unrelated multiply nouns`() {
        val nonSpeedPhrases = listOf(
            "走快一點",
            "慢一點沒關係",
            "買兩倍份量",
            "領十倍券",
            "音量調大兩倍",
            "播放周杰倫",
            "十倍速"
        )

        for (phrase in nonSpeedPhrases) {
            val parsed = LocalIntentParser.parse(phrase, installedApps = installed)
            assertNotEquals("Should not match playback speed: $phrase", CommandActionType.MEDIA_PLAYBACK_SPEED, parsed.actionType)
        }
    }

    @Test
    fun `resolves explicit app or media category targets when spoken`() {
        val rvxMusicCmd = LocalIntentParser.parse("用 RVX Music 調成 1.5 倍速", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_PLAYBACK_SPEED, rvxMusicCmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, rvxMusicCmd.targetPackage)

        val videoCmd = LocalIntentParser.parse("影片兩倍速", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_PLAYBACK_SPEED, videoCmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_RVX_VIDEO, videoCmd.targetPackage)

        val musicCmd = LocalIntentParser.parse("音樂播慢一點", installedApps = installed)
        assertEquals(CommandActionType.MEDIA_PLAYBACK_SPEED, musicCmd.actionType)
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, musicCmd.targetPackage)
    }

    @Test
    fun `foreground-first target package resolution follows strict priority order`() {
        val explicitWins = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = AppWorkflowRecipes.PKG_RVX_MUSIC,
            foregroundPackage = AppWorkflowRecipes.PKG_RVX_VIDEO,
            lastActiveMediaPackage = AppWorkflowRecipes.PKG_STOCK_YT_VIDEO,
            installedApps = installed,
            settings = AppSettings()
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, explicitWins)

        val foregroundWins = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = null,
            foregroundPackage = AppWorkflowRecipes.PKG_RVX_VIDEO,
            lastActiveMediaPackage = AppWorkflowRecipes.PKG_RVX_MUSIC,
            installedApps = installed,
            settings = AppSettings()
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_VIDEO, foregroundWins)

        val lastMediaWinsWhenMapsForeground = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = null,
            foregroundPackage = "com.google.android.apps.maps",
            lastActiveMediaPackage = AppWorkflowRecipes.PKG_RVX_MUSIC,
            installedApps = installed,
            settings = AppSettings()
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, lastMediaWinsWhenMapsForeground)

        val settingsDefaultWinsWhenNoHistory = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = null,
            foregroundPackage = "com.google.android.apps.maps",
            lastActiveMediaPackage = null,
            installedApps = installed,
            settings = AppSettings(defaultMusicPackage = AppWorkflowRecipes.PKG_RVX_MUSIC)
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_MUSIC, settingsDefaultWinsWhenNoHistory)

        val installedFallback = PlaybackSpeedIntentParser.resolveTargetMediaPackage(
            explicitPackage = null,
            foregroundPackage = null,
            lastActiveMediaPackage = null,
            installedApps = installed,
            settings = AppSettings()
        )
        assertEquals(AppWorkflowRecipes.PKG_RVX_VIDEO, installedFallback)
    }

    @Test
    fun `computes relative next speed with clamping and fallback defaults`() {
        assertEquals(1.25, PlaybackSpeedIntentParser.computeNextRelativeSpeed(null, faster = true), 0.001)
        assertEquals(0.75, PlaybackSpeedIntentParser.computeNextRelativeSpeed(null, faster = false), 0.001)
        assertEquals(1.5, PlaybackSpeedIntentParser.computeNextRelativeSpeed(1.25, faster = true), 0.001)
        assertEquals(1.0, PlaybackSpeedIntentParser.computeNextRelativeSpeed(1.25, faster = false), 0.001)
        assertEquals(4.0, PlaybackSpeedIntentParser.computeNextRelativeSpeed(4.0, faster = true), 0.001)
        assertEquals(0.25, PlaybackSpeedIntentParser.computeNextRelativeSpeed(0.25, faster = false), 0.001)
        assertEquals(1.4, PlaybackSpeedIntentParser.computeNextRelativeSpeed(1.15, faster = true), 0.001)
    }

    @Test
    fun `picks real next step from visible speed options across RVX Music and YouTube grids`() {
        val rvxMusicOptions = listOf(0.25, 0.5, 0.75, 1.0, 1.2, 1.5, 1.75, 2.0)
        assertEquals(
            1.2,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_FASTER,
                rvxMusicOptions,
                currentSpeed = 1.0
            )!!,
            0.001
        )
        assertEquals(
            1.5,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_FASTER,
                rvxMusicOptions,
                currentSpeed = 1.2
            )!!,
            0.001
        )
        assertEquals(
            1.0,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_SLOWER,
                rvxMusicOptions,
                currentSpeed = 1.2
            )!!,
            0.001
        )
        assertEquals(
            0.75,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_SLOWER,
                rvxMusicOptions,
                currentSpeed = null
            )!!,
            0.001
        )
        assertEquals(
            2.0,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_FASTER,
                rvxMusicOptions,
                currentSpeed = 2.0
            )!!,
            0.001
        )
        assertEquals(
            0.25,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_SLOWER,
                rvxMusicOptions,
                currentSpeed = 0.25
            )!!,
            0.001
        )
        assertNull(
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                "set:1.25",
                rvxMusicOptions,
                currentSpeed = 1.0,
                allowNearestFallback = false
            )
        )
        assertEquals(
            1.2,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                "set:1.25",
                rvxMusicOptions,
                currentSpeed = 1.0,
                allowNearestFallback = true
            )!!,
            0.001
        )
        assertEquals(
            1.25,
            PlaybackSpeedIntentParser.pickTargetSpeedFromOptions(
                PlaybackSpeedIntentParser.SPEC_FASTER,
                listOf(0.5, 0.75, 1.0, 1.25, 1.5, 2.0),
                currentSpeed = 1.0
            )!!,
            0.001
        )
        assertNull(PlaybackSpeedIntentParser.pickTargetSpeedFromOptions("faster", emptyList(), 1.0))
        assertNull(PlaybackSpeedIntentParser.pickTargetSpeedFromOptions("unknown", rvxMusicOptions, 1.0))
    }

    @Test
    fun `extracts and matches speed labels safely without substring collisions`() {
        assertEquals(1.0, PlaybackSpeedIntentParser.extractSpeedFromNodeText("正常")!!, 0.001)
        assertEquals(1.0, PlaybackSpeedIntentParser.extractSpeedFromNodeText("Normal")!!, 0.001)
        assertEquals(1.25, PlaybackSpeedIntentParser.extractSpeedFromNodeText("播放速度 1.25 倍")!!, 0.001)
        assertEquals(1.5, PlaybackSpeedIntentParser.extractSpeedFromNodeText("1.5x")!!, 0.001)
        assertNull(PlaybackSpeedIntentParser.extractSpeedFromNodeText("沒有速度數字"))
        assertNull(PlaybackSpeedIntentParser.extractSpeedFromNodeText("100x"))

        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("正常", 1.0))
        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("Normal", 1.0))
        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1x", 1.0))
        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.0x", 1.0))
        assertFalse(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.25x", 1.0))

        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.5x", 1.5))
        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.5 倍", 1.5))
        assertTrue(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.5", 1.5))
        assertFalse(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("0.5x", 1.5))
        assertFalse(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("1.55x", 1.5))
        assertFalse(PlaybackSpeedIntentParser.matchesTargetSpeedLabel("觀看 1.5 萬次", 1.5))
    }

    @Test
    fun `builds dual-path playback speed workflows for video and music and orders compound commands`() {
        val videoWorkflow = AppWorkflowRecipes.buildYouTubePlaybackSpeedWorkflow(
            packageName = AppWorkflowRecipes.PKG_RVX_VIDEO,
            speedSpec = "set:1.5",
            speedSummary = "1.5x"
        )
        assertEquals(6, videoWorkflow.steps.size)
        assertEquals(UiStepAction.SELECT_PLAYBACK_SPEED, videoWorkflow.steps.last().action)

        val musicWorkflow = AppWorkflowRecipes.buildYouTubePlaybackSpeedWorkflow(
            packageName = AppWorkflowRecipes.PKG_RVX_MUSIC,
            speedSpec = PlaybackSpeedIntentParser.SPEC_FASTER,
            speedSummary = "加快一階"
        )
        assertEquals(5, musicWorkflow.steps.size)
        assertEquals(UiStepAction.SELECT_PLAYBACK_SPEED, musicWorkflow.steps.last().action)
        val musicExpandStep = musicWorkflow.steps.first { it.stepId == "speed_expand_mini_player" }
        assertTrue("mini_player_metadata" in musicExpandStep.viewIdHints)
        assertFalse("mini_player" in musicExpandStep.viewIdHints)
        val musicMenuStep = musicWorkflow.steps.first { it.stepId == "speed_tap_player_settings" }
        assertFalse("menu_button" in musicMenuStep.viewIdHints)
        assertTrue("avatar" in musicMenuStep.excludeViewIdHints)
        assertTrue("toolbar" in musicMenuStep.excludeViewIdHints)

        val compound = CompoundCommandPlanner.plan(
            rawTranscript = "觀看周杰倫並調成 1.5 倍速",
            installedApps = installed
        )
        assertEquals(2, compound.size)
        assertEquals(CommandActionType.MEDIA_SEARCH, compound[0].command.actionType)
        assertEquals(CommandActionType.MEDIA_PLAYBACK_SPEED, compound[1].command.actionType)
    }
}
