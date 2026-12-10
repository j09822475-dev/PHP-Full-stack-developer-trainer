package com.phptrainer.app.ui.english

import java.util.Locale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.db.RecordingEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class StudioUiState(
    val question: Question? = null,
    val recording: Boolean = false,
    val elapsedMs: Long = 0,
    val showModel: Boolean = false,
    val micError: Boolean = false,
)

/** Speaking studio: record an answer to one prompt, listen back, compare with the model answer. */
class StudioViewModel(private val container: AppContainer, private val questionId: String) : ViewModel() {
    private val _state = MutableStateFlow(StudioUiState())
    val state: StateFlow<StudioUiState> = _state

    val recordings: StateFlow<List<RecordingEntity>> = container.database.recordings().observeAll()
        .map { list -> list.filter { it.promptId == questionId } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val speakingId = container.tts.speakingId
    val playing = container.recorder.playing

    private var timer: Job? = null

    init {
        viewModelScope.launch {
            _state.update { it.copy(question = container.content.bank().question(questionId)) }
        }
    }

    fun speak(id: String, text: String, locale: Locale = Locale.US) {
        container.recorder.stopPlayback()
        container.tts.toggle(id, text, locale)
    }

    fun toggleModel() = _state.update { it.copy(showModel = !it.showModel) }

    fun onMicDenied() = _state.update { it.copy(micError = true) }

    fun toggleRecording() {
        // viewModelScope is already cancelled here; save the last take on a short-lived scope.
        if (_state.value.recording) stopRecording(CoroutineScope(Dispatchers.IO)) else startRecording()
    }

    private fun startRecording() {
        container.tts.stop()
        val name = "${questionId}_${System.currentTimeMillis()}"
        if (!container.recorder.start(name)) {
            _state.update { it.copy(micError = true) }
            return
        }
        val started = System.currentTimeMillis()
        _state.update { it.copy(recording = true, elapsedMs = 0, micError = false) }
        timer = viewModelScope.launch {
            while (true) {
                delay(250)
                _state.update { it.copy(elapsedMs = System.currentTimeMillis() - started) }
            }
        }
    }

    private fun stopRecording(scope: CoroutineScope = viewModelScope) {
        timer?.cancel()
        _state.update { it.copy(recording = false) }
        val (file, duration) = container.recorder.stop() ?: return
        scope.launch {
            container.database.recordings().insert(
                RecordingEntity(
                    promptId = questionId,
                    path = file.absolutePath,
                    createdAt = System.currentTimeMillis(),
                    durationMs = duration,
                ),
            )
        }
    }

    fun togglePlayback(recording: RecordingEntity) {
        container.tts.stop()
        container.recorder.togglePlayback(recording.path)
    }

    fun delete(recording: RecordingEntity) {
        if (playing.value == recording.path) container.recorder.stopPlayback()
        viewModelScope.launch {
            File(recording.path).delete()
            container.database.recordings().delete(recording.id)
        }
    }

    override fun onCleared() {
        // viewModelScope is already cancelled here; save the last take on a short-lived scope.
        if (_state.value.recording) stopRecording(CoroutineScope(Dispatchers.IO))
        container.recorder.stopPlayback()
        container.tts.stop()
    }
}
