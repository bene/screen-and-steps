package dev.bene.screenandsteps.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.net.toUri
import android.os.PowerManager
import android.os.Process
import android.provider.Settings
import dev.bene.screenandsteps.core.LocalLog
import dev.bene.screenandsteps.core.ScreenScope
import java.time.LocalDate
import java.time.ZoneId

/**
 * Screen time from Android's usage stats: the time apps spent on screen, the way Digital
 * Wellbeing counts it (the home screen doesn't count). Which apps you use stays on the phone;
 * only the day's total minutes are uploaded.
 */
object ScreenTime {
    data class App(val packageName: String, val label: String, val minutesToday: Int)

    /** Usage access is a special permission the person grants in Settings. */
    fun hasAccess(context: Context): Boolean {
        val appOps = context.getSystemService(AppOpsManager::class.java)
        // Deprecated on the newest Android, but still the one check that works from Android 10 up.
        @Suppress("DEPRECATION")
        val mode = appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** The Settings page where usage access is turned on, for this app if the phone supports it. */
    fun settingsIntent(context: Context): Intent {
        val direct = Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS, "package:${context.packageName}".toUri())
        return if (direct.resolveActivity(context.packageManager) != null) direct else Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)
    }

    /** Foreground time per app on [day], up to now for today. */
    fun foregroundByApp(context: Context, day: LocalDate): Map<String, Long> {
        val zone = ZoneId.systemDefault()
        val start = day.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = minOf(day.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli(), System.currentTimeMillis())
        if (end <= start) return emptyMap()
        val manager = context.getSystemService(UsageStatsManager::class.java)
        val raw = manager.queryEvents(start, end) ?: return emptyMap()
        val events = ArrayList<UsageMath.Event>()
        val event = UsageEvents.Event()
        while (raw.hasNextEvent()) {
            raw.getNextEvent(event)
            val kind = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UsageMath.Kind.Resumed
                UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> UsageMath.Kind.Paused
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.KEYGUARD_SHOWN -> UsageMath.Kind.ScreenOff
                UsageEvents.Event.DEVICE_SHUTDOWN -> UsageMath.Kind.Shutdown
                else -> null
            } ?: continue
            events += UsageMath.Event(event.timeStamp, kind, event.packageName ?: "")
        }
        // The app in front at the end of today only counts while the screen is on.
        val screenOn = context.getSystemService(PowerManager::class.java).isInteractive
        if (!screenOn && day == LocalDate.now()) events += UsageMath.Event(end, UsageMath.Kind.ScreenOff)
        return UsageMath.foreground(events, start, end)
    }

    /** Minutes on [day] for the apps that count under [scope]. */
    fun minutes(context: Context, day: LocalDate, scope: ScreenScope, apps: Set<String>): Int {
        val ignored = homeApps(context)
        val counts: (String) -> Boolean = when (scope) {
            ScreenScope.Some -> { pkg -> pkg in apps }
            else -> { pkg -> pkg !in ignored }
        }
        return UsageMath.minutes(foregroundByApp(context, day), counts)
    }

    /**
     * Reads screen time since tracking began (up to a week) into the local log. Days before the
     * person turned it on are left out, so history from before can't change past scores.
     */
    fun refreshLog(context: Context) {
        val scope = LocalLog.screenScope
        if (scope == ScreenScope.Off || !hasAccess(context)) return
        val since = LocalLog.trackingSince?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: LocalDate.now()
        val today = LocalDate.now()
        val apps = LocalLog.countedApps
        val values = (0L..6L).map { today.minusDays(it) }
            .filter { !it.isBefore(since) }
            .associate { it.toString() to minutes(context, it, scope, apps) }
        LocalLog.recordScreenMinutes(values)
    }

    /** Apps someone could open from their launcher, most used today first. */
    fun launchableApps(context: Context): List<App> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val today = if (hasAccess(context)) foregroundByApp(context, LocalDate.now()) else emptyMap()
        return pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != context.packageName }
            .distinctBy { it.first }
            .map { (pkg, label) -> App(pkg, label, ((today[pkg] ?: 0L) / 60_000L).toInt()) }
            .sortedWith(compareByDescending<App> { it.minutesToday }.thenBy(String.CASE_INSENSITIVE_ORDER) { it.label })
    }

    /** Launchers: being on the home screen isn't screen time. */
    private fun homeApps(context: Context): Set<String> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_ALL)
            .map { it.activityInfo.packageName }
            .toSet() + "com.android.systemui"
    }
}
