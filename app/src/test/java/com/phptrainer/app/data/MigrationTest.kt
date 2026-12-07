package com.phptrainer.app.data

import android.database.sqlite.SQLiteDatabase
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.phptrainer.app.data.db.AppDatabase
import com.phptrainer.app.data.db.RecordingEntity
import com.phptrainer.app.data.db.StarStoryEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

/**
 * Builds a version-1 database from the exported schema (app/schemas/.../1.json), fills it with data,
 * then opens it with the current Room database to make sure the auto-migration keeps user progress.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MigrationTest {

    @Test
    fun migratesFromV1KeepingProgress() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val name = "migration-test.db"
        context.deleteDatabase(name)
        val schemaDir = listOf(File("schemas"), File("app/schemas")).first { it.isDirectory }
        val schema = Json.parseToJsonElement(
            File(schemaDir, "${AppDatabase::class.qualifiedName}/1.json").readText(),
        ).jsonObject["database"]!!.jsonObject

        SQLiteDatabase.openOrCreateDatabase(context.getDatabasePath(name).apply { parentFile?.mkdirs() }, null).use { db ->
            schema["entities"]!!.jsonArray.forEach { e ->
                val entity = e.jsonObject
                val table = entity["tableName"]!!.jsonPrimitive.content
                db.execSQL(entity["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                entity["indices"]?.jsonArray?.forEach { i ->
                    db.execSQL(i.jsonObject["createSql"]!!.jsonPrimitive.content.replace("\${TABLE_NAME}", table))
                }
            }
            schema["setupQueries"]!!.jsonArray.forEach { db.execSQL(it.jsonPrimitive.content) }
            db.execSQL(
                "INSERT INTO reviews VALUES ('php-001', 3.2, 5.1, 1000, 2000, 2, 0)",
            )
            db.execSQL(
                "INSERT INTO attempts (questionId, answeredAt, rating, correct, answerText) VALUES ('php-001', 1000, 3, NULL, 'old answer')",
            )
            db.version = 1
        }

        val room = Room.databaseBuilder(context, AppDatabase::class.java, name)
            .allowMainThreadQueries()
            .build()
        try {
            val review = room.reviews().get("php-001")!!
            assertEquals(3.2, review.stability, 1e-9)
            val attempt = room.attempts().observeSince(0).first().single()
            assertEquals("old answer", attempt.answerText)
            assertNull(attempt.inputMode)
            assertNull(attempt.wordsPerMinute)

            room.recordings().insert(RecordingEntity(promptId = "eng-001", path = "/x.m4a", createdAt = 1, durationMs = 5000))
            assertEquals(1, room.recordings().observeAll().first().size)

            // v3: STAR stories
            room.stories().upsert(
                StarStoryEntity(title = "t", situation = "s", task = "k", action = "a", result = "r", competencies = "conflict", updatedAt = 1),
            )
            assertEquals("conflict", room.stories().observeAll().first().single().competencies)
        } finally {
            room.close()
            context.deleteDatabase(name)
        }
    }
}
