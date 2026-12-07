package com.phptrainer.app.data.answer

import com.phptrainer.app.data.content.KeyPoint

/**
 * Offline check of a free-form answer (typed or transcribed) against a question's key points.
 *
 * A key point counts as covered when either one of its explicit `match` phrases occurs in the
 * answer, or at least half of its significant words (after light stemming) occur in it.
 * It is deliberately forgiving: the user confirms or corrects the result.
 */
object KeyPointMatcher {

    data class Result(val covered: Set<Int>, val scores: List<Double>, val checkable: Set<Int>) {
        val ratio: Double get() = if (checkable.isEmpty()) 0.0 else covered.size.toDouble() / checkable.size
    }

    private const val THRESHOLD = 0.5

    private val STOPWORDS = setOf(
        "a", "an", "the", "and", "or", "of", "to", "in", "on", "for", "with", "by", "at", "as", "is", "are", "be",
        "it", "its", "this", "that", "these", "those", "not", "no", "via", "from", "into", "than", "then", "only",
        "use", "using", "used", "your", "you", "we", "our", "they", "their", "what", "when", "how", "why", "can",
        "do", "does", "per", "e", "g", "eg", "etc", "vs", "also", "all", "each", "every", "one", "own", "more",
        "most", "less", "very", "so", "if", "but", "should", "must", "may", "will", "would", "has", "have", "non",
    )

    fun match(answer: String, keyPoints: List<KeyPoint>): Result {
        val normalizedAnswer = " " + normalize(answer) + " "
        val answerStems = tokens(answer).map(::stem).toSet()
        val scores = keyPoints.map { kp ->
            val explicit = kp.match.any { phrase ->
                val p = normalize(phrase)
                p.isNotBlank() && normalizedAnswer.contains(" $p ")
            }
            if (kp.manual) {
                0.0
            } else if (explicit) {
                1.0
            } else {
                val words = significant(kp.en)
                if (words.isEmpty()) 0.0 else words.count { it in answerStems }.toDouble() / words.size
            }
        }
        val checkable = keyPoints.indices.filter { !keyPoints[it].manual }.toSet()
        return Result(checkable.filter { scores[it] >= THRESHOLD }.toSet(), scores, checkable)
    }

    internal fun normalize(text: String): String =
        text.lowercase().replace(Regex("[^a-z0-9+#]+"), " ").trim().replace(Regex(" +"), " ")

    internal fun tokens(text: String): List<String> = normalize(text).split(' ').filter { it.isNotBlank() }

    internal fun significant(text: String): Set<String> =
        tokens(text).filter { it !in STOPWORDS && (it.length > 1 || it.any(Char::isDigit)) }.map(::stem).toSet()

    /** Very small English stemmer: enough to match "queues"/"queued"/"queue". */
    internal fun stem(word: String): String {
        if (word.length <= 3) return word
        return when {
            word.endsWith("ies") && word.length > 4 -> word.dropLast(3) + "y"
            word.endsWith("ing") && word.length > 5 -> word.dropLast(3)
            word.endsWith("ed") && word.length > 4 -> word.dropLast(2)
            word.endsWith("es") && word.length > 4 -> word.dropLast(2)
            word.endsWith("s") && !word.endsWith("ss") -> word.dropLast(1)
            else -> word
        }.trimEnd('e')
    }
}
