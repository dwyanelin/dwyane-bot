package com.dwyanelin.voiceshortcuts.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/**
 * Official Google 4-color core brand tokens for the Sonic Spark mark.
 */
object GoogleBrandColors {
    val Blue = Color(0xFF4285F4)
    val Red = Color(0xFFEA4335)
    val Yellow = Color(0xFFFBBC04)
    val Green = Color(0xFF34A853)
}

/**
 * Adaptive semantic status and warm-gold cockpit palette with verified WCAG AA+ contrast
 * in both Dark and Light Material 3 themes.
 */
@Immutable
data class VoiceShortcutsBrandColors(
    val statusBlue: Color,
    val statusBlueBright: Color,
    val statusGreen: Color,
    val greenContainer: Color,
    val onGreenContainer: Color,
    val statusYellow: Color,
    val yellowContainer: Color,
    val onYellowContainer: Color,
    val statusRed: Color,
    val redContainer: Color,
    val onRedContainer: Color,
    val goldPrimary: Color,
    val onGoldPrimary: Color,
    val goldAccent: Color,
    val goldContainer: Color,
    val onGoldContainer: Color,
    val goldBorder: Color
)

val DarkVoiceShortcutsBrandColors = VoiceShortcutsBrandColors(
    statusBlue = Color(0xFF8AB4F8),
    statusBlueBright = Color(0xFFA8C7FA),
    statusGreen = Color(0xFF81C995),
    greenContainer = Color(0xFF0F2E1B),
    onGreenContainer = Color(0xFFC4EED0),
    statusYellow = Color(0xFFFDD663),
    yellowContainer = Color(0xFF3A2F0B),
    onYellowContainer = Color(0xFFFFEFC3),
    statusRed = Color(0xFFF28B82),
    redContainer = Color(0xFF3C1917),
    onRedContainer = Color(0xFFF9DEDC),
    goldPrimary = Color(0xFFF3C355),
    onGoldPrimary = Color(0xFF281900),
    goldAccent = Color(0xFFF6CE72),
    goldContainer = Color(0xFF332710),
    onGoldContainer = Color(0xFFFFE7B0),
    goldBorder = Color(0xFFD9A33A)
)

val LightVoiceShortcutsBrandColors = VoiceShortcutsBrandColors(
    statusBlue = Color(0xFF0B57D0),
    statusBlueBright = Color(0xFF1A73E8),
    statusGreen = Color(0xFF146C2E),
    greenContainer = Color(0xFFE6F4EA),
    onGreenContainer = Color(0xFF0D3B1E),
    statusYellow = Color(0xFF9A5B00),
    yellowContainer = Color(0xFFFEF7E0),
    onYellowContainer = Color(0xFF5C3800),
    statusRed = Color(0xFFB3261E),
    redContainer = Color(0xFFFCE8E6),
    onRedContainer = Color(0xFF601410),
    goldPrimary = Color(0xFFE8B339),
    onGoldPrimary = Color(0xFF281900),
    goldAccent = Color(0xFF8C5D00),
    goldContainer = Color(0xFFFEF3D6),
    onGoldContainer = Color(0xFF4A2E00),
    goldBorder = Color(0xFFC48A18)
)

val LocalVoiceShortcutsBrandColors = staticCompositionLocalOf { DarkVoiceShortcutsBrandColors }

val LocalIsDarkTheme = staticCompositionLocalOf { true }
