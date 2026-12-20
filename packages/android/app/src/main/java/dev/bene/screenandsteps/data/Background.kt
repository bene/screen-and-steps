package dev.bene.screenandsteps.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import dev.bene.screenandsteps.core.SessionStore
import dev.bene.screenandsteps.core.Sync
import dev.bene.screenandsteps.widget.Widgets
import java.util.concurrent.TimeUnit

/**
 * Every 15 minutes or so (Android decides): read steps and screen time, upload them, and redraw
 * the widgets, so the leaderboard stays current while the app is closed.
 */
class SyncWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        Background.readLocal(applicationContext)
        if (SessionStore.token != null) Sync.runQuietly(minimumIntervalMs = 10 * 60_000L, timeoutSeconds = 15)
        Widgets.update(applicationContext)
        return Result.success()
    }
}

object Background {
    private const val WORK = "sync"

    fun schedule(context: Context) {
        val request = PeriodicWorkRequestBuilder<SyncWorker>(15, TimeUnit.MINUTES).build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(WORK, ExistingPeriodicWorkPolicy.KEEP, request)
    }

    fun cancel(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
    }

    /** This phone's numbers into the local log: steps from Health Connect, minutes from usage stats. */
    suspend fun readLocal(context: Context) {
        HealthSteps.refreshLog(context)
        runCatching { ScreenTime.refreshLog(context) }
    }
}
