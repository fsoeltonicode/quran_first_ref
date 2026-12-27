package com.quranfirst.app.focus

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process

data class ForegroundAppObservation(
    val packageName: String,
    val ageSeconds: Long,
)

/**
 * User-triggered capability probe only. This class does not schedule polling,
 * persist package identifiers, or transmit usage events.
 */
object FocusAccess {
    private const val LOOKBACK_MILLIS = 5 * 60 * 1000L

    fun hasUsageAccess(context: Context): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = appOps.checkOpNoThrow(
            AppOpsManager.OPSTR_GET_USAGE_STATS,
            Process.myUid(),
            context.packageName,
        )
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun latestForegroundApp(
        context: Context,
        nowMillis: Long = System.currentTimeMillis(),
    ): ForegroundAppObservation? {
        if (!hasUsageAccess(context)) return null

        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = manager.queryEvents(nowMillis - LOOKBACK_MILLIS, nowMillis) ?: return null
        val event = UsageEvents.Event()
        var latestPackage: String? = null
        var latestTimestamp = 0L

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundTransition =
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (
                isForegroundTransition &&
                event.packageName != context.packageName &&
                event.timeStamp > latestTimestamp
            ) {
                latestPackage = event.packageName
                latestTimestamp = event.timeStamp
            }
        }

        val packageName = latestPackage ?: return null
        return ForegroundAppObservation(
            packageName = packageName,
            ageSeconds = ((nowMillis - latestTimestamp).coerceAtLeast(0L)) / 1000L,
        )
    }
}
