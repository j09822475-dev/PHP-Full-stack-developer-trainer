package com.phptrainer.app

import com.phptrainer.app.data.content.ContentParser
import com.phptrainer.app.data.content.LocalizedText
import com.phptrainer.app.data.content.QuestionType
import com.phptrainer.app.data.content.TopicFile
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.File

/**
 * Validates every JSON file in `assets/content`. Runs in CI so a broken
 * question never reaches the app.
 */
class ContentValidationTest {
    private val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
    private val files = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!.sortedBy { it.name }
    private val topicFiles: List<Pair<String, TopicFile>> = files.map { f ->
        f.name to try {
            ContentParser.parseTopicFile(f.readText())
        } catch (e: Exception) {
            throw AssertionError("${f.name}: ${e.message}", e)
        }
    }

    private fun LocalizedText.complete() = en.isNotBlank() && !ru.isNullOrBlank()

    @Test
    fun openCardsHaveDistractors() {
        val problems = topicFiles.flatMap { (_, tf) -> tf.questions }
            .filter { it.type == QuestionType.CARD }
            .flatMap { q ->
                val keys = q.keyPoints.map { it.en }.toSet()
                buildList {
                    if (q.distractors.size < 2) add("${q.id}: fewer than 2 distractors")
                    q.distractors.forEach { d ->
                        if (!d.complete()) add("${q.id}: untranslated distractor '${d.en}'")
                        if (d.en in keys) add("${q.id}: distractor equals a key point '${d.en}'")
                    }
                }
            }
        assertTrue(problems.joinToString("\n"), problems.isEmpty())
    }

    @Test
    fun tipsParse() {
        val tips = ContentParser.parseTips(File(dir, "tips.json").readText()).tips
        assertTrue(tips.isNotEmpty())
        tips.forEach { assertTrue("tip without ru: ${it.text.en}", it.text.complete()) }
    }

    @Test
    fun phrasesParse() {
        val categories = ContentParser.parsePhrases(File(dir, "phrases.json").readText()).categories
        val phrases = categories.flatMap { it.phrases }
        assertTrue("expected at least 50 phrases, got ${phrases.size}", phrases.size >= 50)
        categories.forEach { assertTrue("category ${it.id} needs en+ru title", it.title.complete()) }
        phrases.forEach {
            assertTrue("phrase needs en+ru: ${it.en}", it.en.isNotBlank() && it.ru.isNotBlank())
            it.note?.let { n -> assertTrue("note needs en+ru: ${it.en}", n.complete()) }
        }
        val dupes = phrases.groupBy { it.en }.filterValues { it.size > 1 }.keys
        assertTrue("duplicate phrases: $dupes", dupes.isEmpty())
        val ids = categories.map { it.id }
        assertTrue("duplicate category ids", ids.size == ids.toSet().size)
    }

    @Test
    fun idsAreUnique() {
        val topicIds = topicFiles.map { it.second.topic.id }
        assertTrue("duplicate topic ids", topicIds.size == topicIds.toSet().size)
        val ids = topicFiles.flatMap { it.second.questions.map { q -> q.id } }
        val dupes = ids.groupBy { it }.filterValues { it.size > 1 }.keys
        assertTrue("duplicate question ids: $dupes", dupes.isEmpty())
    }

    @Test
    fun everyQuestionIsComplete() {
        val problems = mutableListOf<String>()
        for ((file, tf) in topicFiles) {
            if (!tf.topic.title.complete()) problems += "$file: topic title needs en+ru"
            for (q in tf.questions) {
                val where = "$file/${q.id}"
                fun check(ok: Boolean, msg: String) { if (!ok) problems += "$where: $msg" }

                check(q.prompt.complete(), "prompt needs en+ru")
                check(q.keyPoints.all { it.text.complete() }, "key points need en+ru")
                q.explanation?.let { check(it.complete(), "explanation needs en+ru") }
                when (q.type) {
                    QuestionType.CARD -> {
                        check(q.answer?.complete() == true, "card needs answer en+ru")
                        check(q.keyPoints.size >= 2, "card needs at least 2 key points")
                    }
                    QuestionType.QUIZ, QuestionType.CODE_OUTPUT -> {
                        check(q.options.size >= 2, "needs 2+ options")
                        check(q.correct.isNotEmpty(), "needs a correct option")
                        check(q.correct.all { it in q.options.indices }, "correct index out of range")
                        check(q.correct.size == q.correct.toSet().size, "duplicate correct index")
                        check(q.explanation != null, "needs explanation")
                        check(q.options.map { it.en }.toSet().size == q.options.size, "duplicate options")
                        if (q.type == QuestionType.CODE_OUTPUT) check(q.code != null, "code_output needs code")
                    }
                    QuestionType.FIND_BUG -> {
                        val lines = q.code?.trimEnd('\n')?.split('\n')?.size ?: 0
                        check(lines > 0, "find_bug needs code")
                        check(q.bugLines.isNotEmpty(), "find_bug needs bugLines")
                        check(q.bugLines.all { it in 1..lines }, "bugLines out of range (1..$lines)")
                        check(q.explanation != null, "needs explanation")
                    }
                    QuestionType.CODE_REVIEW -> {
                        val lines = q.code?.trimEnd('\n')?.split('\n')?.size ?: 0
                        check(lines > 0, "code_review needs code")
                        check(q.issues.size >= 2, "code_review needs 2+ issues")
                        check(q.issues.all { i -> i.lines.isNotEmpty() && i.lines.all { it in 1..lines } }, "issue lines out of range (1..$lines)")
                        check(q.issues.all { it.text.complete() }, "issues need en+ru")
                        check(q.explanation != null, "needs explanation")
                    }
                    QuestionType.SYSTEM_DESIGN -> {
                        check(q.steps.size >= 4, "system_design needs 4+ steps")
                        q.steps.forEachIndexed { i, st ->
                            check(st.title.complete() && st.hint.complete() && st.reference.complete(), "step ${i + 1} needs en+ru")
                            check(st.keyPoints.isNotEmpty(), "step ${i + 1} needs key points")
                            check(st.keyPoints.all { it.text.complete() }, "step ${i + 1} key points need en+ru")
                        }
                    }
                }
            }
        }
        if (problems.isNotEmpty()) fail(problems.joinToString("\n"))
    }

    @Test
    fun bankHasEnoughQuestions() {
        val total = topicFiles.sumOf { it.second.questions.size }
        assertTrue("only $total questions", total >= MIN_QUESTIONS)
    }

    companion object {
        const val MIN_QUESTIONS = 150
    }
}
