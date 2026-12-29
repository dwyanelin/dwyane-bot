package com.dwyanelin.voiceshortcuts.domain.nlu

import com.dwyanelin.voiceshortcuts.domain.automation.AppWorkflowRecipes
import com.dwyanelin.voiceshortcuts.domain.model.AppSettings
import com.dwyanelin.voiceshortcuts.domain.model.CommandActionType
import com.dwyanelin.voiceshortcuts.domain.model.InstalledAppInfo
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Pure-JVM parser, speed math helper, and target-app resolver for voice playback speed control
 * across the YouTube / RVX Video and YouTube Music / RVX Music families.
 */
object PlaybackSpeedIntentParser {

    const val SPEC_FASTER = "faster"
    const val SPEC_SLOWER = "slower"
    const val SPEC_SET_PREFIX = "set:"
    const val MIN_SPEED = 0.25
    const val MAX_SPEED = 4.0
    const val DEFAULT_STEP = 0.25
    const val FALLBACK_FASTER_SPEED = 1.25
    const val FALLBACK_SLOWER_SPEED = 0.75
    private const val SPEED_EPSILON = 0.015

    private val normalSpeedPatterns = listOf(
        "正常速度", "正常倍速", "恢復原速", "回復原速", "恢復正常速度", "回復正常速度",
        "恢復正常倍速", "回復正常倍速", "原速播放", "調回原速", "調回正常速度",
        "原本的速度", "原本速度", "一倍速", "1倍速", "1.0倍速", "1.0倍", "1x", "1.0x"
    )

    private val fasterPatterns = listOf(
        "播快一點", "播快點", "播放快一點", "播放快點", "播放加速", "加速播放",
        "影片加速", "音樂加速", "影片快一點", "影片快點", "音樂快一點", "音樂快點",
        "影片調快", "音樂調快", "調快一點", "調快點", "調快播放", "調快速度",
        "調快倍速", "倍速加快", "加快倍速", "加快播放速度", "播放速度加快", "加快播放"
    )

    private val slowerPatterns = listOf(
        "播慢一點", "播慢點", "播放慢一點", "播放慢點", "播放減速", "減速播放",
        "播放降速", "降速播放", "影片減速", "影片降速", "音樂減速", "音樂降速",
        "影片慢一點", "影片慢點", "音樂慢一點", "音樂慢點", "影片調慢", "音樂調慢",
        "調慢一點", "調慢點", "調慢播放", "調慢速度", "調慢倍速",
        "倍速減慢", "放慢倍速", "放慢播放速度", "播放速度放慢", "放慢播放", "放慢速度"
    )

    private val nonSpeedMultiplyNouns = listOf(
        "份量", "點數", "蝦幣", "券", "價錢", "價格", "金額", "薪水", "人數", "音量"
    )

    private val explicitSpeedRegex = Regex(
        """(零點[一二兩三四五六七八九0-9]+|[一二兩三四]點[零一二兩三四五六七八九0-9]+|[0-9]+(?:\.[0-9]+)?|[一二兩三四半])\s*(?:倍速|倍半|倍|x|×)""",
        RegexOption.IGNORE_CASE
    )

    private val speedPrefixValueRegex = Regex(
        """(?:播放速度|倍速|速度)\s*(?:調成|調到|改為|改成|切到|切換到|設為|設成|定為|為|到|是)?\s*""" +
            """(零點[一二兩三四五六七八九0-9]+|[一二兩三四]點[零一二兩三四五六七八九0-9]+|[0-9]+(?:\.[0-9]+)?|[一二兩三四半])""",
        RegexOption.IGNORE_CASE
    )

    private val nodeSpeedRegex = Regex("""([0-9]+(?:\.[0-9]+)?)\s*(?:x|×|倍速|倍)?""", RegexOption.IGNORE_CASE)

