package dev.bene.screenandsteps.core

import java.time.LocalDate
import java.time.ZoneId

/** Calendar days as `yyyy-MM-dd` in the phone's time zone, the form the server stores. */
object DayKey {
    fun today(zone: ZoneId = ZoneId.systemDefault()): String = LocalDate.now(zone).toString()

    fun parse(key: String): LocalDate? = runCatching { LocalDate.parse(key) }.getOrNull()

    /** The [count] days ending [today], oldest first. */
    fun recent(count: Int, today: LocalDate = LocalDate.now()): List<String> =
        (count - 1 downTo 0).map { today.minusDays(it.toLong()).toString() }
}
