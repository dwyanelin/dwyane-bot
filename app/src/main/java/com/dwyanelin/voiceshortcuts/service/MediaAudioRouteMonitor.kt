package com.dwyanelin.voiceshortcuts.service

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioDeviceCallback
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioPlaybackConfiguration
import android.os.Build
import android.os.Handler
import com.dwyanelin.voiceshortcuts.domain.audio.MediaOutputRoute
import com.dwyanelin.voiceshortcuts.domain.audio.ZeroInterruptRoutingPolicy

/**
 * Event-driven monitor for Android media playback state and active media output routing.
 *
 * Uses Android 13+ `AudioManager.getAudioDevicesForAttributes(USAGE_MEDIA)` (which exposes
 * accurate device types without requiring `BLUETOOTH_CONNECT`) plus `AudioDeviceCallback` and
 * `AudioPlaybackCallback` for instant zero-configuration transitions between phone speaker and
 * Bluetooth/wired headsets.
 */
class MediaAudioRouteMonitor(context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private var deviceCallback: AudioDeviceCallback? = null
    private var playbackCallback: AudioManager.AudioPlaybackCallback? = null

    fun isMediaCurrentlyPlaying(): Boolean = audioManager?.isMusicActive == true

    fun currentMediaOutputRoute(): MediaOutputRoute {
        val manager = audioManager ?: return MediaOutputRoute.UNKNOWN
        val resolvedActiveTypes: List<Int>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                manager.getAudioDevicesForAttributes(MEDIA_ATTRIBUTES).map { it.type }
            }.getOrNull()
        } else {
            null
        }
        val connectedOutputTypes = runCatching {
            manager.getDevices(AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
        }.getOrDefault(emptyList())

        return ZeroInterruptRoutingPolicy.classifyOutputDeviceTypes(
            resolvedActiveTypes = resolvedActiveTypes,
            allConnectedOutputTypes = connectedOutputTypes,
            builtInSpeakerTypes = builtInSpeakerTypes(),
            isolatedExternalTypes = isolatedExternalTypes()
        )
    }

    fun startObserving(handler: Handler, onRouteOrPlaybackChanged: () -> Unit) {
        val manager = audioManager ?: return
        stopObserving()

        val devCallback = object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>?) {
                onRouteOrPlaybackChanged()
            }

            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>?) {
                onRouteOrPlaybackChanged()
            }
        }
        val playCallback = object : AudioManager.AudioPlaybackCallback() {
            override fun onPlaybackConfigChanged(configs: MutableList<AudioPlaybackConfiguration>?) {
                onRouteOrPlaybackChanged()
            }
        }

        deviceCallback = devCallback
        playbackCallback = playCallback
        runCatching { manager.registerAudioDeviceCallback(devCallback, handler) }
        runCatching { manager.registerAudioPlaybackCallback(playCallback, handler) }
    }

    fun stopObserving() {
        val manager = audioManager ?: return
        deviceCallback?.let { cb ->
            runCatching { manager.unregisterAudioDeviceCallback(cb) }
        }
        playbackCallback?.let { cb ->
            runCatching { manager.unregisterAudioPlaybackCallback(cb) }
        }
        deviceCallback = null
        playbackCallback = null
    }

    companion object {
        private val MEDIA_ATTRIBUTES: AudioAttributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
            .build()

        private fun builtInSpeakerTypes(): Set<Int> = buildSet {
            add(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER)
            add(AudioDeviceInfo.TYPE_BUILTIN_EARPIECE)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(AudioDeviceInfo.TYPE_BUILTIN_SPEAKER_SAFE)
            }
        }

        private fun isolatedExternalTypes(): Set<Int> = buildSet {
            add(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP)
            add(AudioDeviceInfo.TYPE_BLUETOOTH_SCO)
            add(AudioDeviceInfo.TYPE_WIRED_HEADSET)
            add(AudioDeviceInfo.TYPE_WIRED_HEADPHONES)
            add(AudioDeviceInfo.TYPE_USB_HEADSET)
            add(AudioDeviceInfo.TYPE_USB_DEVICE)
            add(AudioDeviceInfo.TYPE_USB_ACCESSORY)
            add(AudioDeviceInfo.TYPE_AUX_LINE)
            add(AudioDeviceInfo.TYPE_LINE_ANALOG)
            add(AudioDeviceInfo.TYPE_LINE_DIGITAL)
            add(AudioDeviceInfo.TYPE_HEARING_AID)
            add(AudioDeviceInfo.TYPE_HDMI)
            add(AudioDeviceInfo.TYPE_HDMI_ARC)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(AudioDeviceInfo.TYPE_BLE_HEADSET)
                add(AudioDeviceInfo.TYPE_BLE_SPEAKER)
                add(AudioDeviceInfo.TYPE_HDMI_EARC)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(AudioDeviceInfo.TYPE_BLE_BROADCAST)
            }
        }
    }
}
