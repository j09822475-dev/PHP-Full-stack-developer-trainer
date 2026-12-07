package com.phptrainer.app

import com.phptrainer.app.data.answer.FluencyAnalyzer
import com.phptrainer.app.data.answer.FluencyReport
import com.phptrainer.app.data.answer.KeyPointMatcher
import com.phptrainer.app.data.content.ContentParser
import com.phptrainer.app.data.content.KeyPoint
import com.phptrainer.app.data.content.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import com.phptrainer.app.data.srs.Rating
import com.phptrainer.app.ui.session.SessionViewModel
import org.junit.Test
import java.io.File

class AnswerAnalysisTest {

    private val points = listOf(
        KeyPoint("Eager loading with with() and load()"),
        KeyPoint("preventLazyLoading in non-production"),
        KeyPoint("Cursor pagination", match = listOf("keyset")),
    )

    @Test
    fun coversPointsByWords() {
        val r = KeyPointMatcher.match(
            "You fix it by eager loading relations using with(), and enable preventLazyLoading locally.",
            points,
        )
        assertEquals(setOf(0, 1), r.covered)
    }

    @Test
    fun explicitMatchPhraseCounts() {
        val r = KeyPointMatcher.match("I would switch to keyset pagination", points)
        assertTrue(2 in r.covered)
    }

    @Test
    fun emptyAnswerCoversNothing() {
        assertTrue(KeyPointMatcher.match("", points).covered.isEmpty())
    }

    @Test
    fun stemmingMatchesWordForms() {
        assertEquals(KeyPointMatcher.stem("queues"), KeyPointMatcher.stem("queue"))
        assertEquals(KeyPointMatcher.stem("retries"), KeyPointMatcher.stem("retry"))
        assertEquals(KeyPointMatcher.stem("indexing"), KeyPointMatcher.stem("index"))
    }

    @Test
    fun fluencyCountsFillersAndPace() {
        val r = FluencyAnalyzer.analyze(
            "Um so basically I would, you know, use a queue and uh retry the job",
            speakingMs = 6_000,
            longPauses = 1,
        )
        assertEquals(15, r.words)
        assertEquals(150, r.wordsPerMinute)
        assertEquals(4, r.fillerCount)
        assertEquals(1, r.fillers["you know"])
        assertEquals(FluencyReport.Pace.GOOD, r.pace)
    }

    @Test
    fun tooShortRecordingHasNoPace() {
        assertEquals(FluencyReport.Pace.UNKNOWN, FluencyAnalyzer.analyze("Hello", 1_000, 0).pace)
    }

    /**
     * Quality gate for content: a question's own reference answer must be recognised as
     * covering most of its key points, otherwise the auto-check would frustrate users.
     */
    @Test
    fun referenceAnswersCoverTheirKeyPoints() {
        val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
        val weak = mutableListOf<String>()
        var total = 0
        var covered = 0
        dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
            .forEach { f ->
                ContentParser.parseTopicFile(f.readText()).questions
                    .filter { it.type == QuestionType.CARD && it.answer != null }
                    .forEach { q ->
                        val r = KeyPointMatcher.match(q.answer!!.en, q.keyPoints)
                        total += r.checkable.size
                        covered += r.covered.size
                        q.keyPoints.forEachIndexed { i, kp ->
                            if (i in r.checkable && i !in r.covered) weak += "${q.id}: \"${kp.en}\" (${"%.2f".format(r.scores[i])})"
                        }
                    }
            }
        val ratio = covered.toDouble() / total
        println("Reference answers cover %.1f%% of key points; not covered:\n%s".format(ratio * 100, weak.joinToString("\n")))
        assertTrue("coverage ${ratio * 100}%:\n" + weak.joinToString("\n"), weak.isEmpty())
    }

    @Test
    fun manualPointsAreNeverAutoTicked() {
        val pts = listOf(KeyPoint("Explain the queue"), KeyPoint("Keep it short", match = listOf("queue"), manual = true))
        val r = KeyPointMatcher.match("I would explain the queue", pts)
        assertEquals(setOf(0), r.covered)
        assertEquals(setOf(0), r.checkable)
        assertEquals(1.0, r.ratio, 0.001)
    }

    @Test
    fun suggestionFollowsCoverage() {
        assertEquals(Rating.AGAIN, SessionViewModel.suggest(0.0))
        assertEquals(Rating.HARD, SessionViewModel.suggest(0.5))
        assertEquals(Rating.GOOD, SessionViewModel.suggest(0.8))
        assertEquals(Rating.EASY, SessionViewModel.suggest(1.0))
    }
}
