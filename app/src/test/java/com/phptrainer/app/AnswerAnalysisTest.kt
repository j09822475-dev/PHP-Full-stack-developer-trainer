package com.phptrainer.app

import com.phptrainer.app.data.answer.FluencyAnalyzer
import com.phptrainer.app.data.answer.FluencyReport
import com.phptrainer.app.data.answer.KeyPointMatcher
import com.phptrainer.app.data.content.ContentParser
import com.phptrainer.app.data.answer.ReviewScorer
import com.phptrainer.app.data.content.KeyPoint
import com.phptrainer.app.data.content.Question
import com.phptrainer.app.data.star.Competency
import com.phptrainer.app.data.star.StarAnalyzer
import com.phptrainer.app.data.star.StarHint
import com.phptrainer.app.data.star.StarStory
import com.phptrainer.app.data.star.competencies
import com.phptrainer.app.data.content.LocalizedText
import com.phptrainer.app.data.content.ReviewIssue
import com.phptrainer.app.data.content.Severity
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

    @Test
    fun designReferencesCoverTheirStepKeyPoints() {
        val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
        val weak = mutableListOf<String>()
        dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
            .flatMap { ContentParser.parseTopicFile(it.readText()).questions }
            .filter { it.type == QuestionType.SYSTEM_DESIGN }
            .forEach { q ->
                q.steps.forEachIndexed { s, step ->
                    val r = KeyPointMatcher.match(step.reference.en, step.keyPoints)
                    step.keyPoints.forEachIndexed { i, kp ->
                        if (i in r.checkable && i !in r.covered) weak += "${q.id} step ${s + 1}: \"${kp.en}\" (${"%.2f".format(r.scores[i])})"
                    }
                }
            }
        assertTrue("not covered:\n" + weak.joinToString("\n"), weak.isEmpty())
    }

    @Test
    fun reviewScoringWeighsSeverity() {
        val issues = listOf(
            ReviewIssue(listOf(3), Severity.CRITICAL, LocalizedText("sql injection")),
            ReviewIssue(listOf(7, 8), Severity.MINOR, LocalizedText("naming")),
        )
        val r = ReviewScorer.score(issues, setOf(3, 8, 10))
        assertEquals(setOf(0, 1), r.found)
        assertEquals(setOf(10), r.falsePositives)
        assertEquals(1.0, r.ratio, 0.001)
        assertEquals(0.75, ReviewScorer.score(issues, setOf(3)).ratio, 0.001)
    }

    @Test
    fun starAnalyzerGivesActionableHints() {
        val weak = StarStory(situation = "Our big legacy project had many problems with releases and a lot of manual work.", action = "We fixed it together.", result = "It was better.")
        val hints = StarAnalyzer.analyze(weak).hints
        assertTrue(StarHint.MISSING_TASK in hints)
        assertTrue(StarHint.RESULT_NOT_MEASURABLE in hints)
        assertTrue(StarHint.TOO_MUCH_WE in hints)
        assertTrue(StarHint.TOO_MUCH_CONTEXT in hints)
        assertTrue(StarHint.TOO_SHORT in hints)
        assertTrue(StarHint.NO_COMPETENCY in hints)

        val action = List(20) { "I wrote tests and I refactored the module step by step." }.joinToString(" ")
        val good = StarStory(
            title = "Legacy checkout",
            situation = "Legacy checkout without tests.",
            task = "I had to add payment methods.",
            action = action,
            result = "Bugs dropped by 60 percent in a year.",
            competencies = setOf(Competency.LEGACY),
        )
        val report = StarAnalyzer.analyze(good)
        assertTrue(report.hints.toString(), report.ready)
    }

    @Test
    fun storiesMatchQuestionsByCompetency() {
        val q = Question(id = "q", type = QuestionType.CARD, prompt = LocalizedText("x"), tags = listOf("star", "comp:conflict", "comp:influence"))
        val both = StarStory(id = 1, competencies = setOf(Competency.CONFLICT, Competency.INFLUENCE))
        val one = StarStory(id = 2, competencies = setOf(Competency.INFLUENCE))
        val none = StarStory(id = 3, competencies = setOf(Competency.REMOTE))
        assertEquals(listOf(1L, 2L), StarAnalyzer.storiesFor(q, listOf(one, none, both)).map { it.id })
        assertEquals(setOf(Competency.CONFLICT, Competency.INFLUENCE), q.competencies)
    }

    @Test
    fun competencyTagsAreKnown() {
        val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
        val bad = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
            .flatMap { ContentParser.parseTopicFile(it.readText()).questions }
            .flatMap { q -> q.tags.filter { it.startsWith("comp:") && Competency.fromId(it.removePrefix("comp:")) == null }.map { "${q.id}: $it" } }
        assertTrue(bad.toString(), bad.isEmpty())
        // Every competency should be asked about by at least one question.
        val asked = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
            .flatMap { ContentParser.parseTopicFile(it.readText()).questions }.flatMap { it.competencies }.toSet()
        assertEquals(Competency.entries.toSet(), asked)
    }
}
