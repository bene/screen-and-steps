package dev.bene.screenandsteps.data

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import android.util.Log
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.HealthConnectFeatures
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateGroupByPeriodRequest
import androidx.health.connect.client.time.TimeRangeFilter
import dev.bene.screenandsteps.core.LocalLog
import dev.bene.screenandsteps.core.Score
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.Period

/**
 * Steps from Health Connect, which combines the phone, watches and fitness apps so nothing
 * counts twice. The app reads daily step totals and nothing else.
 */
object HealthSteps {
    enum class Status {
        /** Health Connect can't run on this phone. */
        Unavailable,

        /** Health Connect needs installing or updating from Google Play. */
        NeedsInstall,

        /** Available, but the app may not read steps yet. */
        NotGranted,
        Granted,
    }

    private const val PROVIDER = "com.google.android.apps.healthdata"
    val readSteps = HealthPermission.getReadPermission(StepsRecord::class)

    fun sdkStatus(context: Context): Status = when (HealthConnectClient.getSdkStatus(context, PROVIDER)) {
        HealthConnectClient.SDK_AVAILABLE -> Status.NotGranted
        HealthConnectClient.SDK_UNAVAILABLE_PROVIDER_UPDATE_REQUIRED -> Status.NeedsInstall
        else -> Status.Unavailable
    }

    suspend fun status(context: Context): Status {
        val sdk = sdkStatus(context)
        if (sdk != Status.NotGranted) return sdk
        return if (readSteps in grantedPermissions(context)) Status.Granted else Status.NotGranted
    }

    /** Steps, plus reading in the background where Health Connect offers it, so widgets keep up. */
    fun permissionsToRequest(context: Context): Set<String> {
        val client = HealthConnectClient.getOrCreate(context)
        val background = runCatching {
            client.features.getFeatureStatus(HealthConnectFeatures.FEATURE_READ_HEALTH_DATA_IN_BACKGROUND) ==
                HealthConnectFeatures.FEATURE_STATUS_AVAILABLE
        }.getOrDefault(false)
        return if (background) setOf(readSteps, HealthPermission.PERMISSION_READ_HEALTH_DATA_IN_BACKGROUND) else setOf(readSteps)
    }

    private suspend fun grantedPermissions(context: Context): Set<String> =
        runCatching { HealthConnectClient.getOrCreate(context).permissionController.getGrantedPermissions() }
            .getOrDefault(emptySet())

    /** Daily step totals for the last [days] days, keyed `yyyy-MM-dd`. */
    suspend fun dailySteps(context: Context, days: Int = Score.WEEK_DAYS): Map<String, Int> {
        val client = HealthConnectClient.getOrCreate(context)
        val today = LocalDate.now()
        val start: LocalDateTime = today.minusDays(days - 1L).atStartOfDay()
        val end: LocalDateTime = today.plusDays(1).atStartOfDay()
        val buckets = client.aggregateGroupByPeriod(
            AggregateGroupByPeriodRequest(
                metrics = setOf(StepsRecord.COUNT_TOTAL),
                timeRangeFilter = TimeRangeFilter.between(start, end),
                timeRangeSlicer = Period.ofDays(1),
            ),
        )
        return buckets.associate { bucket ->
            bucket.startTime.toLocalDate().toString() to (bucket.result[StepsRecord.COUNT_TOTAL] ?: 0L).toInt()
        }
    }

    /** Reads steps into the local log. Quiet when access is missing (or, in the background, not allowed). */
    suspend fun refreshLog(context: Context) {
        if (sdkStatus(context) != Status.NotGranted) return
        try {
            LocalLog.recordSteps(dailySteps(context))
        } catch (error: Exception) {
            Log.i("HealthSteps", "Couldn't read steps: ${error.message}")
        }
    }

    /** Google Play's page for Health Connect, to install or update it. */
    fun installIntent(): Intent =
        Intent(Intent.ACTION_VIEW, "market://details?id=$PROVIDER&url=healthconnect%3A%2F%2Fonboarding".toUri())
            .setPackage("com.android.vending")
}
