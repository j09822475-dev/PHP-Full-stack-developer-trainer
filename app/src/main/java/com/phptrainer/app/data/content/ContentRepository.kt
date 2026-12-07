package com.phptrainer.app.data.content

import android.content.res.AssetManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json

/** In-memory question bank loaded from `assets/content/`. */
class ContentBank(
    val topics: List<Topic>,
    val questions: List<Question>,
    val tips: List<Tip>,
    val phrases: List<PhraseCategory> = emptyList(),
) {
    private val byId = questions.associateBy { it.id }
    private val byTopic = questions.groupBy { it.topicId }
    private val topicById = topics.associateBy { it.id }

    fun question(id: String): Question? = byId[id]
    fun topic(id: String): Topic? = topicById[id]
    fun questionsOf(topicId: String): List<Question> = byTopic[topicId].orEmpty()
}

object ContentParser {
    val json = Json {
        ignoreUnknownKeys = false
        isLenient = false
    }

    fun parseTopicFile(text: String): TopicFile {
        val file = json.decodeFromString<TopicFile>(text)
        file.questions.forEach { it.topicId = file.topic.id }
        return file
    }

    fun parseTips(text: String): TipsFile = json.decodeFromString<TipsFile>(text)

    fun parsePhrases(text: String): PhrasesFile = json.decodeFromString<PhrasesFile>(text)

    fun build(topicFiles: List<TopicFile>, tips: List<Tip>, phrases: List<PhraseCategory> = emptyList()): ContentBank {
        val topics = topicFiles.map { it.topic }.sortedBy { it.order }
        val questions = topicFiles.sortedBy { it.topic.order }.flatMap { it.questions }
        return ContentBank(topics, questions, tips, phrases)
    }
}

class ContentRepository(private val assets: AssetManager) {
    private val mutex = Mutex()
    private var cached: ContentBank? = null

    suspend fun bank(): ContentBank = mutex.withLock {
        cached ?: withContext(Dispatchers.IO) { load() }.also { cached = it }
    }

    private fun load(): ContentBank {
        val names = assets.list(DIR).orEmpty().filter { it.endsWith(".json") }.sorted()
        val topicFiles = names.filter { it != TIPS && it != PHRASES }.map { name ->
            ContentParser.parseTopicFile(read("$DIR/$name"))
        }
        val tips = if (TIPS in names) ContentParser.parseTips(read("$DIR/$TIPS")).tips else emptyList()
        val phrases = if (PHRASES in names) ContentParser.parsePhrases(read("$DIR/$PHRASES")).categories else emptyList()
        return ContentParser.build(topicFiles, tips, phrases)
    }

    private fun read(path: String): String =
        assets.open(path).bufferedReader(Charsets.UTF_8).use { it.readText() }

    companion object {
        const val DIR = "content"
        const val TIPS = "tips.json"
        const val PHRASES = "phrases.json"
    }
}
