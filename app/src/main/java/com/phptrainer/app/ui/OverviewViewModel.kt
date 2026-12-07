package com.phptrainer.app.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phptrainer.app.AppContainer
import com.phptrainer.app.data.ProgressRepository
import com.phptrainer.app.data.SessionPlanner
import com.phptrainer.app.data.content.ContentBank
import com.phptrainer.app.data.content.Tip
import com.phptrainer.app.data.content.Topic
import com.phptrainer.app.data.db.AttemptEntity
import com.phptrainer.app.data.settings.Settings
import com.phptrainer.app.data.srs.MemoryState
import com.phptrainer.app.data.srs.Rating
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

data class TopicStats(
    val topic: Topic,
    val total: Int,
    val studied: Int,
    val due: Int,
    val mastered: Int,
)

data class Overview(
    val loading: Boolean = true,
    val settings: Settings = Settings(),
    val totalQuestions: Int = 0,
    val dueNow: Int = 0,
    val newAvailableToday: Int = 0,
    val answeredToday: Int = 0,
    val streak: Int = 0,
    val studied: Int = 0,
    val mastered: Int = 0,
    val accuracy14d: Int? = null,
    /** Answers per day, oldest first, 14 entries ending today. */
    val activity14d: List<Int> = emptyList(),
    val topics: List<TopicStats> = emptyList(),
    val tip: Tip? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class OverviewViewModel(private val container: AppContainer) : ViewModel() {

    private val progress = container.progress

    /** Re-evaluates "now" every minute so due counts stay current while the screen is open. */
    private val clock: Flow<Long> = flow {
        while (true) {
            emit(System.currentTimeMillis())
            delay(60_000)
        }
    }

    private val bank: Flow<ContentBank> = flow { emit(container.content.bank()) }

    val state: StateFlow<Overview> = clock.flatMapLatest { now ->
        val today = progress.startOfToday(now)
        val since14 = today - 13 * com.phptrainer.app.data.srs.Fsrs.DAY
        combine(
            bank,
            progress.reviews,
            container.settings.settings,
            progress.attemptsSince(since14),
            progress.newIntroducedSince(today),
        ) { bank, reviews, settings, recent, newToday ->
            build(now, bank, reviews, settings, recent, newToday)
        }.combine(progress.attemptTimestamps) { overview, stamps ->
            val days = stamps.map(progress::localDate).toSet()
            overview.copy(streak = ProgressRepository.streak(days, progress.localDate(now)))
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Overview())

    private fun build(
        now: Long,
        bank: ContentBank,
        reviews: Map<String, MemoryState>,
        settings: Settings,
        recent: List<AttemptEntity>,
        newToday: Int,
    ): Overview {
        val todayDate = progress.localDate(now)
        val due = SessionPlanner.dueQuestions(bank.questions, reviews, now).size
        val unseen = bank.questions.count { it.id !in reviews }
        val successes = recent.count { it.rating >= Rating.GOOD.value }
        val activity = (13 downTo 0).map { back ->
            val d: LocalDate = todayDate.minusDays(back.toLong())
            recent.count { progress.localDate(it.answeredAt) == d }
        }
        return Overview(
            loading = false,
            settings = settings,
            totalQuestions = bank.questions.size,
            dueNow = due,
            newAvailableToday = minOf(unseen, (settings.newPerDay - newToday).coerceAtLeast(0)),
            answeredToday = activity.last(),
            studied = reviews.size,
            mastered = reviews.values.count { isMastered(it) },
            accuracy14d = if (recent.isEmpty()) null else successes * 100 / recent.size,
            activity14d = activity,
            topics = bank.topics.map { topic ->
                val qs = bank.questionsOf(topic.id)
                TopicStats(
                    topic = topic,
                    total = qs.size,
                    studied = qs.count { it.id in reviews },
                    due = qs.count { q -> reviews[q.id]?.let { it.dueAt <= now } == true },
                    mastered = qs.count { q -> reviews[q.id]?.let(::isMastered) == true },
                )
            },
            tip = bank.tips.takeIf { it.isNotEmpty() }?.let { it[(todayDate.toEpochDay() % it.size).toInt()] },
        )
    }

    private fun isMastered(s: MemoryState) = s.dueAt - s.lastReviewAt >= 21 * com.phptrainer.app.data.srs.Fsrs.DAY

    fun resetProgress(onDone: () -> Unit) {
        viewModelScope.launch {
            progress.reset()
            onDone()
        }
    }
}
