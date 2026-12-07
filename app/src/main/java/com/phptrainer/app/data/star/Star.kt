package com.phptrainer.app.data.star

import com.phptrainer.app.data.answer.KeyPointMatcher
import com.phptrainer.app.data.content.Question

/** Competencies behavioural interviews probe. Questions carry them as `comp:<id>` tags. */
enum class Competency(val id: String) {
    OWNERSHIP("ownership"),
    CONFLICT("conflict"),
    MENTORING("mentoring"),
    FAILURE("failure"),
    DEADLINE("deadline"),
    INFLUENCE("influence"),
    STAKEHOLDERS("stakeholders"),
    TECH_DECISION("tech_decision"),
    LEGACY("legacy"),
    PROCESS("process"),
    REMOTE("remote"),
    ;

    companion object {
        private val byId = entries.associateBy { it.id }
        fun fromId(id: String): Competency? = byId[id]

        fun parse(csv: String): Set<Competency> =
            csv.split(',').mapNotNull { fromId(it.trim()) }.toSet()

        fun format(set: Set<Competency>): String = set.sortedBy { it.ordinal }.joinToString(",") { it.id }
    }
}

/** Competencies a question asks about, from its `comp:` tags. */
val Question.competencies: Set<Competency>
    get() = tags.filter { it.startsWith("comp:") }.mapNotNull { Competency.fromId(it.removePrefix("comp:")) }.toSet()

data class StarStory(
    val id: Long = 0,
    val title: String = "",
    val situation: String = "",
    val task: String = "",
    val action: String = "",
    val result: String = "",
    val competencies: Set<Competency> = emptySet(),
    val updatedAt: Long = 0,
) {
    val fullText: String get() = listOf(situation, task, action, result).filter { it.isNotBlank() }.joinToString(" ")
}

enum class StarHint {
    MISSING_SITUATION,
    MISSING_TASK,
    MISSING_ACTION,
    MISSING_RESULT,
    /** No number in the result: interviewers want measurable impact. */
    RESULT_NOT_MEASURABLE,
    /** More "we" than "I" in the action part: the interviewer can't see your contribution. */
    TOO_MUCH_WE,
    /** Situation + task longer than action: the story spends its time on context. */
    TOO_MUCH_CONTEXT,
    TOO_SHORT,
    TOO_LONG,
    NO_COMPETENCY,
}

data class StarReport(val words: Int, val seconds: Int, val hints: List<StarHint>) {
    val ready: Boolean get() = hints.isEmpty()
}

/** Offline checks for a STAR story, based on common interview advice. */
object StarAnalyzer {
    /** Calm interview pace, words per minute. */
    const val WPM = 130
    const val MIN_SECONDS = 60
    const val MAX_SECONDS = 180

    private fun words(text: String) = KeyPointMatcher.tokens(text).size

    private fun count(text: String, word: String) = KeyPointMatcher.tokens(text).count { it == word }

    fun analyze(story: StarStory): StarReport {
        val hints = mutableListOf<StarHint>()
        if (story.situation.isBlank()) hints += StarHint.MISSING_SITUATION
        if (story.task.isBlank()) hints += StarHint.MISSING_TASK
        if (story.action.isBlank()) hints += StarHint.MISSING_ACTION
        if (story.result.isBlank()) hints += StarHint.MISSING_RESULT
        if (story.result.isNotBlank() && story.result.none(Char::isDigit)) hints += StarHint.RESULT_NOT_MEASURABLE
        val we = count(story.action, "we") + count(story.action, "our") + count(story.action, "us")
        val i = count(story.action, "i") + count(story.action, "my") + count(story.action, "me")
        if (story.action.isNotBlank() && we > i) hints += StarHint.TOO_MUCH_WE
        val context = words(story.situation) + words(story.task)
        val action = words(story.action)
        if (action > 0 && context > action) hints += StarHint.TOO_MUCH_CONTEXT
        val total = words(story.fullText)
        val seconds = total * 60 / WPM
        if (total > 0 && seconds < MIN_SECONDS) hints += StarHint.TOO_SHORT
        if (seconds > MAX_SECONDS) hints += StarHint.TOO_LONG
        if (story.competencies.isEmpty()) hints += StarHint.NO_COMPETENCY
        return StarReport(total, seconds, hints)
    }

    /** Stories that fit a question: sharing at least one competency, best overlap first. */
    fun storiesFor(question: Question, stories: List<StarStory>): List<StarStory> {
        val wanted = question.competencies
        if (wanted.isEmpty()) return emptyList()
        return stories
            .map { it to (it.competencies intersect wanted).size }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
