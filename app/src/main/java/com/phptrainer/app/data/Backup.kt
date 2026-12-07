package com.phptrainer.app.data

import androidx.room.withTransaction
import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.db.AttemptEntity
import com.phptrainer.app.data.db.MockSessionEntity
import com.phptrainer.app.data.db.ReviewEntity
import com.phptrainer.app.data.db.StarStoryEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class BReview(val q: String, val s: Double, val d: Double, val last: Long, val due: Long, val reps: Int, val lapses: Int)

@Serializable
data class BAttempt(
    val q: String, val at: Long, val rating: Int, val correct: Boolean? = null, val text: String? = null,
    val mode: String? = null, val wpm: Int? = null, val fillers: Int? = null, val hit: Int? = null, val total: Int? = null,
)

@Serializable
data class BStory(val title: String, val s: String, val t: String, val a: String, val r: String, val comps: String, val updated: Long)

@Serializable
data class BMock(val startedAt: Long, val durationMs: Long, val score: Int, val report: String)

/** Everything worth keeping except audio recordings. */
@Serializable
data class Backup(
    val version: Int = 1,
    val createdAt: Long,
    val reviews: List<BReview>,
    val attempts: List<BAttempt>,
    val stories: List<BStory>,
    val mocks: List<BMock>,
)

class BackupRepository(private val db: AppDatabase) {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun export(now: Long = System.currentTimeMillis()): String = json.encodeToString(
        Backup.serializer(),
        Backup(
            createdAt = now,
            reviews = db.reviews().all().map { BReview(it.questionId, it.stability, it.difficulty, it.lastReviewAt, it.dueAt, it.reps, it.lapses) },
            attempts = db.attempts().all().map {
                BAttempt(it.questionId, it.answeredAt, it.rating, it.correct, it.answerText, it.inputMode, it.wordsPerMinute, it.fillerCount, it.keyPointsHit, it.keyPointsTotal)
            },
            stories = db.stories().all().map { BStory(it.title, it.situation, it.task, it.action, it.result, it.competencies, it.updatedAt) },
            mocks = db.mocks().all().map { BMock(it.startedAt, it.durationMs, it.score, it.report) },
        ),
    )

    /** Replaces progress, stories and mock history with the backup. Throws on invalid input. */
    suspend fun import(text: String) {
        val b = json.decodeFromString(Backup.serializer(), text)
        db.withTransaction {
            db.reviews().clear()
            db.attempts().clear()
            db.stories().clear()
            db.mocks().clear()
            b.reviews.forEach { db.reviews().upsert(ReviewEntity(it.q, it.s, it.d, it.last, it.due, it.reps, it.lapses)) }
            b.attempts.forEach {
                db.attempts().insert(AttemptEntity(0, it.q, it.at, it.rating, it.correct, it.text, it.mode, it.wpm, it.fillers, it.hit, it.total))
            }
            b.stories.forEach { db.stories().upsert(StarStoryEntity(0, it.title, it.s, it.t, it.a, it.r, it.comps, it.updated)) }
            b.mocks.forEach { db.mocks().insert(MockSessionEntity(0, it.startedAt, it.durationMs, it.score, it.report)) }
        }
    }
}
