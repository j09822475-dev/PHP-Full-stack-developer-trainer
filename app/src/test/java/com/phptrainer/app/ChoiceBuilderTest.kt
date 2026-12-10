package com.phptrainer.app

import com.phptrainer.app.data.content.ChoiceBuilder
import com.phptrainer.app.data.content.ContentParser
import com.phptrainer.app.data.content.QuestionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.random.Random

class ChoiceBuilderTest {
    private val dir = listOf(File("src/main/assets/content"), File("app/src/main/assets/content")).first { it.isDirectory }
    private val byTopic = dir.listFiles { f -> f.name.endsWith(".json") && f.name != "tips.json" && f.name != "phrases.json" }!!
        .map { ContentParser.parseTopicFile(it.readText()) }
        .associate { tf -> tf.topic.id to tf.questions.onEach { it.topicId = tf.topic.id } }

    @Test
    fun everyOpenCardBecomesAChoice() {
        byTopic.values.flatten().filter { it.type == QuestionType.CARD }.forEach { q ->
            val c = ChoiceBuilder.build(q, byTopic[q.topicId].orEmpty(), Random(1))
            assertNotNull("${q.id}: no choice", c)
            c!!
            assertTrue("${q.id}: no true option", c.correct.isNotEmpty())
            assertTrue("${q.id}: no false option", c.correct.size < c.options.size)
            assertEquals("${q.id}: duplicate options", c.options.size, c.options.map { it.en }.toSet().size)
            c.correct.forEach { i -> assertEquals(q.keyPoints[c.keyPointOf.getValue(i)].en, c.options[i].en) }
        }
    }

    @Test
    fun ownDistractorsArePreferred() {
        val q = byTopic.values.flatten().firstOrNull { it.distractors.size >= ChoiceBuilder.MAX_FALSE } ?: return
        val c = ChoiceBuilder.build(q, byTopic[q.topicId].orEmpty(), Random(2))!!
        val falses = c.options.filterIndexed { i, _ -> i !in c.correct }.map { it.en }
        assertTrue(falses.all { f -> q.distractors.any { it.en == f } })
    }
}
