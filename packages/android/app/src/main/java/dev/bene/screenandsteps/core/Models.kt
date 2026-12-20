package dev.bene.screenandsteps.core

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** What the server sends and receives. See `packages/server/src/lib/board.ts`. */
val AppJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    encodeDefaults = true
}

@Serializable
enum class ScreenScope {
    /** Every app counts. */
    @SerialName("all") All,

    /** Only some apps count. */
    @SerialName("some") Some,

    /** Not tracked: the day scores as par. */
    @SerialName("off") Off,
}

@Serializable
data class Profile(
    val id: String,
    val name: String,
    val avatar: String,
    val color: Int,
    val friendCode: String,
    val timezone: String,
    val screenScope: ScreenScope,
)

@Serializable
data class Totals(val score: Int, val steps: Int, val screenMinutes: Int? = null)

@Serializable
data class DayStat(val date: String, val steps: Int, val screenMinutes: Int? = null, val score: Int)

@Serializable
data class Ranks(val today: Int, val week: Int)

enum class Period(val title: String) {
    Today("Today"),
    Week("Last 7 days"),
}

@Serializable
data class BoardEntry(
    val id: String,
    val name: String,
    val avatar: String,
    val color: Int,
    val isMe: Boolean,
    /** Their week beats every one of their own friends. Everyone who sees them sees the crown. */
    val crowned: Boolean,
    val screenScope: ScreenScope,
    val friendCount: Int,
    val today: Totals,
    val week: Totals,
    val rank: Ranks,
    /** Last 7 days in their own time zone, oldest first. */
    val days: List<DayStat>,
    val updatedAt: String? = null,
) {
    fun totals(period: Period): Totals = if (period == Period.Today) today else week

    fun rank(period: Period): Int = if (period == Period.Today) rank.today else rank.week
}

/** A day as this phone measured it: steps from Health Connect, minutes from usage stats. */
@Serializable
data class DayRecord(val date: String, val steps: Int, val screenMinutes: Int? = null) {
    val score: Int get() = Score.day(steps, screenMinutes)

    fun toStat() = DayStat(date, steps, screenMinutes, score)
}

@Serializable
data class Board(
    val generatedAt: String,
    val meId: String,
    val entries: List<BoardEntry>,
) {
    val me: BoardEntry? get() = entries.firstOrNull { it.isMe }
    val friends: List<BoardEntry> get() = entries.filter { !it.isMe }
    val generatedInstant: Instant? get() = runCatching { Instant.parse(generatedAt) }.getOrNull()

    /** Best first; ties by name. */
    fun ranked(period: Period): List<BoardEntry> =
        entries.sortedWith(compareBy<BoardEntry> { it.rank(period) }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.name })

    /**
     * The board with this phone's newer readings for "me" folded in, so the app and widgets
     * move as soon as Health Connect or usage stats do, before the server has heard about it.
     */
    fun mergingLocal(local: List<DayRecord>): Board {
        val index = entries.indexOfFirst { it.isMe }
        if (index < 0) return this
        val me = entries[index]
        val byDate = local.associateBy { it.date }
        var changed = false
        val days = me.days.map { day ->
            val mine = byDate[day.date] ?: return@map day
            val steps = maxOf(day.steps, mine.steps)
            val minutes = if (mine.screenMinutes != null) maxOf(day.screenMinutes ?: 0, mine.screenMinutes) else day.screenMinutes
            val updated = day.copy(steps = steps, screenMinutes = minutes, score = Score.day(steps, minutes))
            if (updated != day) changed = true
            updated
        }
        if (!changed) return this
        val updatedMe = me.copy(days = days, today = days.last().totals(), week = days.weekTotals())
        return copy(entries = entries.toMutableList().also { it[index] = updatedMe }).reranked()
    }

    /**
     * The board as of [today], when it was fetched on an earlier day: everyone's oldest day
     * drops off and today starts at zero, until the next sync brings the real numbers.
     */
    fun rolledOver(today: LocalDate = LocalDate.now()): Board {
        val last = me?.days?.lastOrNull()?.date?.let(DayKey::parse) ?: return this
        val gap = ChronoUnit.DAYS.between(last, today)
        if (gap <= 0) return this
        val newDays = DayKey.recent(minOf(gap, Score.WEEK_DAYS.toLong()).toInt(), today)
            .map { DayStat(it, 0, null, 0) }
        return copy(entries = entries.map { entry ->
            val days = (entry.days + newDays).takeLast(Score.WEEK_DAYS)
            entry.copy(days = days, today = Totals(0, 0, null), week = days.weekTotals())
        }).reranked()
    }

    /** Competition ranking (1, 2, 2, 4), as the server does it. */
    fun reranked(): Board {
        val today = entries.map { it.today.score }
        val week = entries.map { it.week.score }
        return copy(entries = entries.map { entry ->
            entry.copy(rank = Ranks(
                today = 1 + today.count { it > entry.today.score },
                week = 1 + week.count { it > entry.week.score },
            ))
        })
    }
}

fun DayStat.totals() = Totals(score, steps, screenMinutes)

fun List<DayStat>.weekTotals(): Totals {
    val tracked = mapNotNull { it.screenMinutes }
    return Totals(sumOf { it.score }, sumOf { it.steps }, if (tracked.isEmpty()) null else tracked.sum())
}

// Requests and responses

@Serializable
data class AuthResponse(val token: String, val profile: Profile, val isNew: Boolean)

@Serializable
data class EmailCodeResponse(val email: String)

@Serializable
data class ProfileResponse(val profile: Profile)

@Serializable
data class CodeOwner(
    val id: String,
    val name: String,
    val avatar: String,
    val color: Int,
    val isSelf: Boolean,
    val isFriend: Boolean,
)

@Serializable
data class AddFriendResponse(val friendId: String, val added: Boolean, val board: Board)

@Serializable
data class DaysUpload(val timezone: String, val screenScope: ScreenScope, val days: List<DayRecord>)
