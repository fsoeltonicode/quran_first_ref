package com.quranfirst.app.platform.android.focus

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import com.quranfirst.app.application.focus.ForegroundAppObservation

internal data class ForegroundEvent(
    val packageName: String,
    val timestampMillis: Long,
)

/**
 * Finds the most recent explicitly selected target app before Quran First
 * itself resumed. Non-selected apps (including Settings and the launcher) are
 * ignored, so the probe reports the user's last selected target rather than
 * whichever system screen happened to be left open.
 */
internal fun selectPreviousSelectedTargetForeground(
    events: List<ForegroundEvent>,
    ownPackageName: String,
    targetPackages: Set<String>,
    nowMillis: Long,
    lookbackMillis: Long,
): ForegroundAppObservation? {
    if (targetPackages.isEmpty()) return null

    val cutoff = nowMillis - lookbackMillis
    val ownResumeTimestamp = events.asSequence()
        .filter { it.packageName == ownPackageName }
        .filter { it.timestampMillis in cutoff..nowMillis }
        .maxOfOrNull { it.timestampMillis }
        ?: return null

    val previousTargetApp = events.asSequence()
        .filter { it.timestampMillis in cutoff until ownResumeTimestamp }
        .filter { it.packageName in targetPackages }
        .maxByOrNull { it.timestampMillis }
        ?: return null

    return ForegroundAppObservation(
        packageName = previousTargetApp.packageName,
        ageSeconds = ((nowMillis - previousTargetApp.timestampMillis).coerceAtLeast(0L)) / 1000L,
    )
}

/**
 * User-triggered capability probe only. It reads UsageEvents in a bounded
 * time window and retains only events for the selected targets plus Quran
 * First's own resume marker. No unselected package identity is retained.
 */
internal object FocusAccess {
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
        targetPackages: Set<String>,
        nowMillis: Long = System.currentTimeMillis(),
    ): ForegroundAppObservation? {
        if (targetPackages.isEmpty() || !hasUsageAccess(context)) return null

        val manager = context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = manager.queryEvents(nowMillis - LOOKBACK_MILLIS, nowMillis) ?: return null
        val event = UsageEvents.Event()
        val foregroundEvents = mutableListOf<ForegroundEvent>()

        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            val isForegroundTransition =
                event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
            if (!isForegroundTransition) continue

            val observedPackage = event.packageName.orEmpty()
            if (observedPackage != context.packageName && observedPackage !in targetPackages) {
                continue
            }
            if (observedPackage.isBlank()) continue

            foregroundEvents += ForegroundEvent(
                packageName = observedPackage,
                timestampMillis = event.timeStamp,
            )
        }

        return selectPreviousSelectedTargetForeground(
            events = foregroundEvents,
            ownPackageName = context.packageName,
            targetPackages = targetPackages,
            nowMillis = nowMillis,
            lookbackMillis = LOOKBACK_MILLIS,
        )
    }
}
