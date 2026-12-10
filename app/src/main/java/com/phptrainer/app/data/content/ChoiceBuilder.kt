package com.phptrainer.app.data.content

import kotlin.random.Random

/** An open card turned into "select all true statements". */
data class ChoiceCard(
    val options: List<LocalizedText>,
    /** Indexes into [options] that are true. */
    val correct: Set<Int>,
    /** For each true option, the index of its key point in [Question.keyPoints]. */
    val keyPointOf: Map<Int, Int>,
)

object ChoiceBuilder {
    const val MAX_TRUE = 3
    const val MAX_FALSE = 2

    /**
     * True statements are key points of the reference answer. False ones are the card's own
     * [Question.distractors]; when there are too few, key points of other cards in the same
     * topic fill the gap. Returns null when the card has nothing to choose from.
     */
    fun build(question: Question, sameTopic: List<Question>, random: Random = Random.Default): ChoiceCard? {
        val candidates = question.keyPoints.withIndex().filter { !it.value.manual }
        if (candidates.isEmpty()) return null
        val truths = candidates.shuffled(random).take(MAX_TRUE)

        val own = question.distractors.shuffled(random)
        val falses = if (own.size >= MAX_FALSE) {
            own.take(MAX_FALSE)
        } else {
            val ownKeys = question.keyPoints.map { it.en }.toSet()
            val borrowed = sameTopic.asSequence()
                .filter { it.id != question.id && it.type == QuestionType.CARD }
                .flatMap { it.keyPoints.asSequence() }
                .filter { !it.manual && it.en !in ownKeys }
                .map { it.text }
                .toList()
                .shuffled(random)
            (own + borrowed).take(MAX_FALSE)
        }
        if (falses.isEmpty()) return null

        val all = truths.map { it.value.text to it.index } + falses.map { it to -1 }
        val order = all.indices.shuffled(random)
        val options = order.map { all[it].first }
        val correct = order.withIndex().filter { all[it.value].second >= 0 }.map { it.index }.toSet()
        val keyPointOf = order.withIndex()
            .filter { all[it.value].second >= 0 }
            .associate { it.index to all[it.value].second }
        return ChoiceCard(options, correct, keyPointOf)
    }
}
