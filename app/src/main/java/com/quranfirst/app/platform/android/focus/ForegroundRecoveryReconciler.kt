package com.quranfirst.app.platform.android.focus

/** Explicit result of reconstructing the current foreground state. */
internal enum class ForegroundRecoveryResult {
    TARGET_FOREGROUND,
    NON_TARGET_FOREGROUND,
    UNKNOWN,
}

internal enum class ForegroundEventTransition {
    FOREGROUND,
    BACKGROUND,
    OTHER,
}

internal data class ForegroundRecoveryEvent(
    val timestampMillis: Long,
    val packageName: String?,
    val transition: ForegroundEventTransition,
)

internal data class ForegroundRecoveryObservation(
    val result: ForegroundRecoveryResult,
    val targetPackage: String? = null,
) {
    val canResumeMonitoring: Boolean
        get() = when (result) {
            ForegroundRecoveryResult.TARGET_FOREGROUND -> !targetPackage.isNullOrBlank()
            ForegroundRecoveryResult.NON_TARGET_FOREGROUND -> targetPackage == null
            ForegroundRecoveryResult.UNKNOWN -> false
        }

    companion object {
        fun unknown() = ForegroundRecoveryObservation(ForegroundRecoveryResult.UNKNOWN)
    }
}

/**
 * Reconstructs the latest foreground state from the complete active-session
 * event window. A short lookback can miss a target app that was already in the
 * foreground when the process died.
 */
internal object ForegroundRecoveryReconciler {
    fun reconcile(
        targetPackages: Set<String>,
        sessionStartedAtWallClockMillis: Long,
        nowWallClockMillis: Long,
        readEvents: () -> Sequence<ForegroundRecoveryEvent>?,
    ): ForegroundRecoveryObservation {
        if (targetPackages.isEmpty() ||
            sessionStartedAtWallClockMillis < 0L ||
            nowWallClockMillis < sessionStartedAtWallClockMillis
        ) {
            return ForegroundRecoveryObservation.unknown()
        }

        val events = try {
            readEvents()
        } catch (_: Exception) {
            return ForegroundRecoveryObservation.unknown()
        } ?: return ForegroundRecoveryObservation.unknown()

        var latestForegroundPackage: String? = null
        var lastTimestampMillis = Long.MIN_VALUE
        var usableTransitionFound = false

        try {
            for (event in events) {
                if (event.timestampMillis < sessionStartedAtWallClockMillis ||
                    event.timestampMillis > nowWallClockMillis
                ) continue
                if (event.timestampMillis < lastTimestampMillis) {
                    return ForegroundRecoveryObservation.unknown()
                }
                lastTimestampMillis = event.timestampMillis

                val observedPackage = event.packageName?.takeIf { it.isNotBlank() }
                if (observedPackage == null) {
                    if (event.transition != ForegroundEventTransition.OTHER) {
                        return ForegroundRecoveryObservation.unknown()
                    }
                    continue
                }
                when (event.transition) {
                    ForegroundEventTransition.FOREGROUND -> {
                        latestForegroundPackage = observedPackage
                        usableTransitionFound = true
                    }
                    ForegroundEventTransition.BACKGROUND -> {
                        if (latestForegroundPackage == observedPackage) {
                            latestForegroundPackage = null
                            usableTransitionFound = true
                        }
                    }
                    ForegroundEventTransition.OTHER -> Unit
                }
            }
        } catch (_: Exception) {
            // A partially consumed stream cannot establish current foreground.
            return ForegroundRecoveryObservation.unknown()
        }

        val foregroundPackage = latestForegroundPackage
        if (!usableTransitionFound || foregroundPackage == null) {
            return ForegroundRecoveryObservation.unknown()
        }

        return if (foregroundPackage in targetPackages) {
            ForegroundRecoveryObservation(
                result = ForegroundRecoveryResult.TARGET_FOREGROUND,
                targetPackage = foregroundPackage,
            )
        } else {
            // Do not retain an unselected package identity beyond this reduction.
            ForegroundRecoveryObservation(ForegroundRecoveryResult.NON_TARGET_FOREGROUND)
        }
    }
}
