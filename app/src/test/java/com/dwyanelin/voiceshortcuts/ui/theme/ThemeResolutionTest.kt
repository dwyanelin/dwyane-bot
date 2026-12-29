package com.dwyanelin.voiceshortcuts.ui.theme

import androidx.compose.ui.graphics.Color
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.ListeningMode
import com.dwyanelin.voiceshortcuts.domain.model.ThemeMode
import com.dwyanelin.voiceshortcuts.requiresStandbyRestart
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeResolutionTest {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Test
    fun resolveDarkThemeHonorsExplicitOverridesAndSystemMode() {
        assertFalse(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false))
        assertTrue(resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = false))
        assertFalse(resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = false))
        assertTrue(resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = true))
    }

    @Test
    fun legacyV25SettingsJsonDefaultsToSystemThemeWithoutDynamicColor() {
        val legacyJson = """{"listeningMode":"WAKE_WORD","vadSensitivityRms":1100}"""
        val decoded = json.decodeFromString<AppSettings>(legacyJson)
        assertEquals(ThemeMode.SYSTEM, decoded.themeMode)
        assertFalse(decoded.dynamicColorEnabled)
    }

    @Test
    fun themePreferencesRoundTripThroughJsonSerialization() {
        val custom = AppSettings(
            themeMode = ThemeMode.LIGHT,
            dynamicColorEnabled = true
        )
        val encoded = json.encodeToString(custom)
        val decoded = json.decodeFromString<AppSettings>(encoded)
        assertEquals(ThemeMode.LIGHT, decoded.themeMode)
        assertTrue(decoded.dynamicColorEnabled)
    }

    @Test
    fun appearanceChangesDoNotRestartVoiceStandby() {
        val base = AppSettings()
        assertFalse(requiresStandbyRestart(base, base.copy(themeMode = ThemeMode.LIGHT)))
        assertFalse(requiresStandbyRestart(base, base.copy(themeMode = ThemeMode.DARK)))
        assertFalse(requiresStandbyRestart(base, base.copy(dynamicColorEnabled = true)))
        assertFalse(requiresStandbyRestart(base, base.copy(ttsEnabled = false)))
        assertFalse(requiresStandbyRestart(base, base.copy(notionTodoTarget = "https://notion.so/abc")))

        assertTrue(requiresStandbyRestart(base, base.copy(listeningMode = ListeningMode.ALWAYS_ON)))
        assertTrue(requiresStandbyRestart(base, base.copy(wakePhrases = listOf("嘿助手"))))
        assertTrue(requiresStandbyRestart(base, base.copy(zeroInterruptAudioMode = false)))
        assertTrue(requiresStandbyRestart(base, base.copy(autoYieldDuringMediaPlayback = false)))
        assertTrue(requiresStandbyRestart(base, base.copy(vadSensitivityRms = 1400)))
        assertTrue(requiresStandbyRestart(base, base.copy(geminiModel = "gemini-3.5-transcribe")))
    }

    @Test
    fun lightThemeSemanticAndCorePairsMeetWcagAaContrast() {
        val surface = GoogleMaterial3LightColors.surface
        val container = GoogleMaterial3LightColors.surfaceContainer
        val brand = LightVoiceShortcutsBrandColors

        assertWcagAa("light onSurface/surface", GoogleMaterial3LightColors.onSurface, surface)
        assertWcagAa("light onSurfaceVariant/container", GoogleMaterial3LightColors.onSurfaceVariant, container)
        assertWcagAa("light primary/surface", GoogleMaterial3LightColors.primary, surface)
        assertWcagAa("light onPrimary/primary", GoogleMaterial3LightColors.onPrimary, GoogleMaterial3LightColors.primary)
        assertWcagAa("light statusBlue/surface", brand.statusBlue, surface)
        assertWcagAa("light statusGreen/surface", brand.statusGreen, surface)
        assertWcagAa("light statusGreen/greenContainer", brand.statusGreen, brand.greenContainer)
        assertWcagAa("light onGreenContainer/greenContainer", brand.onGreenContainer, brand.greenContainer)
        assertWcagAa("light statusYellow/surface", brand.statusYellow, surface)
        assertWcagAa("light onYellowContainer/yellowContainer", brand.onYellowContainer, brand.yellowContainer)
        assertWcagAa("light statusRed/surface", brand.statusRed, surface)
        assertWcagAa("light onRedContainer/redContainer", brand.onRedContainer, brand.redContainer)
        assertWcagAa("light onGoldPrimary/goldPrimary", brand.onGoldPrimary, brand.goldPrimary)
        assertWcagAa("light goldAccent/surface", brand.goldAccent, surface)
        assertWcagAa("light onGoldContainer/goldContainer", brand.onGoldContainer, brand.goldContainer)
    }

    @Test
    fun darkThemeSemanticAndCorePairsMeetWcagAaContrast() {
        val surface = GoogleMaterial3DarkColors.surface
        val container = GoogleMaterial3DarkColors.surfaceContainer
        val brand = DarkVoiceShortcutsBrandColors

        assertWcagAa("dark onSurface/surface", GoogleMaterial3DarkColors.onSurface, surface)
        assertWcagAa("dark onSurfaceVariant/container", GoogleMaterial3DarkColors.onSurfaceVariant, container)
        assertWcagAa("dark primary/surface", GoogleMaterial3DarkColors.primary, surface)
        assertWcagAa("dark onPrimary/primary", GoogleMaterial3DarkColors.onPrimary, GoogleMaterial3DarkColors.primary)
        assertWcagAa("dark statusBlue/surface", brand.statusBlue, surface)
        assertWcagAa("dark statusGreen/surface", brand.statusGreen, surface)
        assertWcagAa("dark onGreenContainer/greenContainer", brand.onGreenContainer, brand.greenContainer)
        assertWcagAa("dark statusYellow/surface", brand.statusYellow, surface)
        assertWcagAa("dark onYellowContainer/yellowContainer", brand.onYellowContainer, brand.yellowContainer)
        assertWcagAa("dark statusRed/surface", brand.statusRed, surface)
        assertWcagAa("dark onRedContainer/redContainer", brand.onRedContainer, brand.redContainer)
        assertWcagAa("dark onGoldPrimary/goldPrimary", brand.onGoldPrimary, brand.goldPrimary)
        assertWcagAa("dark goldAccent/surface", brand.goldAccent, surface)
        assertWcagAa("dark onGoldContainer/goldContainer", brand.onGoldContainer, brand.goldContainer)
    }

    private fun assertWcagAa(label: String, foreground: Color, background: Color) {
        val ratio = contrastRatio(foreground, background)
        assertTrue(
            "Expected WCAG AA (>= 4.5:1) for $label, but was ${"%.2f".format(ratio)}:1",
            ratio >= 4.5
        )
    }

    private fun contrastRatio(c1: Color, c2: Color): Double {
        val l1 = relativeLuminance(c1)
        val l2 = relativeLuminance(c2)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    private fun relativeLuminance(color: Color): Double {
        fun linearize(channel: Float): Double {
            val c = channel.toDouble()
            return if (c <= 0.03928) c / 12.92 else ((c + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.red) +
            0.7152 * linearize(color.green) +
            0.0722 * linearize(color.blue)
    }
}
