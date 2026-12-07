package com.phptrainer.app.data.answer

/** Speaking metrics computed from a transcript and timing collected during dictation. */
data class FluencyReport(
    val words: Int,
    val durationMs: Long,
    val wordsPerMinute: Int,
    val fillers: Map<String, Int>,
    val longPauses: Int,
) {
    val fillerCount: Int get() = fillers.values.sum()

    /** 110–160 WPM is a comfortable interview pace. */
    val pace: Pace get() = when {
        wordsPerMinute == 0 -> Pace.UNKNOWN
        wordsPerMinute < 100 -> Pace.SLOW
        wordsPerMinute > 170 -> Pace.FAST
        else -> Pace.GOOD
    }

    enum class Pace { UNKNOWN, SLOW, GOOD, FAST }
}

object FluencyAnalyzer {
    /** Multi-word fillers first so "you know" is not counted twice. */
    private val FILLERS = listOf(
        "you know", "i mean", "kind of", "sort of", "basically", "actually", "literally",
        "um", "uh", "erm", "er", "ehm", "hmm",
    )

    fun analyze(transcript: String, speakingMs: Long, longPauses: Int): FluencyReport {
        val normalized = " " + KeyPointMatcher.normalize(transcript) + " "
        val words = normalized.trim().split(' ').count { it.isNotBlank() }
        var rest = normalized
        val fillers = linkedMapOf<String, Int>()
        for (f in FILLERS) {
            val needle = " $f "
            var count = 0
            var idx = rest.indexOf(needle)
            while (idx >= 0) {
                count++
                rest = rest.replaceRange(idx, idx + needle.length, " ")
                idx = rest.indexOf(needle)
            }
            if (count > 0) fillers[f] = count
        }
        val wpm = if (speakingMs < 3_000 || words == 0) 0 else (words * 60_000L / speakingMs).toInt()
        return FluencyReport(words, speakingMs, wpm, fillers, longPauses)
    }
}
