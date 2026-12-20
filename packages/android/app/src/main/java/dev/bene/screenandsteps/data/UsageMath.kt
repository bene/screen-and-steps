package dev.bene.screenandsteps.data

/**
 * Turns the phone's usage events into time in the foreground, per app. Kept free of Android
 * types so it can be tested on its own.
 */
object UsageMath {
    enum class Kind { Resumed, Paused, ScreenOff, Shutdown }

    data class Event(val time: Long, val kind: Kind, val packageName: String = "")

    /**
     * Milliseconds each app spent in the foreground between [start] and [end]. One app is in
     * front at a time: a new app coming forward ends the last one's turn, and so does the screen
     * turning off. An app that was already in front at [start] counts from [start].
     */
    fun foreground(events: List<Event>, start: Long, end: Long): Map<String, Long> {
        val totals = HashMap<String, Long>()
        var current: String? = null
        var since = start
        var first = true

        fun close(at: Long) {
            val app = current ?: return
            val from = maxOf(since, start)
            val to = minOf(at, end)
            if (to > from) totals[app] = (totals[app] ?: 0L) + (to - from)
            current = null
        }

        for (event in events.sortedBy { it.time }) {
            if (event.time > end) break
            when (event.kind) {
                Kind.Resumed -> {
                    close(event.time)
                    current = event.packageName
                    since = event.time
                }
                Kind.Paused -> {
                    if (current == event.packageName) {
                        close(event.time)
                    } else if (current == null && first) {
                        // In front since before the window began.
                        current = event.packageName
                        since = start
                        close(event.time)
                    }
                }
                Kind.ScreenOff, Kind.Shutdown -> close(event.time)
            }
            first = false
        }
        close(end)
        return totals
    }

    /** Whole minutes for the apps that count. */
    fun minutes(foreground: Map<String, Long>, counts: (String) -> Boolean): Int =
        (foreground.filterKeys(counts).values.sum() / 60_000L).toInt()
}
