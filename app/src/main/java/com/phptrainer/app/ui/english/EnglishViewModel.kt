package com.phptrainer.app.ui.english

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.content.Area
import com.phptrainer.app.data.content.PhraseCategory
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.content.Topic
import com.phptrainer.app.data.db.RecordingEntity
import com.phptrainer.app.data.star.StarAnalyzer
import com.phptrainer.app.data.star.StarReport
import com.phptrainer.app.data.star.StarStory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SpeakingPrompt(val question: Question, val topic: Topic, val recordings: Int)

data class EnglishUiState(
    val loading: Boolean = true,
    val phrases: List<PhraseCategory> = emptyList(),
    /** Open questions from the English and soft-skills topics: the ones worth saying out loud. */
    val prompts: List<SpeakingPrompt> = emptyList(),
    val recordings: List<RecordingEntity> = emptyList(),
    val stories: List<Pair<StarStory, StarReport>> = emptyList(),
)

class EnglishViewModel(private val container: AppContainer) : ViewModel() {
    private val bankState = MutableStateFlow<Pair<List<PhraseCategory>, List<Pair<Question, Topic>>>?>(null)

    val speakingId = container.tts.speakingId

    val state: StateFlow<EnglishUiState> = combine(
        bankState,
        container.database.recordings().observeAll(),
        container.stories.stories,
    ) { bank, recs, stories ->
        if (bank == null) return@combine EnglishUiState()
        val counts = recs.groupingBy { it.promptId }.eachCount()
        EnglishUiState(
            loading = false,
            phrases = bank.first,
            prompts = bank.second.map { (q, t) -> SpeakingPrompt(q, t, counts[q.id] ?: 0) },
            recordings = recs,
            stories = stories.map { it to StarAnalyzer.analyze(it) },
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), EnglishUiState())

    init {
        viewModelScope.launch {
            val bank = container.content.bank()
            val prompts = bank.topics
                .filter { it.area == Area.ENGLISH || it.area == Area.SOFT }
                .flatMap { t -> bank.questionsOf(t.id).filter { it.type == QuestionType.CARD }.map { it to t } }
            bankState.value = bank.phrases to prompts
        }
    }

    fun speak(id: String, text: String) = container.tts.toggle(id, text)

    override fun onCleared() {
        container.tts.stop()
    }
}
