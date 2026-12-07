package com.phptrainer.app.data.srs

import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

enum class Rating(val value: Int) {
    AGAIN(1), HARD(2), GOOD(3), EASY(4);

    companion object {
        fun of(value: Int): Rating = entries.first { it.value == value }
    }
}

/** Memory state of one question. A null state means the question has never been answered. */
data class MemoryState(
    val stability: Double,
    val difficulty: Double,
    val lastReviewAt: Long,
    val dueAt: Long,
    val reps: Int,
    val lapses: Int,
)

/**
 * FSRS-5 scheduler (Free Spaced Repetition Scheduler) with the published default weights.
 *
 * Simplification for an interview trainer: there are no separate learning steps.
 * A failed answer comes back after [relearnDelayMs]; everything else is scheduled
 * by stability for the target retention.
 */
class Fsrs(
    private val w: DoubleArray = DEFAULT_WEIGHTS,
    private val desiredRetention: Double = 0.9,
    private val maxIntervalDays: Int = 365,
    val relearnDelayMs: Long = 10 * MINUTE,
) {
    init {
        require(w.size == 19) { "FSRS-5 needs 19 weights" }
    }

    fun retrievability(elapsedDays: Double, stability: Double): Double =
        (1 + FACTOR * elapsedDays / stability).pow(DECAY)

    fun intervalDays(stability: Double): Long {
        val raw = stability / FACTOR * (desiredRetention.pow(1 / DECAY) - 1)
        return raw.roundToLong().coerceIn(1, maxIntervalDays.toLong())
    }

    private fun initialStability(r: Rating) = max(w[r.value - 1], 0.1)

    private fun initialDifficulty(r: Rating) =
        (w[4] - exp(w[5] * (r.value - 1)) + 1).coerceIn(1.0, 10.0)

    private fun nextDifficulty(d: Double, r: Rating): Double {
        val delta = -w[6] * (r.value - 3)
        val linearDamped = d + delta * (10 - d) / 9
        val reverted = w[7] * initialDifficulty(Rating.EASY) + (1 - w[7]) * linearDamped
        return reverted.coerceIn(1.0, 10.0)
    }

    private fun recallStability(d: Double, s: Double, r: Double, rating: Rating): Double {
        val hardPenalty = if (rating == Rating.HARD) w[15] else 1.0
        val easyBonus = if (rating == Rating.EASY) w[16] else 1.0
        return s * (1 + exp(w[8]) * (11 - d) * s.pow(-w[9]) * (exp(w[10] * (1 - r)) - 1) * hardPenalty * easyBonus)
    }

    private fun forgetStability(d: Double, s: Double, r: Double): Double {
        val sf = w[11] * d.pow(-w[12]) * ((s + 1).pow(w[13]) - 1) * exp(w[14] * (1 - r))
        return min(sf, s)
    }

    private fun shortTermStability(s: Double, rating: Rating): Double =
        s * exp(w[17] * (rating.value - 3 + w[18]))

    /** Applies [rating] at time [now] and returns the new state. */
    fun review(state: MemoryState?, rating: Rating, now: Long): MemoryState {
        if (state == null) {
            val s = initialStability(rating)
            return MemoryState(
                stability = s,
                difficulty = initialDifficulty(rating),
                lastReviewAt = now,
                dueAt = due(now, s, rating),
                reps = 1,
                lapses = if (rating == Rating.AGAIN) 1 else 0,
            )
        }
        val elapsedDays = max(0.0, (now - state.lastReviewAt).toDouble() / DAY)
        val s = when {
            elapsedDays < 1.0 -> shortTermStability(state.stability, rating)
            rating == Rating.AGAIN -> forgetStability(
                state.difficulty, state.stability, retrievability(elapsedDays, state.stability),
            )
            else -> recallStability(
                state.difficulty, state.stability, retrievability(elapsedDays, state.stability), rating,
            )
        }.coerceAtLeast(0.1)
        return MemoryState(
            stability = s,
            difficulty = nextDifficulty(state.difficulty, rating),
            lastReviewAt = now,
            dueAt = due(now, s, rating),
            reps = state.reps + 1,
            lapses = state.lapses + if (rating == Rating.AGAIN) 1 else 0,
        )
    }

    /** Time until the next review for each rating, for labelling the rating buttons. */
    fun preview(state: MemoryState?, now: Long): Map<Rating, Long> =
        Rating.entries.associateWith { review(state, it, now).dueAt - now }

    private fun due(now: Long, stability: Double, rating: Rating): Long =
        if (rating == Rating.AGAIN) now + relearnDelayMs else now + intervalDays(stability) * DAY

    companion object {
        const val MINUTE = 60_000L
        const val DAY = 86_400_000L
        private const val DECAY = -0.5
        private const val FACTOR = 19.0 / 81.0

        val DEFAULT_WEIGHTS = doubleArrayOf(
            0.40255, 1.18385, 3.173, 15.69105, 7.1949, 0.5345, 1.4604, 0.0046, 1.54575, 0.1192,
            1.01925, 1.9395, 0.11, 0.29605, 2.2698, 0.2315, 2.9898, 0.51655, 0.6621,
        )
    }
}
