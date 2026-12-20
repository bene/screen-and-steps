package dev.bene.screenandsteps.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** A believable week for five friends: previews, widget previews and demo launches. */
object SampleData {
    val profile = Profile(
        id = "me", name = "Bene", avatar = "🦊", color = 6, friendCode = "K7P2QX",
        timezone = ZoneId.systemDefault().id, screenScope = ScreenScope.All,
    )

    private class Person(
        val id: String,
        val name: String,
        val avatar: String,
        val color: Int,
        val steps: List<Int>,
        val screen: List<Int?>,
        val scope: ScreenScope = ScreenScope.All,
        val crowned: Boolean = false,
    )

    /** You lead the week (and wear the crown) but Sam is ahead today. */
    fun board(today: LocalDate = LocalDate.now()): Board {
        val people = listOf(
            Person("me", "Bene", "🦊", 6, listOf(9_200, 11_800, 7_400, 12_600, 8_800, 10_400, 6_240),
                listOf(150, 95, 210, 120, 180, 130, 74), crowned = true),
            Person("sam", "Sam", "🐙", 5, listOf(8_000, 6_500, 14_000, 9_000, 7_600, 12_000, 9_810),
                listOf(240, 300, 180, 210, 260, 200, 98)),
            Person("alex", "Alex", "🐢", 3, listOf(12_000, 10_500, 9_800, 11_000, 13_500, 9_000, 7_150),
                listOf(320, 280, 350, 300, 290, 330, 160)),
            Person("robin", "Robin", "🦉", 4, listOf(6_000, 5_500, 7_000, 4_800, 6_600, 5_200, 3_920),
                List(7) { null }, scope = ScreenScope.Off),
            Person("kim", "Kim", "🐝", 7, listOf(4_000, 3_500, 5_200, 6_100, 3_800, 4_400, 2_630),
                listOf(380, 420, 300, 360, 410, 390, 190), scope = ScreenScope.Some),
        )
        val dates = DayKey.recent(Score.WEEK_DAYS, today)
        val entries = people.map { person ->
            val days = dates.mapIndexed { i, date ->
                DayStat(date, person.steps[i], person.screen[i], Score.day(person.steps[i], person.screen[i]))
            }
            BoardEntry(
                id = person.id, name = person.name, avatar = person.avatar, color = person.color,
                isMe = person.id == "me", crowned = person.crowned, screenScope = person.scope,
                friendCount = 4, today = days.last().totals(), week = days.weekTotals(),
                rank = Ranks(0, 0), days = days, updatedAt = Instant.now().minusSeconds(240).toString(),
            )
        }
        return Board(Instant.now().toString(), "me", entries).reranked()
    }
}
