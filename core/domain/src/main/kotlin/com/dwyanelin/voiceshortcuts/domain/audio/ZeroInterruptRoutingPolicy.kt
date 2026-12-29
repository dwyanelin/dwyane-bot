package com.dwyanelin.voiceshortcuts.domain.audio

/**
 * High-level classification of where system media audio (`USAGE_MEDIA` / `STREAM_MUSIC`)
 * is currently routed.
 */
enum class MediaOutputRoute {
    /** Built-in phone speaker or earpiece where media audio physically loops back into the phone mic. */
    BUILT_IN_SPEAKER,

    /** External/isolated audio output (Bluetooth earbuds/headset/car, wired/USB headset, AUX/HDMI). */
    ISOLATED_EXTERNAL,

    /** Output route cannot be determined; treated conservatively as speaker-loopback risk when media plays. */
    UNKNOWN
}

/**
 * Desired capture behavior for the Zero-Interrupt Cockpit Engine (`AudioRecord` + Gemini).
 */
enum class ZeroInterruptCaptureAction {
    /** Keep continuous low-level AudioRecord standby active without pausing background media. */
    LISTEN_CONTINUOUSLY,

    /** Keep engine alive but mute/discard frames while Voice Shortcuts' own TTS reply is speaking. */
    PAUSE_FOR_OWN_TTS,

    /** Stop AudioRecord and yield while external media plays through the phone's built-in speaker. */
    YIELD_FOR_SPEAKER_MEDIA
}

data class ZeroInterruptRoutingDecision(
    val action: ZeroInterruptCaptureAction,
    val outputRoute: MediaOutputRoute,
    val isMediaPlaying: Boolean
)

/**
 * Pure domain decision engine for context-aware Zero-Interrupt audio routing.
 *
 * Android platform AcousticEchoCanceler (AEC) only cancels telephony/VoIP streams
 * (`STREAM_VOICE_CALL`), not `STREAM_MUSIC`. Therefore:
 * - When media plays on isolated external outputs (Bluetooth earbuds, wired/USB headsets, car BT),
 *   zero-interrupt continuous capture remains active.
 * - When media plays through the phone's built-in speaker, capture automatically yields to
 *   prevent acoustic loopback false triggers and unnecessary Gemini API quota burn.
 */
object ZeroInterruptRoutingPolicy {

    fun evaluate(isMediaPlaying: Boolean, outputRoute: MediaOutputRoute, isOwnTtsSpeaking: Boolean): ZeroInterruptRoutingDecision {
        val action = when {
            isOwnTtsSpeaking -> ZeroInterruptCaptureAction.PAUSE_FOR_OWN_TTS
            !isMediaPlaying -> ZeroInterruptCaptureAction.LISTEN_CONTINUOUSLY
            outputRoute == MediaOutputRoute.ISOLATED_EXTERNAL ->
                ZeroInterruptCaptureAction.LISTEN_CONTINUOUSLY
            else -> ZeroInterruptCaptureAction.YIELD_FOR_SPEAKER_MEDIA
        }
        return ZeroInterruptRoutingDecision(
            action = action,
            outputRoute = outputRoute,
            isMediaPlaying = isMediaPlaying
        )
    }

    /**
     * Classifies the active media output route from Android `AudioDeviceInfo.type` integer codes.
     *
     * @param resolvedActiveTypes Active media route device types from API 33+
     *   `AudioManager.getAudioDevicesForAttributes(USAGE_MEDIA)`, or `null` on older API levels.
     * @param allConnectedOutputTypes All connected output device types from
     *   `AudioManager.getDevices(GET_DEVICES_OUTPUTS)` used as fallback on API 28–32.
     */
    fun classifyOutputDeviceTypes(
        resolvedActiveTypes: List<Int>?,
        allConnectedOutputTypes: List<Int>,
        builtInSpeakerTypes: Set<Int>,
        isolatedExternalTypes: Set<Int>
    ): MediaOutputRoute {
        if (resolvedActiveTypes != null) {
            return when {
                resolvedActiveTypes.isEmpty() -> MediaOutputRoute.UNKNOWN
                resolvedActiveTypes.any { it in builtInSpeakerTypes } ->
                    MediaOutputRoute.BUILT_IN_SPEAKER
                resolvedActiveTypes.any { it in isolatedExternalTypes } ->
                    MediaOutputRoute.ISOLATED_EXTERNAL
                else -> MediaOutputRoute.UNKNOWN
            }
        }

        return when {
            allConnectedOutputTypes.any { it in isolatedExternalTypes } ->
                MediaOutputRoute.ISOLATED_EXTERNAL
            allConnectedOutputTypes.any { it in builtInSpeakerTypes } ->
                MediaOutputRoute.BUILT_IN_SPEAKER
            else -> MediaOutputRoute.UNKNOWN
        }
    }
}