    fun parse(raw: String, text: String, installedApps: List<InstalledAppInfo>, settings: AppSettings, engine: String): ParsedCommand? {
        val compact = text.trim()
        val lower = compact.lowercase()
        val noSpaceLower = lower.replace(" ", "")

        val explicitTarget = resolveExplicitTarget(compact, installedApps, settings)

        if (normalSpeedPatterns.any { noSpaceLower.contains(it) }) {
            return buildSpeedCommand(
                raw = raw,
                cleaned = compact,
                speedSpec = "${SPEC_SET_PREFIX}1",
                spokenReply = targetPrefix(explicitTarget) + "正在調整播放速度為正常（1x）",
                explicitTarget = explicitTarget,
                engine = engine
            )
        }

        val absoluteSpeed = extractAbsoluteSpeed(compact)
        if (absoluteSpeed != null) {
            val formatted = formatSpeedLabel(absoluteSpeed)
            val replyLabel = if (abs(absoluteSpeed - 1.0) < SPEED_EPSILON) "正常（1x）" else formatted
            val normalizedNum = formatted.removeSuffix("x")
            return buildSpeedCommand(
                raw = raw,
                cleaned = compact,
                speedSpec = "$SPEC_SET_PREFIX$normalizedNum",
                spokenReply = targetPrefix(explicitTarget) + "正在將播放速度調整為 $replyLabel",
                explicitTarget = explicitTarget,
                engine = engine
            )
        }

        if (fasterPatterns.any { noSpaceLower.contains(it) }) {
            return buildSpeedCommand(
                raw = raw,
                cleaned = compact,
                speedSpec = SPEC_FASTER,
                spokenReply = targetPrefix(explicitTarget) + "正在將播放速度加快一階",
                explicitTarget = explicitTarget,
                engine = engine
            )
        }

        if (slowerPatterns.any { noSpaceLower.contains(it) }) {
            return buildSpeedCommand(
                raw = raw,
                cleaned = compact,
                speedSpec = SPEC_SLOWER,
                spokenReply = targetPrefix(explicitTarget) + "正在將播放速度放慢一階",
                explicitTarget = explicitTarget,
                engine = engine
            )
        }

        return null
    }

    fun parseSpeedValue(rawNumber: String): Double? {
        val normalized = rawNumber.trim().lowercase()
        if (normalized.isEmpty()) return null
        if (normalized == "半") return 0.5

        normalized.toDoubleOrNull()?.let { return it }

        if (normalized.contains("點")) {
            val parts = normalized.split("點", limit = 2)
            val integerPart = parseSingleChineseDigit(parts[0]) ?: return null
            val fracDigits = parts[1].map { ch ->
                parseSingleChineseDigit(ch.toString()) ?: return null
            }
            if (fracDigits.isEmpty()) return null
            val fracStr = fracDigits.joinToString("")
            return "$integerPart.$fracStr".toDoubleOrNull()
        }

        return parseSingleChineseDigit(normalized)?.toDouble()
    }

    fun formatSpeedLabel(speed: Double): String {
        val rounded = (speed * 100.0).roundToInt() / 100.0
        val asInt = rounded.toInt()
        if (abs(rounded - asInt) < 0.001) return "${asInt}x"
        val oneDecimal = (rounded * 10.0).roundToInt() / 10.0
        if (abs(rounded - oneDecimal) < 0.001) return "${oneDecimal}x"
        return "${rounded}x"
    }

    fun computeNextRelativeSpeed(currentSpeed: Double?, faster: Boolean): Double {
        if (currentSpeed == null) {
            return if (faster) FALLBACK_FASTER_SPEED else FALLBACK_SLOWER_SPEED
        }
        val delta = if (faster) DEFAULT_STEP else -DEFAULT_STEP
        val rawNext = (currentSpeed + delta).coerceIn(MIN_SPEED, MAX_SPEED)
        return (rawNext * 20.0).roundToInt() / 20.0
    }

    /**
     * Picks the best target speed from the concrete options currently displayed in the player's
     * speed dialog (e.g. RVX Music's `[0.25, 0.5, 0.75, 1.0, 1.2, 1.5, 1.75, 2.0]` or YouTube's
     * `[0.25, ..., 1.0, 1.25, ...]`), so relative commands ("快一點"/"慢一點") step cleanly
     * without assuming a fixed `+/-0.25` grid.
     */
    fun pickTargetSpeedFromOptions(
        speedSpec: String,
        availableSpeeds: List<Double>,
        currentSpeed: Double?,
        allowNearestFallback: Boolean = false
    ): Double? {
        val sorted = availableSpeeds.distinct().sorted()
        if (sorted.isEmpty()) return null
        val base = currentSpeed ?: 1.0

        return when {
            speedSpec == SPEC_FASTER ->
                sorted.firstOrNull { it > base + SPEED_EPSILON } ?: sorted.last()
            speedSpec == SPEC_SLOWER ->
                sorted.lastOrNull { it < base - SPEED_EPSILON } ?: sorted.first()
            speedSpec.startsWith(SPEC_SET_PREFIX) -> {
                val target = speedSpec.removePrefix(SPEC_SET_PREFIX).toDoubleOrNull() ?: return null
                sorted.firstOrNull { abs(it - target) < SPEED_EPSILON }
                    ?: if (allowNearestFallback) {
                        sorted.minByOrNull { abs(it - target) }
                            ?.takeIf { abs(it - target) <= 0.15 }
                    } else {
                        null
                    }
            }
            else -> null
        }
    }

