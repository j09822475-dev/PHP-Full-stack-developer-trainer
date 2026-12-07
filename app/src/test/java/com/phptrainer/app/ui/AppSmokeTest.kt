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
                        rule.onAllNodes(hasText("Your answer", substring = true)).onFirst()
                            .performTextInput("I would use eager loading, a queue with retries, an index and caching in Redis.")
                    }
                    rule.onNodeWithText("Show answer").performClick()
                    if (!typed) {
                        waitFor("Suggested:")
                        shot("07_auto_checked")
                        typed = true
                    }
                    waitFor("Reference answer")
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

    @Test
    fun englishTabAndStudio() {
        waitFor("Start daily session")
        rule.onAllNodes(hasText("English")).onFirst().performClick()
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
