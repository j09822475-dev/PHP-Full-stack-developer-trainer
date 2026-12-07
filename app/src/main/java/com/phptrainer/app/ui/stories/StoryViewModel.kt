package com.phptrainer.app.ui.stories

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.star.Competency
import com.phptrainer.app.data.star.StarAnalyzer
import com.phptrainer.app.data.star.StarReport
import com.phptrainer.app.data.star.StarStory
import com.phptrainer.app.data.star.competencies
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StoryUiState(
    val loading: Boolean = true,
    val story: StarStory = StarStory(),
    val report: StarReport = StarAnalyzer.analyze(StarStory()),
    /** Behavioural questions tagged with competencies. */
    val questions: List<Question> = emptyList(),
) {
    val fitting: List<Question>
        get() = questions.filter { (it.competencies intersect story.competencies).isNotEmpty() }
}

class StoryViewModel(private val container: AppContainer, private val storyId: Long) : ViewModel() {
    private val _state = MutableStateFlow(StoryUiState())
    val state: StateFlow<StoryUiState> = _state

    val speakingId = container.tts.speakingId

    init {
        viewModelScope.launch {
            val questions = container.content.bank().questions
                .filter { it.type == QuestionType.CARD && it.competencies.isNotEmpty() }
            val story = if (storyId > 0) container.stories.get(storyId) ?: StarStory() else StarStory()
            _state.value = StoryUiState(loading = false, story = story, report = StarAnalyzer.analyze(story), questions = questions)
        }
    }

    fun edit(block: (StarStory) -> StarStory) = _state.update {
        val story = block(it.story)
        it.copy(story = story, report = StarAnalyzer.analyze(story))
    }

    fun toggle(c: Competency) = edit { s ->
        s.copy(competencies = if (c in s.competencies) s.competencies - c else s.competencies + c)
    }

    fun rehearse() {
        val text = _state.value.story.fullText
        if (text.isNotBlank()) container.tts.toggle("story:$storyId", text)
    }

    fun save(onDone: () -> Unit) {
        val story = _state.value.story
        viewModelScope.launch {
            container.stories.save(story.copy(title = story.title.ifBlank { story.situation.take(40) }))
            onDone()
        }
    }

    fun delete(onDone: () -> Unit) {
        viewModelScope.launch {
            if (storyId > 0) container.stories.delete(storyId)
            onDone()
        }
    }

    override fun onCleared() {
        container.tts.stop()
    }
}
