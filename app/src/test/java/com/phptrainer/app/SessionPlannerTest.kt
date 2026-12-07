package com.phptrainer.app

import com.phptrainer.app.data.ProgressRepository
import com.phptrainer.app.data.SessionPlanner
import com.phptrainer.app.data.content.LocalizedText
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.srs.MemoryState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import kotlin.random.Random

class SessionPlannerTest {
    private fun q(id: String, topic: String) =
        Question(id = id, type = QuestionType.CARD, prompt = LocalizedText(id)).also { it.topicId = topic }

    private fun state(due: Long) = MemoryState(1.0, 5.0, 0, due, 1, 0)

    private val questions = listOf(
        q("a1", "a"), q("a2", "a"), q("a3", "a"),
        q("b1", "b"), q("b2", "b"),
    )

    @Test
    fun interleavesTopics() {
        val ids = SessionPlanner.interleaveByTopic(questions).map { it.id }
        assertEquals(listOf("a1", "b1", "a2", "b2", "a3"), ids)
    }

    @Test
    fun dailyTakesDueThenLimitedNew() {
        val reviews = mapOf("a1" to state(50), "b1" to state(10), "a2" to state(999))
        val plan = SessionPlanner.daily(questions, reviews, now = 100, newAllowed = 1, size = 10, random = Random(1))
        val ids = plan.map { it.id }.toSet()
        assertEquals(3, plan.size)
        assertTrue(ids.containsAll(listOf("a1", "b1")))
        assertTrue("a2" !in ids)
    }

    @Test
    fun dailyRespectsSessionSize() {
        val plan = SessionPlanner.daily(questions, emptyMap(), now = 0, newAllowed = 100, size = 2)
        assertEquals(2, plan.size)
    }

    @Test
    fun negativeNewAllowanceMeansNoNew() {
        val plan = SessionPlanner.daily(questions, emptyMap(), now = 0, newAllowed = -3, size = 10)
        assertTrue(plan.isEmpty())
    }

    @Test
    fun topicPracticeAlwaysHasQuestions() {
        val reviews = questions.associate { it.id to state(1_000) }
        val plan = SessionPlanner.topic(questions, reviews, now = 0, size = 3)
        assertEquals(3, plan.size)
    }

    @Test
    fun streakCountsConsecutiveDays() {
        val today = LocalDate.of(2026, 12, 7)
        val days = setOf(today, today.minusDays(1), today.minusDays(2), today.minusDays(4))
        assertEquals(3, ProgressRepository.streak(days, today))
        assertEquals(2, ProgressRepository.streak(setOf(today.minusDays(1), today.minusDays(2)), today))
        assertEquals(0, ProgressRepository.streak(setOf(today.minusDays(3)), today))
    }
}
