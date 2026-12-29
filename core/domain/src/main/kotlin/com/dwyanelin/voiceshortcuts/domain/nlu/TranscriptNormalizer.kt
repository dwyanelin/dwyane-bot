package com.dwyanelin.voiceshortcuts.domain.nlu

/**
 * Single-entry systemic transcript normalizer for voice and text commands.
 *
 * Pipeline:
 * 1. Trims whitespace and removes stray spaces inserted by ASR between CJK characters / digits.
 * 2. Applies an optional platform script converter (on Android 10+ API 29+, native ICU
 *    `Transliterator("Hans-Hant")` covering the full Simplified Chinese character set with 0 KB overhead).
 * 3. Applies a deterministic pure-JVM fallback character map (covering API 28 and pure-JVM tests).
 * 4. Applies lightweight Taiwan Traditional Chinese (`zh-TW`) orthographic fixes to correct
 *    known generic-ICU `Hans-Hant` quirks (`裏` -> `裡`, `臺北` -> `台北`, `泡面` -> `泡麵`, `週傑倫` -> `周杰倫`).
 */
object TranscriptNormalizer {

    private val cjkToCjkOrDigitSpace = Regex("""(?<=[\u4e00-\u9fff])\s+(?=[\u4e00-\u9fff\d])""")
    private val digitToCjkSpace = Regex("""(?<=\d)\s+(?=[\u4e00-\u9fff])""")

    // Deterministic pure-JVM fallback covering high-frequency Simplified command & daily characters
    // for Android 9 (API 28) devices, OEM ROMs without Hans-Hant ICU rules, and pure-JVM tests.
    private val fallbackCharMap: Map<Char, Char> = mapOf(
        '导' to '導', '开' to '開', '启' to '啟', '关' to '關', '闭' to '閉',
        '搜' to '搜', '寻' to '尋', '计' to '計', '时' to '時', '闹' to '鬧',
        '钟' to '鐘', '电' to '電', '话' to '話', '讯' to '訊', '简' to '簡',
        '虾' to '蝦', '音' to '音', '乐' to '樂', '视' to '視', '频' to '頻',
        '说' to '說', '传' to '傳', '发' to '發', '讲' to '講', '给' to '給',
        '进' to '進', '赖' to '賴', '并' to '並', '点' to '點', '分' to '分',
        '两' to '兩', '个' to '個', '设' to '設', '调' to '調', '节' to '節',
        '静' to '靜', '灯' to '燈', '热' to '熱', '飞' to '飛', '网' to '網',
        '络' to '絡', '蓝' to '藍', '记' to '記', '录' to '錄', '灵' to '靈',
        '待' to '待', '办' to '辦', '单' to '單', '买' to '買', '卖' to '賣',
        '销' to '銷', '价' to '價', '综' to '綜', '排' to '排', '声' to '聲',
        '听' to '聽', '观' to '觀', '语' to '語', '转' to '轉', '换' to '換',
        '复' to '復', '恢' to '恢', '减' to '減', '慢' to '慢', '这' to '這',
        '里' to '裡', '哪' to '哪', '么' to '麼', '什' to '什', '帮' to '幫',
        '请' to '請', '烦' to '煩', '现' to '現', '还' to '還', '让' to '讓',
        '对' to '對', '拨' to '撥', '号' to '號', '联' to '聯', '系' to '繫',
        '图' to '圖', '药' to '藥', '机' to '機', '车' to '車', '见' to '見',
        '经' to '經', '过' to '過', '来' to '來', '从' to '從', '东' to '東',
        '门' to '門', '问' to '問', '间' to '間', '无' to '無', '线' to '線',
        '耳' to '耳', '麦' to '麥', '当' to '當', '实' to '實', '体' to '體',
        '内' to '內', '容' to '容', '标' to '標', '题' to '題', '选' to '選',
        '项' to '項', '页' to '頁', '气' to '氣', '温' to '溫', '书' to '書',
        '读' to '讀', '写' to '寫', '画' to '畫', '应' to '應', '该' to '該',
        '会' to '會', '能' to '能', '长' to '長', '张' to '張', '场' to '場',
        '馆' to '館', '饭' to '飯', '饮' to '飲', '铁' to '鐵', '运' to '運',
        '动' to '動', '欢' to '歡', '乐' to '樂', '歌' to '歌', '曲' to '曲',
        '专' to '專', '辑' to '輯', '艺' to '藝', '杰' to '杰', '伦' to '倫',
        '周' to '周', '错' to '錯', '误' to '誤', '确' to '確', '认' to '認',
        '消' to '消', '息' to '息', '通' to '通', '知' to '知', '扰' to '擾',
        '亮' to '亮', '暗' to '暗', '屏' to '屏', '幕' to '幕', '锁' to '鎖',
        '定' to '定', '备' to '備', '忘' to '忘', '钟' to '鐘', '秒' to '秒',
        '后' to '後', '离' to '離', '达' to '達', '远' to '遠', '近' to '近',
        '边' to '邊', '区' to '區', '县' to '縣', '镇' to '鎮', '街' to '街',
        '号' to '號', '楼' to '樓', '层' to '層', '室' to '室', '院' to '院'
    )

    // Safe Taiwan Traditional Chinese (zh-TW) orthographic & ASR post-corrections.
    // Fixes known generic ICU Hans-Hant quirks (裏 -> 裡, 臺 -> 台 in common Taiwan words,
    // food 麵 homographs, and common Taiwanese artist/ASR misspellings).
    private val taiwanPostReplacements: List<Pair<String, String>> = listOf(
        "週傑倫" to "周杰倫",
        "周傑倫" to "周杰倫",
        "哪裏" to "哪裡",
        "這裏" to "這裡",
        "那裏" to "那裡",
        "裏面" to "裡面",
        "家裏" to "家裡",
        "車裏" to "車裡",
        "店裏" to "店裡",
        "手裏" to "手裡",
        "臺北" to "台北",
        "臺灣" to "台灣",
        "臺中" to "台中",
        "臺南" to "台南",
        "臺東" to "台東",
        "臺大" to "台大",
        "臺積電" to "台積電",
        "臺語" to "台語",
        "臺鐵" to "台鐵",
        "泡面" to "泡麵",
        "牛肉面" to "牛肉麵",
        "拉面" to "拉麵",
        "拌面" to "拌麵",
        "意面" to "意麵",
        "義大利面" to "義大利麵",
        "涼面" to "涼麵",
        "乾面" to "乾麵",
        "炒面" to "炒麵",
        "湯面" to "湯麵",
        "公裡" to "公里"
    )

    fun normalize(raw: String, scriptConverter: ((String) -> String)? = null): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""

        val spaced = trimmed
            .replace(cjkToCjkOrDigitSpace, "")
            .replace(digitToCjkSpace, "")

        val platformConverted = if (scriptConverter != null) {
            runCatching { scriptConverter(spaced) }.getOrDefault(spaced)
        } else {
            spaced
        }

        val fallbackConverted = applyFallbackCharMap(platformConverted)
        return applyTaiwanPostReplacements(fallbackConverted)
    }

    private fun applyFallbackCharMap(text: String): String {
        var changed = false
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val mapped = fallbackCharMap[ch]
            if (mapped != null && mapped != ch) {
                sb.append(mapped)
                changed = true
            } else {
                sb.append(ch)
            }
        }
        return if (changed) sb.toString() else text
    }

    private fun applyTaiwanPostReplacements(text: String): String {
        var result = text
        for ((from, to) in taiwanPostReplacements) {
            if (result.contains(from)) {
                result = result.replace(from, to)
            }
        }
        return result
    }
}
