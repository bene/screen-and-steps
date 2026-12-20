package dev.bene.screenandsteps.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import java.time.LocalDate

class BoardTest {
    private val today = LocalDate.of(2026, 12, 20)
    private val dates = DayKey.recent(Score.WEEK_DAYS, today)

    private fun entry(id: String, steps: List<Int>, minutes: List<Int?>, isMe: Boolean = false): BoardEntry {
        val days = dates.mapIndexed { i, date -> DayRecord(date, steps[i], minutes[i]).toStat() }
        return BoardEntry(
            id = id, name = id, avatar = "🦊", color = 0, isMe = isMe, crowned = false,
            screenScope = ScreenScope.All, friendCount = 1,
            today = days.last().totals(), week = days.weekTotals(), rank = Ranks(0, 0), days = days,
        )
    }

    private fun board(vararg entries: BoardEntry) = Board("2026-12-20T10:00:00Z", "me", entries.toList()).reranked()

    @Test
    fun ranksLikeACompetition() {
        val b = board(
            entry("me", List(7) { 8_000 }, List(7) { 240 }, isMe = true), // 80 a day
            entry("sam", List(7) { 10_000 }, List(7) { 240 }), // 100 a day
            entry("kim", List(7) { 8_000 }, List(7) { 240 }), // 80 a day, tied with me
            entry("jo", List(7) { 1_000 }, List(7) { 240 }),
        )
        assertEquals(listOf(2, 1, 2, 4), b.entries.map { it.rank.week })
        assertEquals(listOf("sam", "kim", "me", "jo"), b.ranked(Period.Week).map { it.id })
    }

    @Test
    fun weekTotalsAddUpAndMinutesOnlyCountTrackedDays() {
        val e = entry("me", List(7) { 1_000 }, listOf(null, null, null, null, null, 60, 120), isMe = true)
        assertEquals(7_000, e.week.steps)
        assertEquals(180, e.week.screenMinutes)
        assertEquals(7 * 10 + 60 + 40, e.week.score)
    }

    @Test
    fun localReadingsOnlyEverRaiseTheServersNumbers() {
        val b = board(
            entry("me", List(7) { 5_000 }, List(7) { 240 }, isMe = true),
            entry("sam", List(7) { 6_000 }, List(7) { 240 }),
        )
        val merged = b.mergingLocal(listOf(
            DayRecord(dates.last(), 9_000, 300),
            DayRecord(dates[5], 4_000, null), // lower and untracked: the server's day stays
        ))
        val me = merged.me!!
        assertEquals(9_000, me.today.steps)
        assertEquals(300, me.today.screenMinutes)
        assertEquals(Score.day(9_000, 300), me.today.score)
        assertEquals(5_000, me.days[5].steps)
        assertEquals(240, me.days[5].screenMinutes)
        assertEquals(1, me.rank.today) // 90 − 20 = 70 beats Sam's 60
        assertSame("nothing new: the same board", b, b.mergingLocal(listOf(DayRecord(dates.last(), 100, null))))
    }

    @Test
    fun aBoardFromYesterdayRollsOverToAnEmptyToday() {
        val b = board(
            entry("me", List(7) { 5_000 }, List(7) { 240 }, isMe = true),
            entry("sam", List(7) { 6_000 }, List(7) { null }),
        )
        val rolled = b.rolledOver(today.plusDays(2))
        val me = rolled.me!!
        assertEquals(7, me.days.size)
        assertEquals("2026-12-22", me.days.last().date)
        assertEquals("2026-12-16", me.days.first().date)
        assertEquals(Totals(0, 0, null), me.today)
        assertEquals(5 * 5_000, me.week.steps)
        assertEquals(listOf(1, 1), rolled.entries.map { it.rank.today })
        assertSame("same day: unchanged", b, b.rolledOver(today))
    }

    @Test
    fun parsesTheServersJson() {
        val json = """
            {"generatedAt":"2026-12-20T10:00:00.000Z","meId":"a","entries":[
              {"id":"a","name":"Bene","avatar":"🦊","color":6,"isMe":true,"crowned":true,"screenScope":"some",
               "friendCount":1,"today":{"score":10,"steps":1000},"week":{"score":10,"steps":1000},
               "rank":{"today":1,"week":1},"days":[{"date":"2026-12-20","steps":1000,"score":10}],"extra":1}
            ]}
        """.trimIndent()
        val board = AppJson.decodeFromString(Board.serializer(), json)
        assertEquals(ScreenScope.Some, board.me!!.screenScope)
        assertEquals(null, board.me!!.today.screenMinutes)
        assertEquals(true, board.me!!.crowned)
    }
}
