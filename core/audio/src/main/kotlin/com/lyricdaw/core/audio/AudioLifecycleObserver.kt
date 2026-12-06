package com.lyricdaw.core.audio

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AudioLifecycleObserver @Inject constructor(
    private val audioEngine: AudioEngine
) : DefaultLifecycleObserver {

    override fun onStart(owner: LifecycleOwner) {
        audioEngine.onHostStart()
    }

    override fun onPause(owner: LifecycleOwner) {
        audioEngine.onHostPause()
    }

    override fun onStop(owner: LifecycleOwner) {
        audioEngine.onHostStop()
    }
}
