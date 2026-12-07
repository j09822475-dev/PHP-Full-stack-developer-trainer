package com.phptrainer.app.data.answer

import com.phptrainer.app.data.content.ReviewIssue

/** Scores a code review: which reference issues were found and which marked lines are not issues. */
object ReviewScorer {
    data class Result(
        val found: Set<Int>,
        val falsePositives: Set<Int>,
        /** Share of issue weight found (critical = 3, major = 2, minor = 1). */
        val ratio: Double,
    )

    fun score(issues: List<ReviewIssue>, marked: Set<Int>): Result {
        val found = issues.indices.filter { i -> issues[i].lines.any { it in marked } }.toSet()
        val issueLines = issues.flatMap { it.lines }.toSet()
        val total = issues.sumOf { it.severity.weight }
        val got = found.sumOf { issues[it].severity.weight }
        return Result(found, marked - issueLines, if (total == 0) 0.0 else got.toDouble() / total)
    }
}
