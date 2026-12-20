package dev.bene.screenandsteps.core

import java.text.DecimalFormat
import java.text.NumberFormat
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs

object Fmt {
    /** "8,412" */
    fun steps(steps: Int): String = NumberFormat.getIntegerInstance().format(steps)

    /** "8.4K" for tight spots like widgets. */
    fun compactSteps(steps: Int): String {
        if (steps < 1_000) return steps.toString()
        val thousands = steps / 1_000.0
        return DecimalFormat(if (thousands >= 100) "0" else "0.#").format(thousands) + "K"
    }

    /** "3h 12m", "45m", "4h". A dash when not tracked. */
    fun minutes(minutes: Int?): String {
        if (minutes == null) return "–"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h == 0 -> "${m}m"
            m == 0 -> "${h}h"
            else -> "${h}h ${m}m"
        }
    }

    /** "3 hours 12 minutes", for TalkBack. */
    fun spokenMinutes(minutes: Int?): String {
        if (minutes == null) return "not tracked"
        val h = minutes / 60
        val m = minutes % 60
        val parts = buildList {
            if (h > 0) add(if (h == 1) "1 hour" else "$h hours")
            if (m > 0 || h == 0) add(if (m == 1) "1 minute" else "$m minutes")
        }
        return parts.joinToString(" ")
    }

    /** "+84", "−20", "±0", with a real minus sign. */
    fun signed(points: Int): String = when {
        points > 0 -> "+$points"
        points < 0 -> "−${abs(points)}"
        else -> "±0"
    }

    /** "142", "−30" */
    fun points(points: Int): String =
        if (points < 0) "−" + NumberFormat.getIntegerInstance().format(abs(points))
        else NumberFormat.getIntegerInstance().format(points)

    /** "1st", "2nd" */
    fun ordinal(rank: Int): String {
        val suffix = if (rank % 100 in 11..13) "th" else when (rank % 10) {
            1 -> "st"
            2 -> "nd"
            3 -> "rd"
            else -> "th"
        }
        return "$rank$suffix"
    }

    /** "K7P-2QX" */
    fun code(code: String): String = if (code.length == 6) "${code.take(3)}-${code.takeLast(3)}" else code

    /** "M", "Mon" or "Monday" for a `yyyy-MM-dd` day. */
    fun weekday(day: String, style: TextStyle = TextStyle.SHORT): String =
        DayKey.parse(day)?.dayOfWeek?.getDisplayName(style, Locale.getDefault()) ?: ""

    fun plural(count: Int, one: String, many: String = one + "s"): String = if (count == 1) one else many
}
