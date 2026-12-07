package com.phptrainer.app

import com.phptrainer.app.data.MockAnswer
import com.phptrainer.app.data.MockPlanner
import com.phptrainer.app.data.MockReport
import com.phptrainer.app.data.RoundKind
import com.phptrainer.app.data.RoundResult
import com.phptrainer.app.data.content.ContentParser
import com.phptrainer.app.data.content.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class MockInterviewTest {
    private val bank = run {
        val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
        val files = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
        ContentParser.build(files.map { ContentParser.parseTopicFile(it.readText()) }, emptyList())
    }

    @Test
    fun planHasFourRoundsWithTheRightContent() {
        repeat(20) { seed ->
            val rounds = MockPlanner.plan(bank, Random(seed))
            assertEquals(RoundKind.entries, rounds.map { it.kind })
            assertEquals("eng-001", rounds[0].questions.single().id)
            assertEquals(4, rounds[1].questions.size)
            assertTrue(rounds[1].questions.any { it.type == QuestionType.CODE_REVIEW || it.type == QuestionType.FIND_BUG })
            assertEquals(QuestionType.SYSTEM_DESIGN, rounds[2].questions.single().type)
            assertEquals(2, rounds[3].questions.size)
            val ids = rounds.flatMap { r -> r.questions.map { it.id } }
            assertEquals(ids.size, ids.toSet().size)
        }
    }

    @Test
    fun reportScores() {
        val report = MockReport(
            0,
            listOf(
                RoundResult("INTRO", 4 * 60_000, RoundKind.INTRO.limitMs, listOf(MockAnswer("a", 4))),
                RoundResult("TECHNICAL", 30 * 60_000, RoundKind.TECHNICAL.limitMs, listOf(MockAnswer("b", 1), MockAnswer("c", 3))),
            ),
        )
        assertEquals(100, report.rounds[0].score)
        assertTrue(report.rounds[1].overTime)
        assertEquals((100 + 0 + 66) / 3, report.score)
        assertEquals(listOf("b"), report.weak)
    }
}
