package com.phptrainer.app.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.db.StarStoryEntity
import com.phptrainer.app.data.srs.Rating
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackupTest {
    private fun db() = Room.inMemoryDatabaseBuilder(ApplicationProvider.getApplicationContext(), AppDatabase::class.java)
        .allowMainThreadQueries().build()

    @Test
    fun exportThenImportRestoresEverything() = runBlocking {
        val source = db()
        ProgressRepository(source).record("php-001", Rating.GOOD, null, "answer", now = 1_000)
        source.stories().upsert(StarStoryEntity(title = "t", situation = "s", task = "k", action = "a", result = "r", competencies = "conflict", updatedAt = 1))
        val text = BackupRepository(source).export()

        val target = db()
        ProgressRepository(target).record("other", Rating.AGAIN, null, null, now = 5)
        BackupRepository(target).import(text)

        assertEquals(listOf("php-001"), target.reviews().all().map { it.questionId })
        assertEquals("answer", target.attempts().all().single().answerText)
        assertEquals("conflict", target.stories().observeAll().first().single().competencies)
        source.close()
        target.close()
    }
}
