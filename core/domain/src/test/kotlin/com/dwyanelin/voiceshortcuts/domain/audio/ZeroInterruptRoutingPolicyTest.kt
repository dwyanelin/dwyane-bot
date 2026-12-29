package com.dwyanelin.voiceshortcuts.domain.audio

import org.junit.Assert.assertEquals
import org.junit.Test

class ZeroInterruptRoutingPolicyTest {

    private val speakerTypes = setOf(1, 2, 24)
    private val externalTypes = setOf(3, 4, 7, 8, 22, 26)

    @Test
    fun `own TTS always pauses capture regardless of media state or output route`() {
        val whileSpeakerPlaying = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = true,
            outputRoute = MediaOutputRoute.BUILT_IN_SPEAKER,
            isOwnTtsSpeaking = true
        )
        val whileQuiet = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = false,
            outputRoute = MediaOutputRoute.ISOLATED_EXTERNAL,
            isOwnTtsSpeaking = true
        )

        assertEquals(ZeroInterruptCaptureAction.PAUSE_FOR_OWN_TTS, whileSpeakerPlaying.action)
        assertEquals(ZeroInterruptCaptureAction.PAUSE_FOR_OWN_TTS, whileQuiet.action)
    }

    @Test
    fun `idle environment listens continuously even when built-in speaker is default output`() {
        val decision = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = false,
            outputRoute = MediaOutputRoute.BUILT_IN_SPEAKER,
            isOwnTtsSpeaking = false
        )

        assertEquals(ZeroInterruptCaptureAction.LISTEN_CONTINUOUSLY, decision.action)
        assertEquals(MediaOutputRoute.BUILT_IN_SPEAKER, decision.outputRoute)
        assertEquals(false, decision.isMediaPlaying)
    }

    @Test
    fun `external headset or car bluetooth playback keeps zero-interrupt continuous capture active`() {
        val decision = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = true,
            outputRoute = MediaOutputRoute.ISOLATED_EXTERNAL,
            isOwnTtsSpeaking = false
        )

        assertEquals(ZeroInterruptCaptureAction.LISTEN_CONTINUOUSLY, decision.action)
        assertEquals(MediaOutputRoute.ISOLATED_EXTERNAL, decision.outputRoute)
        assertEquals(true, decision.isMediaPlaying)
    }

    @Test
    fun `built-in speaker playback yields automatically to prevent loopback and API quota burn`() {
        val decision = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = true,
            outputRoute = MediaOutputRoute.BUILT_IN_SPEAKER,
            isOwnTtsSpeaking = false
        )

        assertEquals(ZeroInterruptCaptureAction.YIELD_FOR_SPEAKER_MEDIA, decision.action)
    }

    @Test
    fun `unknown output route during media playback fails safe by yielding`() {
        val decision = ZeroInterruptRoutingPolicy.evaluate(
            isMediaPlaying = true,
            outputRoute = MediaOutputRoute.UNKNOWN,
            isOwnTtsSpeaking = false
        )

        assertEquals(ZeroInterruptCaptureAction.YIELD_FOR_SPEAKER_MEDIA, decision.action)
    }

    @Test
    fun `API 33 active route prefers conservative built-in speaker when speaker is in active list`() {
        val speakerOnly = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = listOf(2),
            allConnectedOutputTypes = listOf(2, 8),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )
        val mixedSpeakerAndBluetooth = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = listOf(2, 8),
            allConnectedOutputTypes = listOf(2, 8),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )

        assertEquals(MediaOutputRoute.BUILT_IN_SPEAKER, speakerOnly)
        assertEquals(MediaOutputRoute.BUILT_IN_SPEAKER, mixedSpeakerAndBluetooth)
    }

    @Test
    fun `API 33 active route identifies isolated external device when speaker is not active`() {
        val route = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = listOf(8),
            allConnectedOutputTypes = listOf(2, 8),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )

        assertEquals(MediaOutputRoute.ISOLATED_EXTERNAL, route)
    }

    @Test
    fun `API 33 active route returns UNKNOWN for empty or unrecognized device lists`() {
        val empty = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = emptyList(),
            allConnectedOutputTypes = listOf(2),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )
        val unrecognized = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = listOf(999),
            allConnectedOutputTypes = listOf(2),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )

        assertEquals(MediaOutputRoute.UNKNOWN, empty)
        assertEquals(MediaOutputRoute.UNKNOWN, unrecognized)
    }

    @Test
    fun `pre-API 33 fallback infers isolated external route when headset or bluetooth is connected`() {
        val withHeadset = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = null,
            allConnectedOutputTypes = listOf(2, 8),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )
        val speakerOnly = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = null,
            allConnectedOutputTypes = listOf(2),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )
        val unknown = ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = null,
            allConnectedOutputTypes = listOf(999),
            builtInSpeakerTypes = speakerTypes,
            isolatedExternalTypes = externalTypes
        )

        assertEquals(MediaOutputRoute.ISOLATED_EXTERNAL, withHeadset)
        assertEquals(MediaOutputRoute.BUILT_IN_SPEAKER, speakerOnly)
        assertEquals(MediaOutputRoute.UNKNOWN, unknown)
    }
}
