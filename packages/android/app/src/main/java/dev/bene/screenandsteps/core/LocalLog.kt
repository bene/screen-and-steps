package dev.bene.screenandsteps.core

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import java.time.LocalDate

/**
 * The phone's own numbers, day by day: steps from Health Connect and screen time from usage
 * stats. Uploads are built from here. Values only ever go up within a day, so a reading that
 * arrives late can't undo a newer one.
 */
object LocalLog {
    private const val KEEP_DAYS = 40
    private const val STEPS = "steps"
    private const val SCREEN = "screenMinutes"
    private const val SCOPE = "screenScope"
    private const val TRACKING_SINCE = "trackingSince"
    private const val APPS = "apps"

    private lateinit var prefs: SharedPreferences
    private val lock = Any()
    private val mapSerializer = MapSerializer(String.serializer(), Int.serializer())

    fun init(context: Context) {
        prefs = context.getSharedPreferences("log", Context.MODE_PRIVATE)
    }

    // Steps (from Health Connect)

    fun steps(): Map<String, Int> = readMap(STEPS)

    fun recordSteps(values: Map<String, Int>) = merge(STEPS, values)

    // Screen time (from usage stats)

    fun screenMinutes(): Map<String, Int> = readMap(SCREEN)

    fun recordScreenMinutes(values: Map<String, Int>) = merge(SCREEN, values)

    var screenScope: ScreenScope
        get() = prefs.getString(SCOPE, null)?.let { runCatching { ScreenScope.valueOf(it) }.getOrNull() } ?: ScreenScope.Off
        set(value) {
            prefs.edit {
                putString(SCOPE, value.name)
                // Days count from the first day screen time was on, never before it.
                if (value != ScreenScope.Off && !prefs.contains(TRACKING_SINCE)) putString(TRACKING_SINCE, DayKey.today())
            }
        }

    /** The first day screen time counted. Earlier days upload without it, and score as par. */
    val trackingSince: String? get() = prefs.getString(TRACKING_SINCE, null)

    /** The apps that count when the scope is [ScreenScope.Some]. */
    var countedApps: Set<String>
        get() = prefs.getStringSet(APPS, emptySet())?.toSet() ?: emptySet()
        set(value) = prefs.edit { putStringSet(APPS, value) }

    // Reading

    /** The last [count] days, oldest first. Screen time is null on days before tracking began. */
    fun recentDays(count: Int = Score.WEEK_DAYS, today: LocalDate = LocalDate.now()): List<DayRecord> {
        val steps = steps()
        val screen = screenMinutes()
        val since = trackingSince
        val tracking = screenScope != ScreenScope.Off
        return DayKey.recent(count, today).map { day ->
            var minutes = screen[day]
            if (minutes == null && tracking && since != null && day >= since) minutes = 0
            DayRecord(day, steps[day] ?: 0, minutes)
        }
    }

    fun today(): DayRecord = recentDays(1).first()

    fun reset() = prefs.edit { clear() }

    private fun readMap(key: String): Map<String, Int> =
        prefs.getString(key, null)?.let { runCatching { AppJson.decodeFromString(mapSerializer, it) }.getOrNull() } ?: emptyMap()

    private fun merge(key: String, values: Map<String, Int>) {
        if (values.isEmpty()) return
        synchronized(lock) {
            val all = readMap(key).toMutableMap()
            for ((day, value) in values) all[day] = maxOf(all[day] ?: 0, value)
            val keep = DayKey.recent(KEEP_DAYS).toSet()
            val pruned = if (all.size > KEEP_DAYS) all.filterKeys { it in keep } else all
            prefs.edit { putString(key, AppJson.encodeToString(mapSerializer, pruned)) }
        }
    }
}
