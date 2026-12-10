package com.phptrainer.app.ui.session

import com.phptrainer.app.data.content.ChoiceBuilder
import com.phptrainer.app.data.content.ChoiceCard
import com.phptrainer.app.data.content.ContentBank
import java.util.Locale
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.AnswerDetails
import com.phptrainer.app.data.MockAnswer
import com.phptrainer.app.data.MockPlanner
import com.phptrainer.app.data.MockReport
import com.phptrainer.app.data.RoundKind
import com.phptrainer.app.data.RoundResult
import com.phptrainer.app.data.SessionPlanner
import com.phptrainer.app.data.db.MockSessionEntity
import kotlinx.coroutines.delay
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import com.phptrainer.app.data.answer.FluencyAnalyzer
import com.phptrainer.app.data.answer.FluencyReport
import com.phptrainer.app.data.answer.KeyPointMatcher
import com.phptrainer.app.data.answer.ReviewScorer
import com.phptrainer.app.data.content.ContentLang
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.content.Topic
import com.phptrainer.app.data.srs.MemoryState
import com.phptrainer.app.data.srs.Rating
import com.phptrainer.app.data.star.StarStory
import com.phptrainer.app.speech.DictationError
import kotlinx.coroutines.Job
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
    /** Notes per step for system design questions. */
    val stepAnswers: List<String> = emptyList(),
    /** Where dictation writes: [MAIN_ANSWER] or a step index. */
    val dictationTarget: Int = MAIN_ANSWER,
    /** Indexes into [Question.allKeyPoints]. */
    val coveredPoints: Set<Int> = emptySet(),
    /** Key points the automatic check found in the answer. */
    val autoPoints: Set<Int> = emptySet(),
    /** Rating suggested from key point coverage; null when no answer was given. */
    val suggested: Rating? = null,
    /** True if (part of) the answer was dictated. */
    val usedVoice: Boolean = false,
    val listening: Boolean = false,
    val rmsDb: Float = 0f,
    val fluency: FluencyReport? = null,
    val dictationError: DictationError? = null,
    val review: ReviewScorer.Result? = null,
    /** Result of the automatic check; null for self-assessed cards. */
    val correct: Boolean? = null,
    /** Set when an open card is shown as "select the true statements". */
    val choice: ChoiceCard? = null,
    val intervals: Map<Rating, Long> = emptyMap(),
) {
    fun answerFor(target: Int): String = if (target == MAIN_ANSWER) typedAnswer else stepAnswers.getOrElse(target) { "" }

    fun withAnswer(target: Int, text: String): Card =
        if (target == MAIN_ANSWER) copy(typedAnswer = text)
        else copy(stepAnswers = stepAnswers.toMutableList().also { it[target] = text })

    /** Everything the user wrote, for storing with the attempt. */
    val fullAnswer: String
        get() = if (question.type == QuestionType.SYSTEM_DESIGN) {
            stepAnswers.mapIndexedNotNull { i, a ->
                a.takeIf { it.isNotBlank() }?.let { "${question.steps[i].title.en}: $it" }
            }.joinToString("\n")
        } else {
            typedAnswer
        }

    companion object {
        const val MAIN_ANSWER = -1
    }
}

/** Mock interview progress shown above the question. */
data class MockUi(
    val roundIndex: Int,
    val roundCount: Int,
    val kind: RoundKind,
    val elapsedMs: Long = 0,
) {
    val overTime: Boolean get() = elapsedMs > kind.limitMs
}

data class SessionUiState(
    val loading: Boolean = true,
    val contentLang: ContentLang = ContentLang.EN,
    val total: Int = 0,
    val position: Int = 0,
    val card: Card? = null,
    val finished: Boolean = false,
    val answered: Int = 0,
    val successful: Int = 0,
    /** The user's STAR stories, suggested on behavioural questions. */
    val stories: List<StarStory> = emptyList(),
    val mock: MockUi? = null,
    /** Set when a mock interview is finished. */
    val report: MockReport? = null,
)

