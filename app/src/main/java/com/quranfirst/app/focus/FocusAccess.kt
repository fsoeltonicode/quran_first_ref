package com.quranfirst.app.focus

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Process

data class ForegroundAppObservation(
    val packageName: String,
    val ageSeconds: Long,
)

internal data class ForegroundEvent(
    val packageName: String,
    val timestampMillis: Long,
)

/**
 * Selects the most recent non-launcher app foreground event immediately before
 * Quran First itself resumed. The probe is deliberately historical: when the
 * user taps the button, Quran First is already foreground.
 */
internal fun selectPreviousExternalForeground(
    events: List<ForegroundEvent>,
    ownPackageName: String,
    homePackageName: String?,
    nowMillis: Long,
    lookbackMillis: Long,
): ForegroundAppObservation? {
    val cutoff = nowMillis - lookbackMillis
    val ownResumeTimestamp = events.asSequence()
        .filter { it.packageName == ownPackageName }
        .filter { it.timestampMillis in cutoff..nowMillis }
        .maxOfOrNull { it.timestampMillis }
        ?: return null

    val previousApp = events.asSequence()
        .filter { it.timestampMillis in cutoff..ownResumeTimestamp }
        .filter { it.packageName.isNotBlank() }
        .filter { it.packageName != ownPackageName }
        .filter { homePackageName == null || it.packageName != homePackageName }
        .maxByOrNull { it.timestampMillis }
        ?: return null

    return ForegroundAppObservation(
        packageName = previousApp.packageName,
        ageSeconds = ((nowMillis - previousApp.timestampMillis).coerceAtLeast(0L)) / 1000L,
    )
}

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
        val foregroundEvents = mutableListOf<ForegroundEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundTransition =
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (isForegroundTransition) {
                foregroundEvents += ForegroundEvent(
                    packageName = event.packageName.orEmpty(),
                    timestampMillis = event.timeStamp,
                )
            }
        }

        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val homePackageName = context.packageManager
            .resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo
            ?.packageName

        return selectPreviousExternalForeground(
            events = foregroundEvents,
            ownPackageName = context.packageName,
            homePackageName = homePackageName,
            nowMillis = nowMillis,
            lookbackMillis = LOOKBACK_MILLIS,
        )
    }
}
