package com.phptrainer.app.data

import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.db.AttemptEntity
import com.phptrainer.app.data.db.ReviewEntity
import com.phptrainer.app.data.srs.Fsrs
import com.phptrainer.app.data.srs.MemoryState
import com.phptrainer.app.data.srs.Rating
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Extra data recorded for open (card) answers. */
data class AnswerDetails(
    val inputMode: String,
    val wordsPerMinute: Int?,
    val fillerCount: Int?,
    val keyPointsHit: Int,
    val keyPointsTotal: Int,
)

class ProgressRepository(
    private val db: AppDatabase,
    val fsrs: Fsrs = Fsrs(),
    private val zone: () -> ZoneId = { ZoneId.systemDefault() },
) {
    val reviews: Flow<Map<String, MemoryState>> =
        db.reviews().observeAll().map { list -> list.associate { it.questionId to it.toState() } }

    suspend fun reviewsNow(): Map<String, MemoryState> =
        db.reviews().all().associate { it.questionId to it.toState() }

    /** All attempt timestamps, newest first. */
    val attemptTimestamps: Flow<List<Long>> = db.attempts().observeTimestamps()

    fun attemptsSince(since: Long): Flow<List<AttemptEntity>> = db.attempts().observeSince(since)

    /** Recent voice answers, newest first, for the speaking-progress chart. */
    fun voiceAttempts(limit: Int = 30): Flow<List<AttemptEntity>> = db.attempts().observeVoice(limit)

    fun newIntroducedSince(since: Long): Flow<Int> = db.attempts().observeNewSince(since)

    fun startOfToday(now: Long = System.currentTimeMillis()): Long =
        Instant.ofEpochMilli(now).atZone(zone()).toLocalDate().atStartOfDay(zone()).toInstant().toEpochMilli()

    fun localDate(ts: Long): LocalDate = Instant.ofEpochMilli(ts).atZone(zone()).toLocalDate()

    suspend fun record(
        questionId: String,
        rating: Rating,
        correct: Boolean?,
        answerText: String?,
        now: Long = System.currentTimeMillis(),
        details: AnswerDetails? = null,
    ): MemoryState {
        val previous = db.reviews().get(questionId)?.toState()
        val next = fsrs.review(previous, rating, now)
        db.reviews().upsert(ReviewEntity.from(questionId, next))
        db.attempts().insert(
            AttemptEntity(
                questionId = questionId,
                answeredAt = now,
                rating = rating.value,
                correct = correct,
                answerText = answerText?.takeIf { it.isNotBlank() },
                inputMode = details?.inputMode,
                wordsPerMinute = details?.wordsPerMinute,
                fillerCount = details?.fillerCount,
                keyPointsHit = details?.keyPointsHit,
                keyPointsTotal = details?.keyPointsTotal,
            ),
        )
        return next
    }

    suspend fun reset() {
        db.reviews().clear()
        db.attempts().clear()
    }

    companion object {
        /** Consecutive days with at least one answer, counting back from today (or yesterday). */
        fun streak(days: Set<LocalDate>, today: LocalDate): Int {
            var day = if (today in days) today else today.minusDays(1)
            var count = 0
            while (day in days) {
                count++
                day = day.minusDays(1)
            }
            return count
        }
    }
}
