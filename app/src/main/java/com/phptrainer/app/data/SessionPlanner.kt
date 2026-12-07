package com.phptrainer.app.data

import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.srs.MemoryState
import kotlin.random.Random

/** Pure functions that decide which questions go into a session. */
object SessionPlanner {

    fun dueQuestions(questions: List<Question>, reviews: Map<String, MemoryState>, now: Long): List<Question> =
        questions.filter { q -> reviews[q.id]?.let { it.dueAt <= now } == true }
            .sortedBy { reviews.getValue(it.id).dueAt }

    /** Unseen questions, shuffled within each topic (so types vary) and interleaved across topics. */
    fun newQuestions(
        questions: List<Question>,
        reviews: Map<String, MemoryState>,
        random: Random = Random.Default,
    ): List<Question> = interleaveByTopic(questions.filter { it.id !in reviews }.shuffled(random))

    /** Daily session: everything due (oldest first), then up to [newAllowed] unseen questions. */
    fun daily(
        questions: List<Question>,
        reviews: Map<String, MemoryState>,
        now: Long,
        newAllowed: Int,
        size: Int,
        random: Random = Random.Default,
    ): List<Question> {
        val due = dueQuestions(questions, reviews, now).take(size)
        val fresh = newQuestions(questions, reviews, random).take(minOf(newAllowed.coerceAtLeast(0), size - due.size))
        return mix(due, fresh, random)
    }

    /**
     * Topic practice ignores the daily cap: due first, then unseen, then the
     * already-learned questions that are closest to being forgotten.
     */
    fun topic(
        questions: List<Question>,
        reviews: Map<String, MemoryState>,
        now: Long,
        size: Int,
        random: Random = Random.Default,
    ): List<Question> {
        val due = dueQuestions(questions, reviews, now)
        val fresh = questions.filter { it.id !in reviews }
        val rest = questions.filter { q -> reviews[q.id]?.let { it.dueAt > now } == true }
            .sortedBy { reviews.getValue(it.id).dueAt }
        val picked = (due + fresh.shuffled(random) + rest).take(size)
        return picked.shuffled(random)
    }

    /** Round-robin across topics so a session never becomes 10 Laravel questions in a row. */
    fun interleaveByTopic(questions: List<Question>): List<Question> {
        val groups = questions.groupBy { it.topicId }.values.map { ArrayDeque(it) }
        val out = ArrayList<Question>(questions.size)
        while (groups.any { it.isNotEmpty() }) {
            groups.forEach { g -> g.removeFirstOrNull()?.let(out::add) }
        }
        return out
    }

    private fun mix(due: List<Question>, fresh: List<Question>, random: Random): List<Question> {
        if (fresh.isEmpty()) return due
        if (due.isEmpty()) return fresh
        val out = due.toMutableList()
        fresh.forEach { out.add(random.nextInt(out.size + 1), it) }
        return out
    }
}
