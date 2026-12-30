package com.quranfirst.app.domain.focus

/**
 * Durable timer checkpoint fields needed by the persistence adapter.
 *
 * Store this record atomically with the access-grant ID. It contains no target
 * package identifiers; those belong to the separately governed session record.
 */
data class FocusAccessRecoveryCheckpoint(
    val grantId: String,
    val durationMinutes: Int,
    val deadlineElapsedRealtimeMillis: Long,
    val startedAtWallClockMillis: Long,
    val deadlineWallClockMillis: Long,
    val lastObservedWallClockMillis: Long,
    val bootCount: Int,
)

enum class FocusAccessRecoveryStatus {
    RESTORE_ACTIVE,
    EXPIRED,
    FAIL_CLOSED,
}

data class FocusAccessRecoveryResult(
    val status: FocusAccessRecoveryStatus,
    val remainingSeconds: Long?,
    val remainingMillis: Long?,
    val reason: String,
)

/**
 * Pure recovery policy. The persistence/platform adapter supplies clock values.
 *
 * Same-boot recovery always uses the monotonic elapsed-realtime deadline.
 * Across reboot, elapsedRealtime resets, so wall time is used conservatively.
 * A backwards wall-clock jump relative to the last persisted observation fails
 * closed. Wall-clock time is not tamper-proof; this policy cannot detect every
 * clock adjustment made while the app/device is unavailable.
 */
object FocusAccessRecovery {
    private const val MILLIS_PER_SECOND = 1_000L
    private const val MILLIS_PER_MINUTE = 60_000L
    private const val SECONDS_PER_MINUTE = 60L

    fun recover(
        checkpoint: FocusAccessRecoveryCheckpoint,
        nowElapsedRealtimeMillis: Long,
        nowWallClockMillis: Long,
        currentBootCount: Int,
    ): FocusAccessRecoveryResult {
        if (checkpoint.grantId.isBlank() ||
            checkpoint.durationMinutes !in FocusAccessTimer.AVAILABLE_DURATION_MINUTES ||
            checkpoint.deadlineElapsedRealtimeMillis <= 0L ||
            checkpoint.startedAtWallClockMillis < 0L ||
            checkpoint.deadlineWallClockMillis < checkpoint.startedAtWallClockMillis ||
            checkpoint.lastObservedWallClockMillis < checkpoint.startedAtWallClockMillis ||
            checkpoint.bootCount < 0 ||
            nowElapsedRealtimeMillis < 0L ||
            nowWallClockMillis < 0L ||
            currentBootCount < 0
        ) {
            return failClosed("Checkpoint timer tidak valid.")
        }

        val expectedDuration = checkpoint.durationMinutes.toLong() * MILLIS_PER_MINUTE
        if (checkpoint.deadlineWallClockMillis - checkpoint.startedAtWallClockMillis != expectedDuration) {
            return failClosed("Durasi dan tenggat timer tidak konsisten.")
        }

        val remainingMillis = if (currentBootCount == checkpoint.bootCount) {
            val monotonicRemaining = checkpoint.deadlineElapsedRealtimeMillis - nowElapsedRealtimeMillis
            if (monotonicRemaining > expectedDuration) {
                return failClosed("Deadline monotonik melampaui durasi grant yang disetujui.")
            }
            monotonicRemaining
        } else {
            if (nowWallClockMillis < checkpoint.lastObservedWallClockMillis) {
                return failClosed("Jam perangkat mundur sejak pemeriksaan terakhir.")
            }
            checkpoint.deadlineWallClockMillis - nowWallClockMillis
        }

        if (remainingMillis <= 0L) {
            return FocusAccessRecoveryResult(
                status = FocusAccessRecoveryStatus.EXPIRED,
                remainingSeconds = 0L,
                remainingMillis = 0L,
                reason = "Tenggat grant yang sama telah lewat.",
            )
        }

        val remainingSeconds =
            ((remainingMillis - 1L) / MILLIS_PER_SECOND) + 1L
        return FocusAccessRecoveryResult(
            status = FocusAccessRecoveryStatus.RESTORE_ACTIVE,
            remainingSeconds = remainingSeconds.coerceAtMost(
                checkpoint.durationMinutes.toLong() * SECONDS_PER_MINUTE,
            ),
            remainingMillis = remainingMillis,
            reason = if (currentBootCount == checkpoint.bootCount) {
                "Grant yang sama dipulihkan menggunakan deadline monotonik."
            } else {
                "Grant yang sama dipulihkan menggunakan tenggat waktu lintas reboot."
            },
        )
    }

    private fun failClosed(reason: String) = FocusAccessRecoveryResult(
        status = FocusAccessRecoveryStatus.FAIL_CLOSED,
        remainingSeconds = null,
        remainingMillis = null,
        reason = reason,
    )
}
