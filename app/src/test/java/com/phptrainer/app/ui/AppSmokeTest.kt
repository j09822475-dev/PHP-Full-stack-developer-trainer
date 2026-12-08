package com.phptrainer.app.ui

import android.graphics.Bitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithContentDescription
import org.junit.Assert.assertTrue
import com.phptrainer.app.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/**
 * Drives the real app (real assets, Room, DataStore) through its main screens
 * and saves screenshots to app/build/screenshots for a visual check.
 */
@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w411dp-h891dp-xxhdpi")
class AppSmokeTest {

    @get:Rule
    val rule = createAndroidComposeRule<MainActivity>()

    private fun shot(name: String) {
        rule.waitForIdle()
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use {
            rule.onRoot().captureToImage().asAndroidBitmap().compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }

    private fun waitFor(text: String) = rule.waitUntilAtLeastOneExists(hasText(text, substring = true), 10_000)

    @Test
    fun dailySessionFlow() {
        waitFor("Start daily session")
        shot("01_home")

        rule.onNodeWithText("Start daily session").performClick()
        waitFor("1 / ")
        shot("02_session_question")

        // Answer up to 12 questions whatever their type, exercising every renderer.
        var typed = false
        repeat(12) { i ->
            when {
                rule.onAllNodesExists("Show answer") -> {
                    if (!typed) {
                        // Type an answer once: the reveal must auto-tick key points and suggest a rating.
                        rule.onAllNodesWithTag("answer_field").onFirst()
                            .performTextInput("I would use eager loading, a queue with retries, an index and caching in Redis.")
                    }
                    rule.onNodeWithText("Show answer").performClick()
                    if (!typed) {
                        waitFor("Suggested:")
                        shot("07_auto_checked")
                        typed = true
                    }
                    rule.waitUntil(10_000) {
                        rule.onAllNodesExists("How well did you answer") || rule.onAllNodesExists("Suggested:")
                    }
                    if (i < 4) shot("03_card_revealed_$i")
                    rule.onNodeWithText("Good").performClick()
                }
                else -> {
                    // Quiz / code output / find the bug: pick the first option or line, then check.
                    val tapped = rule.tapFirstOption()
                    if (tapped) {
                        rule.onNodeWithText("Check").performClick()
                        rule.waitForIdle()
                        if (i < 6) shot("04_checked_$i")
                        when {
                            rule.onAllNodes(hasText("Next")).fetchSemanticsNodes().isNotEmpty() -> rule.onNodeWithText("Next").performClick()
                            else -> rule.onNodeWithText("Good").performClick()
                        }
                    }
                }
            }
            // Recording the answer hits Room on a background thread: wait for the next card.
            rule.waitUntil(10_000) {
                rule.onAllNodesExists("${i + 2} / ") || rule.onAllNodesExists("Session complete")
            }
            if (rule.onAllNodesExists("Session complete")) {
                shot("06_session_complete")
                return
            }
        }
        shot("05_after_answers")
    }

    @Test
    fun topicPracticeShowsCodeQuestions() {
        waitFor("Start daily session")
        rule.onNodeWithText("Topics").performClick()
        waitFor("Laravel in Depth")
        rule.onAllNodes(hasText("Practice")).onFirst().performClick()
        waitFor("1 / ")
        var bugShot = false
        var outputShot = false
        for (i in 0 until 20) {
            if (rule.onAllNodesExists("Session complete")) break
            when {
                rule.onAllNodesExists("Show answer") -> {
                    rule.onNodeWithText("Show answer").performClick()
                    rule.onNodeWithText("Good").performClick()
                }
                else -> {
                    val isBug = rule.onAllNodesWithTag("code_line").fetchSemanticsNodes().isNotEmpty()
                    val isOutput = rule.onAllNodesExists("Code output")
                    rule.tapFirstOption()
                    if (isBug && !bugShot) { shot("20_find_bug_selected"); }
                    rule.onNodeWithText("Check").performClick()
                    rule.waitForIdle()
                    if (isBug && !bugShot) { shot("21_find_bug_checked"); bugShot = true }
                    if (isOutput && !outputShot) { shot("22_code_output_checked"); outputShot = true }
                    if (rule.onAllNodes(hasText("Next")).fetchSemanticsNodes().isNotEmpty()) {
                        rule.onNodeWithText("Next").performClick()
                    } else {
                        rule.onNodeWithText("Good").performClick()
                    }
                }
            }
            rule.waitUntil(10_000) {
                rule.onAllNodesExists("${i + 2} / ") || rule.onAllNodesExists("Session complete")
            }
        }
    }

    @Test
    @Config(qualifiers = "ru")
    fun russianInterface() {
        waitFor("Начать ежедневную сессию")
        shot("30_home_ru")
    }

    @Test
    fun tabsRender() {
        waitFor("Start daily session")
        rule.onNodeWithText("Topics").performClick()
        waitFor("Laravel in Depth")
        shot("10_topics")
        rule.onNodeWithText("Progress").performClick()
        waitFor("Questions in bank")
        shot("11_progress")
        rule.onNodeWithText("Settings").performClick()
        waitFor("Question language")
        shot("12_settings")
    }

    private fun practiceTopic(id: String) {
        waitFor("Start daily session")
        rule.onNodeWithText("Topics").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("topics_list"), 10_000)
        rule.onNodeWithTag("topics_list").performScrollToNode(hasTestTag("practice_$id"))
        rule.onNodeWithTag("practice_$id").performClick()
        waitFor("1 / ")
    }

