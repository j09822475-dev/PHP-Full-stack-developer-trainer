package com.phptrainer.app.data.db

import android.content.Context
import androidx.room.Dao
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Index
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Upsert
import com.phptrainer.app.data.srs.MemoryState
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "reviews", indices = [Index("dueAt")])
data class ReviewEntity(
    @PrimaryKey val questionId: String,
    val stability: Double,
    val difficulty: Double,
    val lastReviewAt: Long,
    val dueAt: Long,
    val reps: Int,
    val lapses: Int,
) {
    fun toState() = MemoryState(stability, difficulty, lastReviewAt, dueAt, reps, lapses)

    companion object {
        fun from(questionId: String, s: MemoryState) =
            ReviewEntity(questionId, s.stability, s.difficulty, s.lastReviewAt, s.dueAt, s.reps, s.lapses)
    }
}

@Entity(tableName = "attempts", indices = [Index("answeredAt"), Index("questionId")])
data class AttemptEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val questionId: String,
    val answeredAt: Long,
    /** FSRS rating 1..4. */
    val rating: Int,
    /** For auto-checked types; null for self-assessed cards. */
    val correct: Boolean?,
    /** Typed answer for open questions, kept for later review. */
    val answerText: String? = null,
    /** "text" or "voice" for open questions. Added in v2. */
    val inputMode: String? = null,
    val wordsPerMinute: Int? = null,
    val fillerCount: Int? = null,
    /** Key points covered (as confirmed by the user) out of the total. */
    val keyPointsHit: Int? = null,
    val keyPointsTotal: Int? = null,
)

/** An audio recording made in the speaking studio. Added in v2. */
@Entity(tableName = "recordings", indices = [Index("promptId")])
data class RecordingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val promptId: String,
    val path: String,
    val createdAt: Long,
    val durationMs: Long,
)

@Dao
interface ReviewDao {
    @Query("SELECT * FROM reviews")
    fun observeAll(): Flow<List<ReviewEntity>>

    @Query("SELECT * FROM reviews")
    suspend fun all(): List<ReviewEntity>

    @Query("SELECT * FROM reviews WHERE questionId = :id")
    suspend fun get(id: String): ReviewEntity?

    @Upsert
    suspend fun upsert(entity: ReviewEntity)

    @Query("DELETE FROM reviews")
    suspend fun clear()
}

@Dao
interface AttemptDao {
    @Insert
    suspend fun insert(entity: AttemptEntity)

    @Query("SELECT * FROM attempts WHERE answeredAt >= :since ORDER BY answeredAt")
    fun observeSince(since: Long): Flow<List<AttemptEntity>>

    /** Number of questions whose very first attempt happened at or after [since]. */
    @Query("SELECT COUNT(*) FROM (SELECT MIN(answeredAt) AS firstAt FROM attempts GROUP BY questionId) WHERE firstAt >= :since")
    fun observeNewSince(since: Long): Flow<Int>

    @Query("SELECT answeredAt FROM attempts ORDER BY answeredAt DESC")
    fun observeTimestamps(): Flow<List<Long>>

    @Query("SELECT * FROM attempts WHERE wordsPerMinute IS NOT NULL ORDER BY answeredAt DESC LIMIT :limit")
    fun observeVoice(limit: Int): Flow<List<AttemptEntity>>

    @Query("SELECT * FROM attempts ORDER BY answeredAt")
    suspend fun all(): List<AttemptEntity>

    @Query("DELETE FROM attempts")
    suspend fun clear()
}

/** A personal STAR story (stage 3). Competencies are stored as comma-separated ids. */
@Entity(tableName = "star_stories")
data class StarStoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val situation: String,
    val task: String,
    val action: String,
    val result: String,
    val competencies: String,
    val updatedAt: Long,
)

@Dao
interface StarStoryDao {
    @Query("SELECT * FROM star_stories ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<StarStoryEntity>>

    @Query("SELECT * FROM star_stories WHERE id = :id")
    suspend fun get(id: Long): StarStoryEntity?

    @Upsert
    suspend fun upsert(entity: StarStoryEntity): Long

    @Query("DELETE FROM star_stories WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM star_stories")
    suspend fun all(): List<StarStoryEntity>

    @Query("DELETE FROM star_stories")
    suspend fun clear()
}

/** A finished mock interview; [report] is a serialized MockReport. Added in v4. */
@Entity(tableName = "mock_sessions")
data class MockSessionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val startedAt: Long,
    val durationMs: Long,
    val score: Int,
    val report: String,
)

@Dao
interface MockDao {
    @Query("SELECT * FROM mock_sessions ORDER BY startedAt DESC")
    fun observeAll(): Flow<List<MockSessionEntity>>

    @Insert
    suspend fun insert(entity: MockSessionEntity): Long

    @Query("SELECT * FROM mock_sessions")
    suspend fun all(): List<MockSessionEntity>

    @Query("DELETE FROM mock_sessions")
    suspend fun clear()
}

@Dao
interface RecordingDao {
    @Query("SELECT * FROM recordings ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RecordingEntity>>

    @Insert
    suspend fun insert(entity: RecordingEntity): Long

    @Query("DELETE FROM recordings WHERE id = :id")
    suspend fun delete(id: Long)
}

@Database(
    entities = [ReviewEntity::class, AttemptEntity::class, RecordingEntity::class, StarStoryEntity::class, MockSessionEntity::class],
    version = 4,
    exportSchema = true,
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4)],
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun reviews(): ReviewDao
    abstract fun attempts(): AttemptDao
    abstract fun recordings(): RecordingDao
    abstract fun stories(): StarStoryDao
    abstract fun mocks(): MockDao

    companion object {
        fun create(context: Context): AppDatabase =
            Room.databaseBuilder(context, AppDatabase::class.java, "trainer.db").build()
    }
}
