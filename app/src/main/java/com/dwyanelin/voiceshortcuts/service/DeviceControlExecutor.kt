package com.dwyanelin.voiceshortcuts.service

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.Build
import android.provider.Settings
import com.dwyanelin.voiceshortcuts.domain.model.ParsedCommand

/**
 * Executes native local device controls (volume, flashlight, DND) immediately,
 * and opens exact Android Settings panels for OS-restricted toggles (hotspot/Wi-Fi/Bluetooth/airplane).
 */
class DeviceControlExecutor(context: Context) {

    private val appContext = context.applicationContext

    fun execute(command: ParsedCommand): Boolean {
        val action = command.query.orEmpty().lowercase()
        return when {
            action == "volume_up" -> adjustVolume(AudioManager.ADJUST_RAISE)
            action == "volume_down" -> adjustVolume(AudioManager.ADJUST_LOWER)
            action == "volume_mute" -> setMute(true)
            action == "volume_unmute" -> setMute(false)
            action.startsWith("volume_set:") -> {
                val pct = action.substringAfter("volume_set:").toIntOrNull() ?: 50
                setVolumePercent(pct)
            }
            action == "flashlight_on" -> setFlashlight(true)
            action == "flashlight_off" -> setFlashlight(false)
            action == "dnd_on" -> setDoNotDisturb(true)
            action == "dnd_off" -> setDoNotDisturb(false)
            action == "hotspot" -> openHotspotSettings()
            action == "wifi" -> openWifiPanel()
            action == "bluetooth" -> startSettingsAction(Settings.ACTION_BLUETOOTH_SETTINGS)
            action == "airplane" -> startSettingsAction(Settings.ACTION_AIRPLANE_MODE_SETTINGS)
            else -> startSettingsAction(Settings.ACTION_SETTINGS)
        }
    }

    private fun adjustVolume(direction: Int): Boolean {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        audio.adjustStreamVolume(
            AudioManager.STREAM_MUSIC,
            direction,
            AudioManager.FLAG_SHOW_UI
        )
        return true
    }

    private fun setMute(mute: Boolean): Boolean {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val direction = if (mute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE
        audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI)
        return true
    }

    private fun setVolumePercent(percent: Int): Boolean {
        val audio = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager ?: return false
        val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
        val clamped = percent.coerceIn(0, 100)
        val target = ((max * clamped) / 100.0).toInt().coerceIn(0, max)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return true
    }

    private fun setFlashlight(enabled: Boolean): Boolean {
        val camManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
            ?: return false
        return runCatching {
            val backFlashId = camManager.cameraIdList.firstOrNull { id ->
                val chars = camManager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facingBack = chars.get(CameraCharacteristics.LENS_FACING) ==
                    CameraCharacteristics.LENS_FACING_BACK
                hasFlash && facingBack
            } ?: camManager.cameraIdList.firstOrNull { id ->
                camManager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return false
            camManager.setTorchMode(backFlashId, enabled)
            true
        }.getOrDefault(false)
    }

    private fun setDoNotDisturb(enabled: Boolean): Boolean {
        val nm = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return false
        if (!nm.isNotificationPolicyAccessGranted) {
            return startSettingsAction(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
        }
        val filter = if (enabled) {
            NotificationManager.INTERRUPTION_FILTER_PRIORITY
        } else {
            NotificationManager.INTERRUPTION_FILTER_ALL
        }
        nm.setInterruptionFilter(filter)
        return true
    }

    private fun openHotspotSettings(): Boolean {
        val tetherIntent = Intent().apply {
            setClassName("com.android.settings", "com.android.settings.TetherSettings")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        if (runCatching {
                appContext.startActivity(tetherIntent)
                true
            }.getOrDefault(false)
        ) {
            return true
        }
        return startSettingsAction(Settings.ACTION_WIRELESS_SETTINGS)
    }

    private fun openWifiPanel(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (startSettingsAction(Settings.Panel.ACTION_INTERNET_CONNECTIVITY)) return true
        }
        return startSettingsAction(Settings.ACTION_WIFI_SETTINGS)
    }

    private fun startSettingsAction(action: String): Boolean {
        return runCatching {
            val intent = Intent(action).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            appContext.startActivity(intent)
            true
        }.getOrDefault(false)
    }
}
