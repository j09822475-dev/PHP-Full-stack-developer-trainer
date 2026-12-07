package com.phptrainer.app.ui.session

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.SessionPlanner
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.content.Topic
import com.phptrainer.app.data.srs.MemoryState
import com.phptrainer.app.data.srs.Rating
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class Phase { ANSWERING, REVEALED }

data class Card(
    val question: Question,
    val topic: Topic?,
    /** Option indexes in display order (shuffled once per card). */
    val optionOrder: List<Int>,
    val phase: Phase = Phase.ANSWERING,
    val selectedOptions: Set<Int> = emptySet(),
    val selectedLines: Set<Int> = emptySet(),
    val typedAnswer: String = "",
    val coveredPoints: Set<Int> = emptySet(),
    /** Result of the automatic check; null for self-assessed cards. */
    val correct: Boolean? = null,
    val intervals: Map<Rating, Long> = emptyMap(),
)

data class SessionUiState(
    val loading: Boolean = true,
    val contentLang: ContentLang = ContentLang.EN,
    val total: Int = 0,
    val position: Int = 0,
    val card: Card? = null,
    val finished: Boolean = false,
    val answered: Int = 0,
    val successful: Int = 0,
)

class SessionViewModel(
    private val container: AppContainer,
    private val topicId: String?,
) : ViewModel() {

    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state

    private val queue = ArrayDeque<Question>()
    private var reviews: Map<String, MemoryState> = emptyMap()
    private val requeued = mutableMapOf<String, Int>()
    private var topics: Map<String, Topic> = emptyMap()

    init {
        viewModelScope.launch {
            val bank = container.content.bank()
            val settings = container.settings.settings.first()
            topics = bank.topics.associateBy { it.id }
            reviews = container.progress.reviewsNow()
            val now = System.currentTimeMillis()
            val planned = if (topicId == null) {
                val introducedToday = container.progress
                    .newIntroducedSince(container.progress.startOfToday(now)).first()
                SessionPlanner.daily(
                    questions = bank.questions,
                    reviews = reviews,
                    now = now,
                    newAllowed = settings.newPerDay - introducedToday,
                    size = settings.sessionSize,
                )
            } else {
                SessionPlanner.topic(bank.questionsOf(topicId), reviews, now, settings.sessionSize)
            }
            queue.addAll(planned)
            _state.value = SessionUiState(
                loading = false,
                contentLang = settings.contentLang,
                total = planned.size,
            )
            advance()
        }
    }

    private fun advance() {
        val next = queue.removeFirstOrNull()
        if (next == null) {
            _state.update { it.copy(card = null, finished = true) }
            return
        }
        val order = next.options.indices.toList().let { idx ->
            // Code-output answers read better in authored order; shuffle text options.
            if (next.type == QuestionType.QUIZ) idx.shuffled() else idx
        }
        _state.update {
            it.copy(
                position = it.position + 1,
                card = Card(question = next, topic = topics[next.topicId], optionOrder = order),
            )
        }
    }

    private fun updateCard(block: (Card) -> Card) {
        _state.update { s -> s.copy(card = s.card?.let(block)) }
    }

    fun toggleContentLang() {
        _state.update {
            it.copy(contentLang = if (it.contentLang == ContentLang.EN) ContentLang.RU else ContentLang.EN)
        }
    }

    fun onTyped(text: String) = updateCard { it.copy(typedAnswer = text) }

    fun toggleOption(index: Int) = updateCard { card ->
        if (card.phase != Phase.ANSWERING) return@updateCard card
        val multi = card.question.correct.size > 1
        val selected = when {
            multi && index in card.selectedOptions -> card.selectedOptions - index
            multi -> card.selectedOptions + index
            else -> setOf(index)
        }
        card.copy(selectedOptions = selected)
    }

    fun toggleLine(line: Int) = updateCard { card ->
        if (card.phase != Phase.ANSWERING) return@updateCard card
        val s = card.selectedLines
        card.copy(selectedLines = if (line in s) s - line else s + line)
    }

    fun togglePoint(index: Int) = updateCard { card ->
        val s = card.coveredPoints
        card.copy(coveredPoints = if (index in s) s - index else s + index)
    }

    /** Reveal the answer (cards) or check the answer (auto-checked types). */
    fun reveal() = updateCard { card ->
        val q = card.question
        val correct = when (q.type) {
            QuestionType.CARD -> null
            QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> card.selectedOptions == q.correct.toSet()
            QuestionType.FIND_BUG -> card.selectedLines == q.bugLines.toSet()
        }
        card.copy(
            phase = Phase.REVEALED,
            correct = correct,
            intervals = container.progress.fsrs.preview(reviews[q.id], System.currentTimeMillis()),
        )
    }

    fun rate(rating: Rating) {
        val card = _state.value.card ?: return
        val q = card.question
        viewModelScope.launch {
            val newState = container.progress.record(q.id, rating, card.correct, card.typedAnswer)
            reviews = reviews + (q.id to newState)
            if (rating == Rating.AGAIN && (requeued[q.id] ?: 0) < MAX_REQUEUE) {
                // Failed items come back at the end of this session, like a relearning step.
                requeued[q.id] = (requeued[q.id] ?: 0) + 1
                queue.addLast(q)
                _state.update { it.copy(total = it.total + 1) }
            }
            _state.update {
                it.copy(
                    answered = it.answered + 1,
                    successful = it.successful + if (rating.value >= Rating.GOOD.value) 1 else 0,
                )
            }
            advance()
        }
    }

    companion object {
        private const val MAX_REQUEUE = 2
    }
}
