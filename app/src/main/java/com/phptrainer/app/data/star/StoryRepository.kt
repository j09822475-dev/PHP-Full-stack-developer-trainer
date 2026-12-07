package com.phptrainer.app.data.star

import com.phptrainer.app.data.db.StarStoryDao
import com.phptrainer.app.data.db.StarStoryEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class StoryRepository(private val dao: StarStoryDao) {
    val stories: Flow<List<StarStory>> = dao.observeAll().map { list -> list.map { it.toStory() } }

    suspend fun get(id: Long): StarStory? = dao.get(id)?.toStory()

    /** Saves the story and returns its id. */
    suspend fun save(story: StarStory, now: Long = System.currentTimeMillis()): Long {
        val entity = StarStoryEntity(
            id = story.id,
            title = story.title.trim(),
            situation = story.situation.trim(),
            task = story.task.trim(),
            action = story.action.trim(),
            result = story.result.trim(),
            competencies = Competency.format(story.competencies),
            updatedAt = now,
        )
        val id = dao.upsert(entity)
        // @Upsert returns -1 when it updated an existing row.
        return if (id == -1L) story.id else id
    }

    suspend fun delete(id: Long) = dao.delete(id)

    private fun StarStoryEntity.toStory() =
        StarStory(id, title, situation, task, action, result, Competency.parse(competencies), updatedAt)
}
