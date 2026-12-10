package com.phptrainer.app.speech

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.widget.Toast
import com.phptrainer.app.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.Locale

/**
 * App-wide text-to-speech. Uses whatever engine is installed (Google TTS works offline once
 * its voice data is downloaded). Initialised lazily on the first [speak].
 */
class Tts(private val context: Context) {
    companion object {
        val RUSSIAN: Locale = Locale.forLanguageTag("ru-RU")
    }

    private var engine: TextToSpeech? = null
    private var ready = false
    private var pending: (() -> Unit)? = null

    private val _speakingId = MutableStateFlow<String?>(null)
    /** Id of the utterance being spoken, or null when silent. */
    val speakingId: StateFlow<String?> = _speakingId

    private val _available = MutableStateFlow(true)
    val available: StateFlow<Boolean> = _available

    var rate: Float = 1.0f

    fun speak(id: String, text: String, locale: Locale = Locale.US) {
        val action = {
            engine?.let { tts ->
                val result = tts.setLanguage(locale)
                if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED) {
                    _speakingId.value = null
                    Toast.makeText(context, context.getString(R.string.tts_no_voice, locale.displayLanguage), Toast.LENGTH_LONG).show()
                    return@let
                }
                tts.setSpeechRate(rate)
                _speakingId.value = id
                tts.speak(text.take(TextToSpeech.getMaxSpeechInputLength() - 1), TextToSpeech.QUEUE_FLUSH, null, id)
            }
            Unit
        }
        if (ready) action() else {
            pending = action
            ensureEngine()
        }
    }

    /** Speaks [text] or stops if the same utterance is already playing. */
    fun toggle(id: String, text: String, locale: Locale = Locale.US) {
        if (_speakingId.value == id) stop() else speak(id, text, locale)
    }

    fun stop() {
        engine?.stop()
        _speakingId.value = null
    }

    private fun ensureEngine() {
        if (engine != null) return
        engine = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            _available.value = ready
            if (ready) {
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) = finished(utteranceId)
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) = finished(utteranceId)
                    override fun onStop(utteranceId: String?, interrupted: Boolean) = finished(utteranceId)
                })
                pending?.invoke()
            }
            pending = null
        }
    }

    private fun finished(id: String?) {
        _speakingId.compareAndSet(id, null)
    }

    fun shutdown() {
        engine?.shutdown()
        engine = null
        ready = false
    }
}
