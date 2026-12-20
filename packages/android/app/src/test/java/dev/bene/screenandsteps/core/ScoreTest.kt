package dev.bene.screenandsteps.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** The same cases as the server's score.test.ts: all three must agree. */
class ScoreTest {
    @Test
    fun stepsEarnAPointPer100UpTo30000() {
        assertEquals(0, Score.stepPoints(0))
        assertEquals(0, Score.stepPoints(99))
        assertEquals(84, Score.stepPoints(8_412))
        assertEquals(300, Score.stepPoints(30_000))
        assertEquals(300, Score.stepPoints(55_000))
        assertEquals(0, Score.stepPoints(-5))
    }

    @Test
    fun screenTimeIsScoredAgainstAFourHourPar() {
        assertEquals("untracked counts as par", 0, Score.screenPoints(null))
        assertEquals(0, Score.screenPoints(240))
        assertEquals(80, Score.screenPoints(0))
        assertEquals(60, Score.screenPoints(60))
        assertEquals(-60, Score.screenPoints(420))
        // Truncates toward zero on both sides.
        assertEquals(0, Score.screenPoints(238))
        assertEquals(0, Score.screenPoints(242))
        assertEquals(-1, Score.screenPoints(243))
    }

    @Test
    fun anHourOfScreenTimeWeighsAsMuchAs2000Steps() {
        assertEquals(Score.day(10_000, 240) - Score.day(10_000, 300), Score.day(10_000, 240) - Score.day(8_000, 240))
        assertEquals(100, Score.day(8_000, 180))
        assertEquals(-30, Score.day(3_000, 420))
    }

    @Test
    fun stepsToGain() {
        assertEquals(0, Score.stepsToGain(0, 5_000))
        assertEquals(100, Score.stepsToGain(1, 5_000))
        assertEquals(51, Score.stepsToGain(1, 5_049))
        assertEquals(1_000, Score.stepsToGain(10, 5_000))
        assertNull("past the daily cap", Score.stepsToGain(5, 29_800))
    }
}
