package com.dwyanelin.dwyanebot.domain.nlu

object ChineseNumberParser {

    private val digitMap = mapOf(
        '零' to 0,
        '〇' to 0,
        '一' to 1,
        '二' to 2,
        '兩' to 2,
        '三' to 3,
        '四' to 4,
        '五' to 5,
        '六' to 6,
        '七' to 7,
        '八' to 8,
        '九' to 9
    )

    fun parseChineseOrArabicInt(raw: String): Int? {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return null
        cleaned.toIntOrNull()?.let { return it }

        var result = 0
        var temp = 0
        var hasToken = false

        for (ch in cleaned) {
            when {
                digitMap.containsKey(ch) -> {
                    temp = digitMap.getValue(ch)
                    hasToken = true
                }
                ch == '十' -> {
                    result += (if (temp == 0) 1 else temp) * 10
                    temp = 0
                    hasToken = true
                }
                ch == '百' -> {
                    result += (if (temp == 0) 1 else temp) * 100
                    temp = 0
                    hasToken = true
                }
            }
        }
        result += temp
        return if (hasToken) result else null
    }

    fun extractDurationSeconds(text: String): Int? {
        val hourRegex = Regex(
            """([0-9零〇一二兩三四五六七八九十]+)\s*(?:個)?\s*(半)?\s*(?:小時|鐘頭)"""
        )
        val minRegex = Regex("""([0-9零〇一二兩三四五六七八九十]+)\s*分(?:鐘)?""")
        val secRegex = Regex("""([0-9零〇一二兩三四五六七八九十]+)\s*秒(?:鐘)?""")

        val hourMatch = hourRegex.find(text)
        if (hourMatch == null && (text.contains("半小時") || text.contains("半個小時"))) {
            return 1800
        }

        val hours = hourMatch?.groupValues?.get(1)?.let(::parseChineseOrArabicInt) ?: 0
        val hasHalfHour = hourMatch?.groupValues?.get(2) == "半"
        val minutes = minRegex.find(text)?.groupValues?.get(1)?.let(::parseChineseOrArabicInt) ?: 0
        val seconds = secRegex.find(text)?.groupValues?.get(1)?.let(::parseChineseOrArabicInt) ?: 0

        var total = hours * 3600 + minutes * 60 + seconds
        if (hasHalfHour && minutes == 0) {
            total += 1800
        }
        return if (total > 0) total else null
    }

    data class ClockTime(val hour24: Int, val minute: Int)

    fun extractClockTime(text: String): ClockTime? {
        val isPm = text.contains("下午") || text.contains("晚上") || text.contains("傍晚")
        val isAm = text.contains("早上") || text.contains("上午") || text.contains("凌晨")

        val colonMatch = Regex("""(\d{1,2})\s*[:：]\s*(\d{1,2})""").find(text)
        if (colonMatch != null) {
            val rawHour = colonMatch.groupValues[1].toIntOrNull() ?: return null
            val min = colonMatch.groupValues[2].toIntOrNull() ?: 0
            return normalizeClock(rawHour, min, isPm, isAm)
        }

        val spokenMatch = Regex(
            """([0-9零〇一二兩三四五六七八九十]+)\s*點(?:\s*(半|([0-9零〇一二兩三四五六七八九十]+)\s*分?))?"""
        ).find(text) ?: return null

        val rawHour = parseChineseOrArabicInt(spokenMatch.groupValues[1]) ?: return null
        val minPart = spokenMatch.groupValues[2]
        val minDigits = spokenMatch.groupValues[3]
        val minute = when {
            minPart == "半" -> 30
            minDigits.isNotBlank() -> parseChineseOrArabicInt(minDigits) ?: 0
            else -> 0
        }
        return normalizeClock(rawHour, minute, isPm, isAm)
    }

    private fun normalizeClock(
        rawHour: Int,
        minute: Int,
        isPm: Boolean,
        isAm: Boolean
    ): ClockTime? {
        if (minute !in 0..59 || rawHour !in 0..24) return null
        val adjustedHour = when {
            isPm && rawHour in 1..11 -> rawHour + 12
            isAm && rawHour == 12 -> 0
            rawHour == 24 -> 0
            else -> rawHour
        }
        return if (adjustedHour in 0..23) ClockTime(adjustedHour, minute) else null
    }
}
