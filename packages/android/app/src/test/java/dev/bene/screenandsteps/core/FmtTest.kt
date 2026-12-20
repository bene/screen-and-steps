package dev.bene.screenandsteps.core

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.util.Locale

class FmtTest {
    private val saved = Locale.getDefault()

    @Before
    fun english() = Locale.setDefault(Locale.US)

    @After
    fun restore() = Locale.setDefault(saved)

    @Test
    fun numbers() {
        assertEquals("8,412", Fmt.steps(8_412))
        assertEquals("950", Fmt.compactSteps(950))
        assertEquals("6.2K", Fmt.compactSteps(6_240))
        assertEquals("12K", Fmt.compactSteps(12_000))
        assertEquals("142", Fmt.points(142))
        assertEquals("−1,030", Fmt.points(-1_030))
        assertEquals("+84", Fmt.signed(84))
        assertEquals("−20", Fmt.signed(-20))
        assertEquals("±0", Fmt.signed(0))
    }

    @Test
    fun time() {
        assertEquals("–", Fmt.minutes(null))
        assertEquals("45m", Fmt.minutes(45))
        assertEquals("4h", Fmt.minutes(240))
        assertEquals("3h 12m", Fmt.minutes(192))
        assertEquals("1 hour 1 minute", Fmt.spokenMinutes(61))
        assertEquals("0 minutes", Fmt.spokenMinutes(0))
        assertEquals("Sunday", Fmt.weekday("2026-12-20", java.time.format.TextStyle.FULL))
    }

    @Test
    fun words() {
        assertEquals(listOf("1st", "2nd", "3rd", "4th", "11th", "12th", "13th", "21st", "102nd"),
            listOf(1, 2, 3, 4, 11, 12, 13, 21, 102).map(Fmt::ordinal))
        assertEquals("K7P-2QX", Fmt.code("K7P2QX"))
        assertEquals("1 friend", "1 ${Fmt.plural(1, "friend")}")
        assertEquals("3 friends", "3 ${Fmt.plural(3, "friend")}")
    }
}
