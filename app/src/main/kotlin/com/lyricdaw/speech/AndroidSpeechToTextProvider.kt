package com.lyricdaw.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidSpeechToTextProvider @Inject constructor(
    @ApplicationContext private val context: Context
) : SpeechToTextProvider {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val _isListening = MutableStateFlow(false)
    override val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private var recognizer: SpeechRecognizer? = null

    override fun isDirectRecognizerAvailable(): Boolean {
        if (SpeechRecognizer.isRecognitionAvailable(context)) return true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            return SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
        }
        return false
    }

    override fun startListening(
        languageTag: String,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        mainHandler.post {
            val useStandard = SpeechRecognizer.isRecognitionAvailable(context)
            val useOnDevice = !useStandard &&
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

            if (!useStandard && !useOnDevice) {
                _isListening.value = false
                onError("Servicio directo de voz no disponible")
                return@post
            }

            recognizer?.destroy()
            val instance = if (useStandard) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            }
            recognizer = instance

            instance.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _isListening.value = true
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _isListening.value = false
                }

                override fun onError(error: Int) {
                    _isListening.value = false
                    onError(mapErrorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    _isListening.value = false
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    if (text.isNotEmpty()) {
                        onResult(text)
                    } else {
                        onError("No se detectó voz")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) = Unit
                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val resolvedLocale = languageTag.ifBlank { Locale.getDefault().toLanguageTag() }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, resolvedLocale)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, resolvedLocale)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }

            _isListening.value = true
            instance.startListening(intent)
        }
    }

    override fun stopListening() {
        mainHandler.post {
            _isListening.value = false
            recognizer?.stopListening()
        }
    }

    override fun release() {
        mainHandler.post {
            _isListening.value = false
            recognizer?.destroy()
            recognizer = null
        }
    }

    private fun mapErrorMessage(code: Int): String = when (code) {
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Falta permiso de micrófono"
        SpeechRecognizer.ERROR_NO_MATCH -> "No se entendió el dictado"
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tiempo de espera agotado"
        SpeechRecognizer.ERROR_NETWORK,
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Sin conexión para reconocimiento en línea"
        else -> "Error en dictado de voz ($code)"
    }
}
