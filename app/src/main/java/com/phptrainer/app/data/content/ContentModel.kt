package com.phptrainer.app.data.content

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Language of question content (independent of the UI language). */
enum class ContentLang { EN, RU }

/** Text stored in both languages. Russian falls back to English when missing. */
@Serializable
data class LocalizedText(
    val en: String,
    val ru: String? = null,
) {
    fun get(lang: ContentLang): String = when (lang) {
        ContentLang.EN -> en
        ContentLang.RU -> ru ?: en
    }

    val hasTranslation: Boolean get() = !ru.isNullOrBlank() && ru != en
}

/** A point a strong answer must mention. [match] lists optional phrases that prove it was covered. */
@Serializable
data class KeyPoint(
    val en: String,
    val ru: String? = null,
    val match: List<String> = emptyList(),
    /** Not checkable from the text (e.g. delivery time); only the user can tick it. */
    val manual: Boolean = false,
) {
    val text: LocalizedText get() = LocalizedText(en, ru)
}

@Serializable
enum class Area {
    @SerialName("tech") TECH,
    @SerialName("english") ENGLISH,
    @SerialName("soft") SOFT,
}

@Serializable
enum class Level {
    @SerialName("middle") MIDDLE,
    @SerialName("senior") SENIOR,
}

@Serializable
enum class QuestionType {
    /** Open question: answer mentally or in writing, then self-assess against key points. */
    @SerialName("card") CARD,
    /** Multiple choice (one or several correct options). */
    @SerialName("quiz") QUIZ,
    /** Predict what a code snippet prints. */
    @SerialName("code_output") CODE_OUTPUT,
    /** Tap the line(s) that contain the bug. */
    @SerialName("find_bug") FIND_BUG,
    /** Review a pull request: mark every line with a problem, then compare with the reference review. */
    @SerialName("code_review") CODE_REVIEW,
    /** Answer a system design question step by step following the interview template. */
    @SerialName("system_design") SYSTEM_DESIGN,
}

@Serializable
enum class Severity(val weight: Int) {
    @SerialName("critical") CRITICAL(3),
    @SerialName("major") MAJOR(2),
    @SerialName("minor") MINOR(1),
}

/** One finding of the reference code review; found when any of its [lines] is marked. */
@Serializable
data class ReviewIssue(
    val lines: List<Int>,
    val severity: Severity,
    val text: LocalizedText,
)

/** One step of a system design answer (requirements, estimates, components…). */
@Serializable
data class DesignStep(
    val title: LocalizedText,
    val hint: LocalizedText,
    val reference: LocalizedText,
    val keyPoints: List<KeyPoint> = emptyList(),
)

@Serializable
data class Topic(
    val id: String,
    val title: LocalizedText,
    val description: LocalizedText? = null,
    val area: Area = Area.TECH,
    val order: Int = 0,
)

@Serializable
data class Question(
    val id: String,
    val type: QuestionType,
    val level: Level = Level.SENIOR,
    val prompt: LocalizedText,
    /** Reference answer for [QuestionType.CARD]. */
    val answer: LocalizedText? = null,
    /** Points a strong answer must mention; used for self-assessment (and later auto-check). */
    val keyPoints: List<KeyPoint> = emptyList(),
    val code: String? = null,
    /** Highlighting language: php, ts, tsx, js, sql, bash, yaml. */
    val lang: String = "php",
    val options: List<LocalizedText> = emptyList(),
    /** Indexes into [options] for quiz / code_output. */
    val correct: List<Int> = emptyList(),
    /** 1-based line numbers for find_bug. */
    val bugLines: List<Int> = emptyList(),
    val explanation: LocalizedText? = null,
    /** Reference findings for [QuestionType.CODE_REVIEW]. */
    val issues: List<ReviewIssue> = emptyList(),
    /** Steps for [QuestionType.SYSTEM_DESIGN]. */
    val steps: List<DesignStep> = emptyList(),
    /** Plausible but wrong statements, used when an open card is shown as a choice question. */
    val distractors: List<LocalizedText> = emptyList(),
    val tags: List<String> = emptyList(),
) {
    /** Key points of the whole answer; for system design, all steps' points in order. */
    val allKeyPoints: List<KeyPoint>
        get() = if (type == QuestionType.SYSTEM_DESIGN) steps.flatMap { it.keyPoints } else keyPoints

    /** Set when the question is loaded; not part of the JSON. */
    @kotlinx.serialization.Transient
    var topicId: String = ""
}

@Serializable
data class TopicFile(
    val topic: Topic,
    val questions: List<Question>,
)

@Serializable
data class Tip(
    val text: LocalizedText,
)

@Serializable
data class TipsFile(
    val tips: List<Tip>,
)

/** A useful interview phrase with its translation and an optional usage note. */
@Serializable
data class Phrase(
    val en: String,
    val ru: String,
    val note: LocalizedText? = null,
)

@Serializable
data class PhraseCategory(
    val id: String,
    val title: LocalizedText,
    val phrases: List<Phrase>,
)

@Serializable
data class PhrasesFile(
    val categories: List<PhraseCategory>,
)
