package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

private const val TAG = "LocalAudioPlayer"

data class AudioPlaybackState(
    val ready: Boolean = false,
    val playing: Boolean = false,
    val activeModuleId: String? = null,
    val activeLanguageTag: String = "en-US",
    val currentSentenceIndex: Int = -1,
    val totalSentences: Int = 0,
    val progressPercent: Int = 0,
    val speechRate: Float = 1.0f,
    val voiceStatusMessage: String? = null
)

class LocalAudioPlayer(context: Context) {

    private var tts: TextToSpeech? = null
    private var sentences: List<String> = emptyList()
    private var onProgressReached: ((Int) -> Unit)? = null
    private var currentUtterancePrefix: String = ""

    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                _state.value = _state.value.copy(ready = true, voiceStatusMessage = null)
                attachListener()
            } else {
                Log.w(TAG, "TTS engine initialization returned status=$status")
                _state.value = _state.value.copy(
                    ready = false,
                    voiceStatusMessage = "Device voice engine unavailable; transcript remains readable."
                )
            }
        }
    }

    private fun attachListener() {
        tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(utteranceId: String?) {
                val idx = parseSentenceIndex(utteranceId) ?: return
                val total = sentences.size.coerceAtLeast(1)
                val percent = (((idx + 1).toFloat() / total.toFloat()) * 100f).toInt().coerceIn(5, 100)
                _state.value = _state.value.copy(
                    playing = true,
                    currentSentenceIndex = idx,
                    progressPercent = maxOf(_state.value.progressPercent, percent)
                )
            }

            override fun onDone(utteranceId: String?) {
                val idx = parseSentenceIndex(utteranceId)
                if (idx == null) {
                    // Single phrase playback finished
                    _state.value = _state.value.copy(playing = false)
                    return
                }
                val total = sentences.size.coerceAtLeast(1)
                val percent = (((idx + 1).toFloat() / total.toFloat()) * 100f).toInt().coerceIn(0, 100)
                onProgressReached?.invoke(percent)
                if (idx >= sentences.lastIndex) {
                    _state.value = _state.value.copy(
                        playing = false,
                        currentSentenceIndex = -1,
                        progressPercent = 100
                    )
                }
            }

            @Deprecated("Deprecated in API 21")
            override fun onError(utteranceId: String?) {
                _state.value = _state.value.copy(playing = false)
            }

            override fun onError(utteranceId: String?, errorCode: Int) {
                Log.w(TAG, "TTS utterance error code=$errorCode for id=$utteranceId")
                _state.value = _state.value.copy(playing = false)
            }
        })
    }

    private fun parseSentenceIndex(utteranceId: String?): Int? {
        if (utteranceId == null || currentUtterancePrefix.isBlank()) return null
        if (!utteranceId.startsWith(currentUtterancePrefix)) return null
        return utteranceId.removePrefix(currentUtterancePrefix).toIntOrNull()
    }

    private fun configureLocale(languageTag: String): String? {
        val engine = tts ?: return "Audio engine unavailable."
        val locale = Locale.forLanguageTag(languageTag)
        val availability = engine.setLanguage(locale)
        return if (availability == TextToSpeech.LANG_MISSING_DATA || availability == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Fall back to base language without region
            val baseLang = languageTag.substringBefore("-")
            val fallbackAvailability = engine.setLanguage(Locale(baseLang))
            if (fallbackAvailability == TextToSpeech.LANG_MISSING_DATA || fallbackAvailability == TextToSpeech.LANG_NOT_SUPPORTED) {
                "Voice pack for $languageTag is not installed on this device; speaking with default voice."
            } else {
                null
            }
        } else {
            null
        }
    }

    fun playLesson(
        moduleId: String,
        scriptSentences: List<String>,
        languageTag: String,
        startFromIndex: Int = 0,
        onProgressCallback: (Int) -> Unit
    ) {
        val engine = tts ?: return
        if (!_state.value.ready || scriptSentences.isEmpty()) return

        engine.stop()
        sentences = scriptSentences
        onProgressReached = onProgressCallback
        val statusNote = configureLocale(languageTag)
        engine.setSpeechRate(_state.value.speechRate)

        val safeStart = startFromIndex.coerceIn(0, scriptSentences.lastIndex)
        currentUtterancePrefix = "spc_lesson_${UUID.randomUUID().toString().take(8)}_"

        _state.value = _state.value.copy(
            playing = true,
            activeModuleId = moduleId,
            activeLanguageTag = languageTag,
            currentSentenceIndex = safeStart,
            totalSentences = scriptSentences.size,
            voiceStatusMessage = statusNote
        )

        for (i in safeStart until scriptSentences.size) {
            val queueMode = if (i == safeStart) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(scriptSentences[i], queueMode, null, "$currentUtterancePrefix$i")
        }
    }

    fun speakSingleText(text: String, languageTag: String) {
        val engine = tts ?: return
        if (!_state.value.ready || text.isBlank()) return

        engine.stop()
        sentences = emptyList()
        currentUtterancePrefix = ""
        val statusNote = configureLocale(languageTag)
        engine.setSpeechRate(_state.value.speechRate)
        _state.value = _state.value.copy(
            playing = true,
            activeModuleId = null,
            activeLanguageTag = languageTag,
            currentSentenceIndex = -1,
            voiceStatusMessage = statusNote
        )
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "single_${UUID.randomUUID()}")
    }

    fun setSpeechRate(rate: Float) {
        val clamped = rate.coerceIn(0.75f, 1.5f)
        tts?.setSpeechRate(clamped)
        _state.value = _state.value.copy(speechRate = clamped)
    }

    fun stop() {
        tts?.stop()
        currentUtterancePrefix = ""
        _state.value = _state.value.copy(
            playing = false,
            currentSentenceIndex = -1
        )
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
    }
}
