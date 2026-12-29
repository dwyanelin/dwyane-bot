package com.dwyanelin.voiceshortcuts.domain.nlu

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ChineseNumberParserTest {

    @Test
    fun `parses chinese and arabic integers accurately`() {
        assertEquals(5, ChineseNumberParser.parseChineseOrArabicInt("五"))
        assertEquals(10, ChineseNumberParser.parseChineseOrArabicInt("十"))
        assertEquals(15, ChineseNumberParser.parseChineseOrArabicInt("十五"))
        assertEquals(35, ChineseNumberParser.parseChineseOrArabicInt("三十五"))
        assertEquals(42, ChineseNumberParser.parseChineseOrArabicInt("42"))
    }

    @Test
    fun `extracts spoken mandarin durations into seconds`() {
        assertEquals(600, ChineseNumberParser.extractDurationSeconds("幫我設十分鐘計時器"))
        assertEquals(1800, ChineseNumberParser.extractDurationSeconds("倒數半小時"))
        assertEquals(5400, ChineseNumberParser.extractDurationSeconds("設定一個半小時"))
        assertEquals(330, ChineseNumberParser.extractDurationSeconds("計時五分三十秒"))
        assertNull(ChineseNumberParser.extractDurationSeconds("打開地圖"))
    }

    @Test
    fun `extracts spoken mandarin clock times in 24h format`() {
        val morning = ChineseNumberParser.extractClockTime("設明天早上七點半的鬧鐘")
        assertNotNull(morning)
        assertEquals(7, morning?.hour24)
        assertEquals(30, morning?.minute)

        val afternoon = ChineseNumberParser.extractClockTime("下午三點十五分叫我")
        assertNotNull(afternoon)
        assertEquals(15, afternoon?.hour24)
        assertEquals(15, afternoon?.minute)

        val digital = ChineseNumberParser.extractClockTime("晚上 09:05 鬧鐘")
        assertNotNull(digital)
        assertEquals(21, digital?.hour24)
        assertEquals(5, digital?.minute)
    }
}
