package dev.bene.screenandsteps.data

import dev.bene.screenandsteps.data.UsageMath.Event
import dev.bene.screenandsteps.data.UsageMath.Kind
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageMathTest {
    private val min = 60_000L

    private fun resumed(at: Long, app: String) = Event(at * min, Kind.Resumed, app)
    private fun paused(at: Long, app: String) = Event(at * min, Kind.Paused, app)
    private fun screenOff(at: Long) = Event(at * min, Kind.ScreenOff)

    private fun minutes(events: List<Event>, start: Long = 0, end: Long = 24 * 60) =
        UsageMath.foreground(events, start * min, end * min).mapValues { it.value / min }

    @Test
    fun oneAppAtATime() {
        val events = listOf(
            resumed(10, "chat"), paused(15, "chat"),
            resumed(15, "video"), paused(45, "video"),
            resumed(50, "chat"), paused(52, "chat"),
        )
        assertEquals(mapOf("chat" to 7L, "video" to 30L), minutes(events))
    }

    @Test
    fun theNextAppComingForwardEndsTheLastOnesTurn() {
        // Android 10+ may resume the new activity before pausing the old one.
        val events = listOf(resumed(0, "a"), resumed(10, "b"), paused(10, "a"), paused(20, "b"))
        assertEquals(mapOf("a" to 10L, "b" to 10L), minutes(events))
    }

    @Test
    fun theScreenTurningOffStopsTheClock() {
        val events = listOf(resumed(0, "a"), screenOff(5), paused(30, "a"))
        assertEquals(mapOf("a" to 5L), minutes(events))
    }

    @Test
    fun anAppInFrontAtMidnightCountsFromMidnight() {
        val events = listOf(paused(12, "late"), resumed(20, "b"), paused(21, "b"))
        assertEquals(mapOf("late" to 12L, "b" to 1L), minutes(events))
    }

    @Test
    fun anAppStillInFrontCountsUpToNow() {
        val events = listOf(resumed(100, "a"))
        assertEquals(mapOf("a" to 20L), minutes(events, end = 120))
    }

    @Test
    fun onlyAppsThatCountAddUp() {
        val fg = mapOf("a" to 30 * min + 59_000, "b" to 10 * min, "launcher" to 60 * min)
        assertEquals(40, UsageMath.minutes(fg) { it != "launcher" })
        assertEquals(10, UsageMath.minutes(fg) { it == "b" })
    }
}
