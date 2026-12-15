package com.example.guardian

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class SpeechCaptureState(
    val listening: Boolean = false,
    val recognizedText: String = "",
    val errorMessage: String? = null
)

/**
 * On-device Android SpeechRecognizer controller for hands-free multilingual voice input
 * inside SKY Travel Guardian. Requires runtime RECORD_AUDIO permission before startListening().
 */
class GuardianSpeechRecognizer(private val context: Context) {

    private var recognizer: SpeechRecognizer? = null
    private val _state = MutableStateFlow(SpeechCaptureState())
    val state: StateFlow<SpeechCaptureState> = _state.asStateFlow()

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun startListening(languageTag: String, onFinalResult: (String) -> Unit) {
        if (!isAvailable()) {
            _state.value = SpeechCaptureState(
                listening = false,
                errorMessage = "Voice recognition service is unavailable on this device. You can type your message below."
            )
            return
        }
        stopListening()
        val instance = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = instance
        instance.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _state.value = SpeechCaptureState(listening = true, errorMessage = null)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _state.value = _state.value.copy(listening = false)
            }

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is required for voice translation."
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        "No speech recognized. Please speak clearly and try again."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice recognition needs an active connection or downloaded offline speech pack."
                    else ->
                        "Voice input paused (code $error). Try speaking again or type your text."
                }
                _state.value = _state.value.copy(listening = false, errorMessage = msg)
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty().trim()
                _state.value = SpeechCaptureState(
                    listening = false,
                    recognizedText = best,
                    errorMessage = if (best.isBlank()) "Could not capture speech text." else null
                )
                if (best.isNotBlank()) {
                    onFinalResult(best)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _state.value = _state.value.copy(recognizedText = partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        runCatching {
            instance.startListening(intent)
        }.onFailure { err ->
            _state.value = SpeechCaptureState(
                listening = false,
                errorMessage = err.localizedMessage ?: "Unable to start speech recognition."
            )
        }
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
        _state.value = _state.value.copy(listening = false)
    }

    fun clearError() {
        _state.value = _state.value.copy(errorMessage = null)
    }
}