    fun extractSpeedFromNodeText(text: String): Double? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (isNormalSpeedLabel(trimmed.lowercase())) return 1.0
        val match = nodeSpeedRegex.find(trimmed) ?: return null
        val value = match.groupValues[1].toDoubleOrNull() ?: return null
        return value.takeIf { it in MIN_SPEED..MAX_SPEED }
    }

    fun matchesTargetSpeedLabel(nodeText: String, targetSpeed: Double): Boolean {
        val trimmed = nodeText.trim()
        if (trimmed.isEmpty()) return false
        val lower = trimmed.lowercase()

        if (abs(targetSpeed - 1.0) < SPEED_EPSILON && isExactNormalOptionLabel(lower)) {
            return true
        }

        val matches = nodeSpeedRegex.findAll(trimmed).toList()
        if (matches.size != 1) return false
        val token = matches.first().value.trim()
        val parsed = matches.first().groupValues[1].toDoubleOrNull() ?: return false
        val hasSpeedSuffix = token.contains("x", ignoreCase = true) ||
            token.contains("×") ||
            token.contains("倍")
        val isPureNumericChip = trimmed == token
        if (!hasSpeedSuffix && !isPureNumericChip) return false
        return abs(parsed - targetSpeed) < SPEED_EPSILON
    }

    private fun isNormalSpeedLabel(lower: String): Boolean = lower == "正常" ||
        lower == "標準" ||
        lower == "原速" ||
        lower == "normal" ||
        lower.contains("正常（1") ||
        lower.contains("正常 (1")

    private fun isExactNormalOptionLabel(lower: String): Boolean =
        lower in setOf("正常", "標準", "原速", "預設", "normal", "正常（預設）", "normal (default)")

    /**
     * Resolves which YouTube/RVX app to control using Foreground-First + Smart Background Wakeup:
     * 1. Explicit app/media category spoken by the user.
     * 2. Currently visible foreground app if it belongs to YouTube Video or YouTube Music family.
     * 3. Most recently active/launched YouTube/RVX media app.
     * 4. Installed / configured preferred Video or Music app.
     */
    fun resolveTargetMediaPackage(
        explicitPackage: String?,
        foregroundPackage: String?,
        lastActiveMediaPackage: String?,
        installedApps: List<InstalledAppInfo>,
        settings: AppSettings
    ): String {
        if (!explicitPackage.isNullOrBlank()) return explicitPackage
        if (!foregroundPackage.isNullOrBlank() && isSupportedSpeedPackage(foregroundPackage)) {
            return foregroundPackage
        }
        if (!lastActiveMediaPackage.isNullOrBlank() && isSupportedSpeedPackage(lastActiveMediaPackage)) {
            return lastActiveMediaPackage
        }
        if (settings.defaultVideoPackage.isNotBlank() && isSupportedSpeedPackage(settings.defaultVideoPackage)) {
            return settings.defaultVideoPackage
        }
        if (settings.defaultMusicPackage.isNotBlank() && isSupportedSpeedPackage(settings.defaultMusicPackage)) {
            return settings.defaultMusicPackage
        }
        val installedSet = installedApps.map { it.packageName }.toSet()
        val priorityCandidates = listOf(
            AppWorkflowRecipes.PKG_RVX_VIDEO,
            AppWorkflowRecipes.PKG_RVX_MUSIC,
            AppWorkflowRecipes.PKG_REVANCED_VIDEO,
            AppWorkflowRecipes.PKG_REVANCED_MUSIC,
            AppWorkflowRecipes.PKG_STOCK_YT_VIDEO,
            AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
        )
        return priorityCandidates.firstOrNull { it in installedSet } ?: AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
    }

    fun isSupportedSpeedPackage(packageName: String): Boolean = AppWorkflowRecipes.isYouTubeVideoFamily(packageName) ||
        AppWorkflowRecipes.isYouTubeMusicFamily(packageName)

    private fun extractAbsoluteSpeed(text: String): Double? {
        if (nonSpeedMultiplyNouns.any { text.contains(it) }) return null

        val match = explicitSpeedRegex.find(text)
        if (match != null) {
            val fullToken = match.value
            val rawNum = match.groupValues[1]
            val parsed = parseSpeedValue(rawNum) ?: return null
            val adjusted = if (fullToken.endsWith("倍半")) parsed + 0.5 else parsed
            return adjusted.takeIf { it in MIN_SPEED..MAX_SPEED }
        }

        val prefixMatch = speedPrefixValueRegex.find(text)
        if (prefixMatch != null) {
            val parsed = parseSpeedValue(prefixMatch.groupValues[1]) ?: return null
            return parsed.takeIf { it in MIN_SPEED..MAX_SPEED }
        }
        return null
    }

    private fun resolveExplicitTarget(text: String, installedApps: List<InstalledAppInfo>, settings: AppSettings): Pair<String, String>? {
        val lower = text.lowercase()
        val installedSet = installedApps.map { it.packageName }.toSet()
        return when {
            lower.contains("rvx music") || lower.contains("rvxmusic") || lower.contains("rvx音樂") ||
                lower.contains("revanced music") || lower.contains("revanced音樂") -> {
                val pkg = listOf(AppWorkflowRecipes.PKG_RVX_MUSIC, AppWorkflowRecipes.PKG_REVANCED_MUSIC)
                    .firstOrNull { it in installedSet } ?: AppWorkflowRecipes.PKG_RVX_MUSIC
                "RVX Music" to pkg
            }
            lower.contains("youtube music") || lower.contains("yt music") ||
                lower.contains("youtube音樂") || lower.contains("yt音樂") -> {
                val pkg = settings.defaultMusicPackage
                    .takeIf { it.isNotBlank() && AppWorkflowRecipes.isYouTubeMusicFamily(it) }
                    ?: listOf(
                        AppWorkflowRecipes.PKG_RVX_MUSIC,
                        AppWorkflowRecipes.PKG_REVANCED_MUSIC,
                        AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
                    ).firstOrNull { it in installedSet }
                    ?: AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
                "YouTube Music" to pkg
            }
            lower.contains("rvx") || lower.contains("revanced") -> {
                val pkg = listOf(AppWorkflowRecipes.PKG_RVX_VIDEO, AppWorkflowRecipes.PKG_REVANCED_VIDEO)
                    .firstOrNull { it in installedSet } ?: AppWorkflowRecipes.PKG_RVX_VIDEO
                "RVX" to pkg
            }
            lower.contains("youtube") || lower.contains("yt") -> {
                val pkg = settings.defaultVideoPackage
                    .takeIf { it.isNotBlank() && AppWorkflowRecipes.isYouTubeVideoFamily(it) }
                    ?: listOf(
                        AppWorkflowRecipes.PKG_RVX_VIDEO,
                        AppWorkflowRecipes.PKG_REVANCED_VIDEO,
                        AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
                    ).firstOrNull { it in installedSet }
                    ?: AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
                "YouTube" to pkg
            }
            text.contains("音樂") || text.contains("歌曲") || text.contains("這首歌") -> {
                val pkg = settings.defaultMusicPackage
                    .takeIf { it.isNotBlank() && AppWorkflowRecipes.isYouTubeMusicFamily(it) }
                    ?: listOf(
                        AppWorkflowRecipes.PKG_RVX_MUSIC,
                        AppWorkflowRecipes.PKG_REVANCED_MUSIC,
                        AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
                    ).firstOrNull { it in installedSet }
                    ?: AppWorkflowRecipes.PKG_STOCK_YT_MUSIC
                "音樂" to pkg
            }
            text.contains("影片") || text.contains("視頻") -> {
                val pkg = settings.defaultVideoPackage
                    .takeIf { it.isNotBlank() && AppWorkflowRecipes.isYouTubeVideoFamily(it) }
                    ?: listOf(
                        AppWorkflowRecipes.PKG_RVX_VIDEO,
                        AppWorkflowRecipes.PKG_REVANCED_VIDEO,
                        AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
                    ).firstOrNull { it in installedSet }
                    ?: AppWorkflowRecipes.PKG_STOCK_YT_VIDEO
                "影片" to pkg
            }
            else -> null
        }
    }

    private fun buildSpeedCommand(
        raw: String,
        cleaned: String,
        speedSpec: String,
        spokenReply: String,
        explicitTarget: Pair<String, String>?,
        engine: String
    ): ParsedCommand = ParsedCommand(
        actionType = CommandActionType.MEDIA_PLAYBACK_SPEED,
        rawTranscript = raw,
        cleanedCommand = cleaned,
        targetAppName = explicitTarget?.first,
        targetPackage = explicitTarget?.second,
        query = speedSpec,
        spokenReply = spokenReply,
        confidence = 0.96,
        sourceEngine = engine
    )

    private fun targetPrefix(explicitTarget: Pair<String, String>?): String = explicitTarget?.first?.let { "$it：" }.orEmpty()

    private fun parseSingleChineseDigit(token: String): Int? = when (token) {
        "0", "零", "〇" -> 0
        "1", "一" -> 1
        "2", "二", "兩" -> 2
        "3", "三" -> 3
        "4", "四" -> 4
        "5", "五" -> 5
        "6", "六" -> 6
        "7", "七" -> 7
        "8", "八" -> 8
        "9", "九" -> 9
        else -> null
    }
}
