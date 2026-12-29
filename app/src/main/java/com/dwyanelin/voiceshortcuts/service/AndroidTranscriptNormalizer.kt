package com.dwyanelin.voiceshortcuts.service

import android.icu.text.Transliterator
import android.os.Build
import com.dwyanelin.voiceshortcuts.domain.nlu.TranscriptNormalizer

/**
 * Android runtime adapter for [TranscriptNormalizer].
 *
 * On Android 10+ (API 29+), uses Android's zero-overhead built-in ICU `Hans-Hant`
 * [Transliterator] (thread-safe and stateless) so every Simplified Chinese character from
 * either local `Google SpeechRecognizer` or Gemini audio transcription is converted into
 * Traditional Chinese before entering wake-word detection, NLU, history, Notion, or message drafts.
 * Falls back gracefully to [TranscriptNormalizer]'s pure-JVM map on API 28 or OEM ROMs lacking the ID.
 */
object AndroidTranscriptNormalizer {

    private const val ICU_HANS_TO_HANT_ID = "Hans-Hant"

    private val icuConverter: ((String) -> String)? by lazy {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            null
        } else {
            runCatching {
                val transliterator = Transliterator.getInstance(ICU_HANS_TO_HANT_ID)
                val converter: (String) -> String = { input -> transliterator.transliterate(input) }
                converter
            }.getOrNull()
        }
    }

    fun normalize(raw: String): String = TranscriptNormalizer.normalize(
        raw = raw,
        scriptConverter = icuConverter
    )
}