    @Test
    fun codeReviewFlow() {
        practiceTopic("code_review")
        shot("50_code_review")
        val lines = rule.onAllNodesWithTag("code_line")
        listOf(2, 4, 5, 7).forEach { idx ->
            if (idx < lines.fetchSemanticsNodes().size) lines[idx].performClick()
        }
        rule.onNodeWithText("Check").performClick()
        waitFor("issues")
        shot("51_code_review_checked")
        rule.onNodeWithTag("suggested").performClick()
        rule.waitUntil(10_000) { rule.onAllNodesExists("2 / ") || rule.onAllNodesExists("Session complete") }
    }

    @Test
    fun systemDesignFlow() {
        practiceTopic("system_design")
        shot("52_system_design")
        rule.onAllNodesWithTag("answer_field").onFirst()
            .performTextInput("Strict isolation, GDPR, peak requests per second, idempotency, time zone, facets and typo tolerance.")
        rule.onNodeWithText("Show answer").performClick()
        waitFor("Suggested:")
        shot("53_system_design_revealed")
    }

    @Test
    fun starStoryBuilder() {
        waitFor("Start daily session")
        rule.onAllNodes(hasText("Speak")).onFirst().performClick()
        rule.onNodeWithText("Stories").performClick()
        waitFor("Competency coverage")
        shot("60_stories_empty")
        rule.onNodeWithText("New story").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("story_title"), 10_000)
        rule.onNodeWithTag("story_title").performTextInput("Checkout incident")
        rule.onNodeWithTag("story_situation").performTextInput("After my deploy, checkout failed for 15% of users.")
        rule.onNodeWithTag("story_task").performTextInput("I was on call and owned the fix.")
        rule.onNodeWithTag("story_action").performTextInput(
            "I rolled back in ten minutes, posted updates in the incident channel, found that a migration added a NOT NULL column " +
                "and old queued jobs created orders without it. I fixed the data, wrote a blameless post-mortem and proposed " +
                "a migration checklist with expand and contract and a CI test for queued jobs from the previous release.",
        )
        rule.onNodeWithText("Ownership").performClick()
        shot("61_story_editor")
        rule.onNodeWithTag("save_story").performClick()
        waitFor("Checkout incident")
        shot("62_stories_list")
        assertTrue(rule.onAllNodesExists("Ownership · 1"))
    }

    @Test
    fun mockInterviewRunsToReport() {
        waitFor("Start daily session")
        rule.onNodeWithText("Mock interview (~60 min)").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("round_banner"), 10_000)
        shot("70_mock_round")
        for (i in 0 until 12) {
            if (rule.onAllNodesExists("Interview report")) break
            if (rule.onAllNodesExists("Show answer")) {
                rule.onNodeWithText("Show answer").performClick()
            } else {
                rule.tapFirstOption()
                rule.onNodeWithText("Check").performClick()
            }
            rule.waitForIdle()
            if (rule.onAllNodes(hasText("Next")).fetchSemanticsNodes().isNotEmpty()) {
                rule.onNodeWithText("Next").performClick()
            } else {
                rule.onNodeWithText("Good").performClick()
            }
            rule.waitUntil(10_000) { rule.onAllNodesExists("${i + 2} / ") || rule.onAllNodesExists("Interview report") }
        }
        waitFor("Interview report")
        shot("71_mock_report")
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Progress").performClick()
        waitFor("Mock interviews")
    }

    @Test
    fun vacancyAnalysis() {
        waitFor("Start daily session")
        rule.onNodeWithText("Prepare for a job posting").performClick()
        rule.waitUntilAtLeastOneExists(hasTestTag("vacancy_text"), 10_000)
        rule.onNodeWithTag("vacancy_text").performTextInput(
            "Senior PHP Developer (remote). Laravel, React, TypeScript, PostgreSQL, Redis, Docker, AWS, " +
                "GraphQL, Vue is a plus, code reviews, mentoring. Fluent English, German is a plus.",
        )
        rule.onNodeWithText("Analyse").performClick()
        waitFor("Skills found")
        waitFor("Focus topics")
        shot("80_vacancy")
    }

    @Test
    fun englishTabAndStudio() {
        waitFor("Start daily session")
        rule.onAllNodes(hasText("Speak")).onFirst().performClick()
        waitFor("Thanks for having me")
        shot("40_english_phrases")
        rule.onNodeWithText("Hide translations (self-test)").performClick()
        rule.onNodeWithText("Speaking").performClick()
        waitFor("Tell me about yourself")
        shot("41_english_speaking")
        rule.onAllNodesWithTag("prompt").onFirst().performClick()
        waitFor("Record answer")
        rule.onNodeWithText("Show model answer").performClick()
        waitFor("Shadowing")
        shot("42_studio")
        assertTrue(rule.onAllNodesExists("No recordings yet"))
    }
}

private fun androidx.compose.ui.test.junit4.ComposeTestRule.onAllNodesExists(text: String): Boolean =
    onAllNodes(hasText(text, substring = true)).fetchSemanticsNodes().isNotEmpty()

/** Taps the first option (quiz / code output) or code line (find the bug). */
private fun androidx.compose.ui.test.junit4.ComposeTestRule.tapFirstOption(): Boolean {
    for (tag in listOf("option", "code_line")) {
        val nodes = onAllNodesWithTag(tag)
        if (nodes.fetchSemanticsNodes().isNotEmpty()) {
            nodes.onFirst().performClick()
            return true
        }
    }
    return false
}
