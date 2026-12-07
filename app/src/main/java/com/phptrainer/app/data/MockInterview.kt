package com.phptrainer.app.data

import com.phptrainer.app.data.content.Area
import com.phptrainer.app.data.content.ContentBank
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.srs.Rating
import com.phptrainer.app.data.star.competencies
import kotlinx.serialization.Serializable
import kotlin.random.Random

enum class RoundKind(val limitMs: Long) {
    INTRO(5 * 60_000L),
    TECHNICAL(25 * 60_000L),
    SYSTEM_DESIGN(20 * 60_000L),
    BEHAVIORAL(12 * 60_000L),
}

data class MockRound(val kind: RoundKind, val questions: List<Question>)

/** Builds a realistic senior interview: intro, technical, system design, behavioural. */
object MockPlanner {
    fun plan(bank: ContentBank, random: Random = Random.Default): List<MockRound> {
        val qs = bank.questions
        val areaOf = bank.topics.associate { it.id to it.area }
        fun pick(n: Int, filter: (Question) -> Boolean) = qs.filter(filter).shuffled(random).take(n)

        val intro = qs.filter { it.id == "eng-001" }.ifEmpty { pick(1) { areaOf[it.topicId] == Area.ENGLISH && it.type == QuestionType.CARD } }
        val tech = buildList {
            addAll(pick(2) { areaOf[it.topicId] == Area.TECH && it.type == QuestionType.CARD })
            addAll(pick(1) { it.type == QuestionType.CODE_REVIEW || it.type == QuestionType.FIND_BUG })
            addAll(pick(1) { it.type == QuestionType.CODE_OUTPUT || (it.type == QuestionType.QUIZ && areaOf[it.topicId] == Area.TECH) })
        }
        val design = pick(1) { it.type == QuestionType.SYSTEM_DESIGN }
        val behavioral = pick(2) { it.type == QuestionType.CARD && it.competencies.isNotEmpty() && areaOf[it.topicId] == Area.SOFT }
        return listOf(
            MockRound(RoundKind.INTRO, intro),
            MockRound(RoundKind.TECHNICAL, tech),
            MockRound(RoundKind.SYSTEM_DESIGN, design),
            MockRound(RoundKind.BEHAVIORAL, behavioral),
        ).filter { it.questions.isNotEmpty() }
    }
}

@Serializable
data class MockAnswer(val questionId: String, val rating: Int)

@Serializable
data class RoundResult(val kind: String, val usedMs: Long, val limitMs: Long, val answers: List<MockAnswer>) {
    /** 0..100: AGAIN = 0, HARD = 33, GOOD = 67, EASY = 100. */
    val score: Int get() = if (answers.isEmpty()) 0 else answers.sumOf { (it.rating - 1) * 100 / 3 } / answers.size
    val overTime: Boolean get() = usedMs > limitMs
}

@Serializable
data class MockReport(val startedAt: Long, val rounds: List<RoundResult>) {
    val score: Int get() {
        val all = rounds.flatMap { it.answers }
        return if (all.isEmpty()) 0 else all.sumOf { (it.rating - 1) * 100 / 3 } / all.size
    }
    val durationMs: Long get() = rounds.sumOf { it.usedMs }
    /** Questions rated Again or Hard: what to review next. */
    val weak: List<String> get() = rounds.flatMap { it.answers }.filter { it.rating <= Rating.HARD.value }.map { it.questionId }
}
