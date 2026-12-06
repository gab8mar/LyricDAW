package com.lyricdaw.speech

import kotlinx.coroutines.flow.StateFlow

interface SpeechToTextProvider {
    val isListening: StateFlow<Boolean>

    fun isDirectRecognizerAvailable(): Boolean

    fun startListening(
        languageTag: String = "es-ES",
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    )

    fun stopListening()

    fun release()
}
