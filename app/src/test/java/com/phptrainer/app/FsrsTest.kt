package com.phptrainer.app

import com.phptrainer.app.data.srs.Fsrs
import com.phptrainer.app.data.srs.Rating
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FsrsTest {
    private val fsrs = Fsrs()
    private val t0 = 1_700_000_000_000L

    @Test
    fun firstReviewUsesInitialStability() {
        val good = fsrs.review(null, Rating.GOOD, t0)
        assertEquals(3.173, good.stability, 1e-9)
        assertEquals(1, good.reps)
        assertEquals(t0 + 3 * Fsrs.DAY, good.dueAt)
    }

    @Test
    fun againComesBackSoonAndCountsLapse() {
        val again = fsrs.review(null, Rating.AGAIN, t0)
        assertEquals(t0 + fsrs.relearnDelayMs, again.dueAt)
        assertEquals(1, again.lapses)
    }

    @Test
    fun ratingsAreOrderedByInterval() {
        val s = fsrs.review(null, Rating.GOOD, t0)
        val later = s.dueAt
        val preview = fsrs.preview(s, later)
        assertTrue(preview.getValue(Rating.AGAIN) < preview.getValue(Rating.HARD))
        assertTrue(preview.getValue(Rating.HARD) <= preview.getValue(Rating.GOOD))
        assertTrue(preview.getValue(Rating.GOOD) < preview.getValue(Rating.EASY))
    }

    @Test
    fun successfulReviewsGrowStability() {
        var s = fsrs.review(null, Rating.GOOD, t0)
        repeat(4) { s = fsrs.review(s, Rating.GOOD, s.dueAt) }
        assertTrue("stability ${s.stability}", s.stability > 30)
        assertTrue(s.difficulty in 1.0..10.0)
    }

    @Test
    fun forgettingNeverIncreasesStability() {
        var s = fsrs.review(null, Rating.EASY, t0)
        s = fsrs.review(s, Rating.GOOD, s.dueAt)
        val after = fsrs.review(s, Rating.AGAIN, s.dueAt)
        assertTrue(after.stability <= s.stability)
    }

    @Test
    fun intervalIsCappedAndAtLeastOneDay() {
        assertEquals(1, fsrs.intervalDays(0.1))
        assertEquals(365, fsrs.intervalDays(10_000.0))
    }
}
