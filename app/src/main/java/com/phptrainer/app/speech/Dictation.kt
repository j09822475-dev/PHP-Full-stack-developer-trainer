package com.phptrainer.app.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update

/** What the user said in one dictation run, plus timing for fluency metrics. */
data class DictationState(
    val listening: Boolean = false,
    /** Finalised text of all segments. */
    val text: String = "",
    /** Text of the segment being recognised right now. */
    val partial: String = "",
    /** Time between "beginning of speech" and "end of speech" summed over segments. */
    val speakingMs: Long = 0,
    /** Silences longer than [Dictation.LONG_PAUSE_MS] between segments. */
    val longPauses: Int = 0,
    val rmsDb: Float = 0f,
    val error: DictationError? = null,
)

enum class DictationError { UNAVAILABLE, NO_PERMISSION, NETWORK, OTHER }

/**
 * Continuous English dictation on top of [SpeechRecognizer]. The platform recogniser stops after
 * each utterance, so it is restarted until [stop] is called. Prefers the on-device recogniser
 * (Android 13+) so it works offline; falls back to the default service otherwise.
 */
class Dictation(private val context: Context) {
    private val _state = MutableStateFlow(DictationState())
    val state: StateFlow<DictationState> = _state

    private var recognizer: SpeechRecognizer? = null
    private var active = false
    private var speechStart = 0L
    private var lastSpeechEnd = 0L
    private var onDevice = false

    val isAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context) || onDeviceAvailable()

    private fun onDeviceAvailable() =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && SpeechRecognizer.isOnDeviceRecognitionAvailable(context)

    fun start(initialText: String = "") {
        if (active) return
        if (!isAvailable) {
            _state.value = DictationState(error = DictationError.UNAVAILABLE)
            return
        }
        active = true
        lastSpeechEnd = 0L
        _state.value = DictationState(listening = true, text = initialText.trim())
        onDevice = onDeviceAvailable()
        recognizer = create()
        listen()
    }

    fun stop() {
        active = false
        recognizer?.stopListening()
        commitPartial()
        _state.update { it.copy(listening = false, rmsDb = 0f) }
        recognizer?.destroy()
        recognizer = null
    }

    fun reset() {
        stop()
        _state.value = DictationState()
    }

    private fun create(): SpeechRecognizer =
        if (onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }.also { it.setRecognitionListener(listener) }

    private fun listen() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "en-US")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            // Let the speaker think: don't cut the segment on short pauses.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2500L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(RecognizerIntent.EXTRA_ENABLE_FORMATTING, RecognizerIntent.FORMATTING_OPTIMIZE_QUALITY)
            }
        }
        recognizer?.startListening(intent)
    }

    private fun commitPartial() {
        _state.update { s ->
            if (s.partial.isBlank()) s else s.copy(text = join(s.text, s.partial), partial = "")
        }
    }

    private fun join(a: String, b: String) = listOf(a.trim(), b.trim()).filter { it.isNotEmpty() }.joinToString(" ")

    private fun restartOrFinish() {
        if (active) listen() else _state.update { it.copy(listening = false) }
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {}

        override fun onBeginningOfSpeech() {
            val now = SystemClock.elapsedRealtime()
            if (lastSpeechEnd > 0 && now - lastSpeechEnd > LONG_PAUSE_MS) {
                _state.update { it.copy(longPauses = it.longPauses + 1) }
            }
            speechStart = now
        }

        override fun onRmsChanged(rmsdB: Float) {
            _state.update { it.copy(rmsDb = rmsdB) }
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            val now = SystemClock.elapsedRealtime()
            if (speechStart > 0) _state.update { it.copy(speakingMs = it.speakingMs + (now - speechStart)) }
            speechStart = 0
            lastSpeechEnd = now
        }

        override fun onError(error: Int) {
            when (error) {
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> restartOrFinish()
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_CLIENT -> if (active) {
                    recognizer?.destroy()
                    recognizer = create()
                    listen()
                }
                SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                    if (onDevice) {
                        // On-device model for en-US not installed: fall back to the default service.
                        onDevice = false
                        recognizer?.destroy()
                        recognizer = create()
                        listen()
                    } else {
                        fail(DictationError.UNAVAILABLE)
                    }
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> fail(DictationError.NO_PERMISSION)
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
                SpeechRecognizer.ERROR_SERVER, SpeechRecognizer.ERROR_SERVER_DISCONNECTED -> fail(DictationError.NETWORK)
                else -> fail(DictationError.OTHER)
            }
        }

        private fun fail(error: DictationError) {
            active = false
            commitPartial()
            _state.update { it.copy(listening = false, error = error, rmsDb = 0f) }
        }

        override fun onResults(results: Bundle?) {
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
            _state.update { it.copy(text = join(it.text, text), partial = "") }
            restartOrFinish()
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
            if (!text.isNullOrBlank()) _state.update { it.copy(partial = text) }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    companion object {
        const val LONG_PAUSE_MS = 3_000L
    }
}