class SessionViewModel(
    private val container: AppContainer,
    private val topicId: String?,
    private val mock: Boolean = false,
) : ViewModel() {

    private val _state = MutableStateFlow(SessionUiState())
    val state: StateFlow<SessionUiState> = _state

    private val queue = ArrayDeque<Question>()
    private var reviews: Map<String, MemoryState> = emptyMap()
    private val requeued = mutableMapOf<String, Int>()
    private var topics: Map<String, Topic> = emptyMap()
    private var dictationJob: Job? = null
    private var speakingMs = 0L
    private var longPauses = 0

    // Mock interview bookkeeping.
    private var rounds: List<com.phptrainer.app.data.MockRound> = emptyList()
    private val roundOf = mutableMapOf<String, Int>()
    private var roundIndex = -1
    private var roundStart = 0L
    private val results = mutableListOf<RoundResult>()
    private val roundAnswers = mutableListOf<MockAnswer>()
    private var mockStartedAt = 0L
    private var bank: ContentBank? = null
    private var choiceMode = false
    private var timerJob: Job? = null

    val speakingId = container.tts.speakingId

    init {
        viewModelScope.launch {
            val bank = container.content.bank()
            this@SessionViewModel.bank = bank
            val settings = container.settings.settings.first()
            choiceMode = settings.choiceMode && !mock
            topics = bank.topics.associateBy { it.id }
            reviews = container.progress.reviewsNow()
            val now = System.currentTimeMillis()
            val planned = if (mock) {
                rounds = MockPlanner.plan(bank)
                rounds.forEachIndexed { i, r -> r.questions.forEach { roundOf[it.id] = i } }
                mockStartedAt = now
                rounds.flatMap { it.questions }
            } else if (topicId == null) {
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
            launch { container.stories.stories.collect { list -> _state.update { it.copy(stories = list) } } }
        }
    }

    private fun advance() {
        stopDictation()
        container.tts.stop()
        speakingMs = 0
        longPauses = 0
        val next = queue.removeFirstOrNull()
        if (next == null) {
            if (mock) finishMock()
            _state.update { it.copy(card = null, finished = true) }
            return
        }
        if (mock) enterRound(roundOf[next.id] ?: 0)
        val order = next.options.indices.toList().let { idx ->
            // Code-output answers read better in authored order; shuffle text options.
            if (next.type == QuestionType.QUIZ) idx.shuffled() else idx
        }
        _state.update {
            it.copy(
                position = it.position + 1,
                card = Card(
                    question = next,
                    topic = topics[next.topicId],
                    optionOrder = order,
                    stepAnswers = List(next.steps.size) { "" },
                    choice = if (choiceMode && next.type == QuestionType.CARD) {
                        ChoiceBuilder.build(next, bank?.questionsOf(next.topicId).orEmpty())
                    } else {
                        null
                    },
                ),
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

    fun onStepTyped(step: Int, text: String) = updateCard { it.withAnswer(step, text) }

    fun toggleOption(index: Int) = updateCard { card ->
        if (card.phase != Phase.ANSWERING) return@updateCard card
        val multi = card.choice != null || card.question.correct.size > 1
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

    fun speak(id: String, text: String, locale: Locale = Locale.US) = container.tts.toggle(id, text, locale)

    /** Starts dictation into [target] (main answer or a design step), or stops it. */
    fun toggleDictation(target: Int = Card.MAIN_ANSWER) {
        val card = _state.value.card ?: return
        when {
            !card.listening -> startDictation(target)
            card.dictationTarget == target -> stopDictation()
            else -> {
                stopDictation()
                startDictation(target)
            }
        }
    }

    /** Called when RECORD_AUDIO was denied. */
    fun onMicDenied() = updateCard { it.copy(dictationError = DictationError.NO_PERMISSION) }

    private fun startDictation(target: Int) {
        val card = _state.value.card ?: return
        if (card.phase != Phase.ANSWERING) return
        container.tts.stop()
        val dictation = container.dictation
        val base = card.answerFor(target)
        updateCard { it.copy(dictationTarget = target) }
        dictation.start(base)
        dictationJob?.cancel()
        dictationJob = viewModelScope.launch {
            dictation.state.collect { d ->
                updateCard {
                    it.withAnswer(it.dictationTarget, listOf(d.text, d.partial).filter(String::isNotBlank).joinToString(" ")).copy(
                        listening = d.listening,
                        rmsDb = d.rmsDb,
                        usedVoice = it.usedVoice || d.text.isNotBlank() || d.partial.isNotBlank(),
                        dictationError = d.error,
                    )
                }
                speakingMs = d.speakingMs
                longPauses = d.longPauses
            }
        }
    }

    private fun stopDictation() {
        if (dictationJob == null) return
        container.dictation.stop()
        val d = container.dictation.state.value
        speakingMs = d.speakingMs
        longPauses = d.longPauses
        dictationJob?.cancel()
        dictationJob = null
        updateCard {
            it.withAnswer(it.dictationTarget, listOf(d.text, d.partial).filter(String::isNotBlank).joinToString(" ")).copy(
                listening = false,
                rmsDb = 0f,
            )
        }
    }

    /** Reveal the answer (cards) or check the answer (auto-checked types). */
    fun reveal() {
        stopDictation()
        doReveal()
    }

    private fun doReveal() = updateCard { card ->
        val q = card.question
        card.choice?.let { return@updateCard revealChoice(card, it) }
        val correct = when (q.type) {
            QuestionType.CARD, QuestionType.CODE_REVIEW, QuestionType.SYSTEM_DESIGN -> null
            QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> card.selectedOptions == q.correct.toSet()
            QuestionType.FIND_BUG -> card.selectedLines == q.bugLines.toSet()
        }
        val answer = card.fullAnswer.trim()
        val auto: Pair<Set<Int>, Double>? = when {
            q.type == QuestionType.CARD && answer.isNotEmpty() && q.keyPoints.isNotEmpty() ->
                KeyPointMatcher.match(answer, q.keyPoints).let { it.covered to it.ratio }
            q.type == QuestionType.SYSTEM_DESIGN && answer.isNotEmpty() -> matchSteps(card)
            else -> null
        }
        val review = if (q.type == QuestionType.CODE_REVIEW) ReviewScorer.score(q.issues, card.selectedLines) else null
        card.copy(
            phase = Phase.REVEALED,
            correct = correct,
            coveredPoints = auto?.first ?: card.coveredPoints,
            autoPoints = auto?.first.orEmpty(),
            review = review,
            suggested = review?.let { suggest(it.ratio) } ?: auto?.let { suggest(it.second) },
            fluency = if (card.usedVoice && answer.isNotEmpty()) {
                val spoken = if (q.type == QuestionType.SYSTEM_DESIGN) card.stepAnswers.joinToString(" ") else answer
                FluencyAnalyzer.analyze(spoken, speakingMs, longPauses)
            } else {
                null
            },
            intervals = container.progress.fsrs.preview(reviews[q.id], System.currentTimeMillis()),
        )
    }

    /** Scores a choice card: each true statement found counts, each false one picked costs one. */
    private fun revealChoice(card: Card, choice: ChoiceCard): Card {
        val selected = card.selectedOptions
        val hits = selected intersect choice.correct
        val wrong = selected - choice.correct
        val ratio = ((hits.size - wrong.size).toDouble() / choice.correct.size).coerceAtLeast(0.0)
        return card.copy(
            phase = Phase.REVEALED,
            correct = selected == choice.correct,
            coveredPoints = hits.mapNotNull { choice.keyPointOf[it] }.toSet(),
            suggested = suggest(ratio),
            intervals = container.progress.fsrs.preview(reviews[card.question.id], System.currentTimeMillis()),
        )
    }

    /** Matches each design step's notes against that step's key points; indexes are global. */
    private fun matchSteps(card: Card): Pair<Set<Int>, Double> {
        val covered = mutableSetOf<Int>()
        var checkable = 0
        var offset = 0
        card.question.steps.forEachIndexed { i, step ->
            val r = KeyPointMatcher.match(card.stepAnswers.getOrElse(i) { "" }, step.keyPoints)
            covered += r.covered.map { it + offset }
            checkable += r.checkable.size
            offset += step.keyPoints.size
        }
        return covered to if (checkable == 0) 0.0 else covered.size.toDouble() / checkable
    }

    private fun enterRound(index: Int) {
        if (index == roundIndex) return
        closeRound()
        roundIndex = index
        roundStart = System.currentTimeMillis()
        _state.update { it.copy(mock = MockUi(index, rounds.size, rounds[index].kind)) }
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            while (true) {
                delay(1_000)
                _state.update { s -> s.copy(mock = s.mock?.copy(elapsedMs = System.currentTimeMillis() - roundStart)) }
            }
        }
    }

    private fun closeRound() {
        if (roundIndex < 0) return
        val kind = rounds[roundIndex].kind
        results += RoundResult(kind.name, System.currentTimeMillis() - roundStart, kind.limitMs, roundAnswers.toList())
        roundAnswers.clear()
    }

    private fun finishMock() {
        closeRound()
        roundIndex = -1
        timerJob?.cancel()
        val report = MockReport(mockStartedAt, results.toList())
        _state.update { it.copy(report = report, mock = null) }
        viewModelScope.launch {
            container.database.mocks().insert(
                MockSessionEntity(
                    startedAt = report.startedAt,
                    durationMs = report.durationMs,
                    score = report.score,
                    report = Json.encodeToString(report),
                ),
            )
        }
    }

    fun rate(rating: Rating) {
        val card = _state.value.card ?: return
        val q = card.question
        if (mock) roundAnswers += MockAnswer(q.id, rating.value)
        viewModelScope.launch {
            val details = when (q.type) {
                QuestionType.CARD, QuestionType.SYSTEM_DESIGN -> AnswerDetails(
                    inputMode = when {
                        card.choice != null -> "choice"
                        card.usedVoice -> "voice"
                        else -> "text"
                    },
                    wordsPerMinute = card.fluency?.wordsPerMinute?.takeIf { it > 0 },
                    fillerCount = card.fluency?.fillerCount,
                    keyPointsHit = card.coveredPoints.size,
                    keyPointsTotal = q.allKeyPoints.size,
                )
                QuestionType.CODE_REVIEW -> AnswerDetails(
                    inputMode = "lines",
                    wordsPerMinute = null,
                    fillerCount = null,
                    keyPointsHit = card.review?.found?.size ?: 0,
                    keyPointsTotal = q.issues.size,
                )
                else -> null
            }
            val newState = container.progress.record(q.id, rating, card.correct, card.fullAnswer, details = details)
            reviews = reviews + (q.id to newState)
            if (!mock && rating == Rating.AGAIN && (requeued[q.id] ?: 0) < MAX_REQUEUE) {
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

    override fun onCleared() {
        timerJob?.cancel()
        stopDictation()
        container.tts.stop()
    }

    companion object {
        private const val MAX_REQUEUE = 2

        /** Maps key point coverage to a suggested self-rating. */
        fun suggest(ratio: Double): Rating = when {
            ratio < 0.34 -> Rating.AGAIN
            ratio < 0.67 -> Rating.HARD
            ratio < 1.0 -> Rating.GOOD
            else -> Rating.EASY
        }
    }
}
