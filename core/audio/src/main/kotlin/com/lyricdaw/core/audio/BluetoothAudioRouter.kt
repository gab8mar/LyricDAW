package com.lyricdaw.core.audio

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BluetoothAudioRouter @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audioEngine: AudioEngine
) {
    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private val _isBluetoothLiveMode = MutableStateFlow(false)
    val isBluetoothLiveMode: StateFlow<Boolean> = _isBluetoothLiveMode.asStateFlow()

    fun isBluetoothAudioConnected(): Boolean = runCatching {
        val outputs = audioManager.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        outputs.any { dev ->
            dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                    dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET)
        }
    }.getOrDefault(false)

    @Suppress("DEPRECATION")
    fun setBluetoothLiveMode(enabled: Boolean): Boolean {
        return runCatching {
            if (enabled) {
                audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    val commDevice = audioManager.availableCommunicationDevices.firstOrNull { dev ->
                        dev.type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
                            dev.type == AudioDeviceInfo.TYPE_BLE_HEADSET
                    }
                    if (commDevice != null) {
                        audioManager.setCommunicationDevice(commDevice)
                    }
                } else {
                    audioManager.isBluetoothScoOn = true
                    audioManager.startBluetoothSco()
                }
                audioEngine.setBluetoothLiveMode(true)
                _isBluetoothLiveMode.value = true
            } else {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    audioManager.clearCommunicationDevice()
                } else {
                    audioManager.stopBluetoothSco()
                    audioManager.isBluetoothScoOn = false
                }
                audioManager.mode = AudioManager.MODE_NORMAL
                audioEngine.setBluetoothLiveMode(false)
                _isBluetoothLiveMode.value = false
            }
            true
        }.getOrElse {
            audioEngine.setBluetoothLiveMode(false)
            _isBluetoothLiveMode.value = false
            false
        }
    }
}
