package com.quranfirst.app.domain.focus

/**
 * Pure Kotlin deadline calculation for temporary app access.
 *
 * The caller supplies a monotonic elapsed-realtime value. Android clock and
 * lifecycle APIs stay in the platform adapter; this class never schedules work,
 * persists state, or performs overlay side effects.
 */
enum class FocusAccessTimerStatus {
    IDLE,
    ACTIVE,
    EXPIRED,
    INTERRUPTED,
}

data class FocusAccessTimerSnapshot(
    val status: FocusAccessTimerStatus = FocusAccessTimerStatus.IDLE,
    val durationMinutes: Int = FocusAccessTimer.DEFAULT_DURATION_MINUTES,
    val deadlineElapsedRealtimeMillis: Long? = null,
    val remainingSeconds: Long? = null,
)

data class FocusAccessTimerReconciliation(
    val snapshot: FocusAccessTimerSnapshot,
    val expiredNow: Boolean,
)

class FocusAccessTimer {
    private var currentSnapshot = FocusAccessTimerSnapshot()

    @Synchronized
    fun snapshot(): FocusAccessTimerSnapshot = currentSnapshot

    @Synchronized
    fun configure(durationMinutes: Int): FocusAccessTimerSnapshot {
        require(durationMinutes in AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        check(currentSnapshot.status != FocusAccessTimerStatus.ACTIVE) {
            "Durasi tidak dapat diubah saat timer aktif."
        }
        currentSnapshot = FocusAccessTimerSnapshot(
            status = FocusAccessTimerStatus.IDLE,
            durationMinutes = durationMinutes,
        )
        return currentSnapshot
    }

    @Synchronized
    fun start(
        durationMinutes: Int,
        nowElapsedRealtimeMillis: Long,
    ): FocusAccessTimerSnapshot {
        require(durationMinutes in AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        require(nowElapsedRealtimeMillis >= 0L) {
            "Waktu monotonik tidak boleh negatif."
        }
        check(currentSnapshot.status != FocusAccessTimerStatus.ACTIVE) {
            "Timer akses sudah aktif."
        }
        val durationMillis = Math.multiplyExact(durationMinutes.toLong(), MILLIS_PER_MINUTE)
        val deadline = Math.addExact(nowElapsedRealtimeMillis, durationMillis)
        currentSnapshot = FocusAccessTimerSnapshot(
            status = FocusAccessTimerStatus.ACTIVE,
            durationMinutes = durationMinutes,
            deadlineElapsedRealtimeMillis = deadline,
            remainingSeconds = durationMinutes.toLong() * SECONDS_PER_MINUTE,
        )
        return currentSnapshot
    }

    @Synchronized
    fun restoreActive(
        durationMinutes: Int,
        originalDeadlineElapsedRealtimeMillis: Long,
        nowElapsedRealtimeMillis: Long,
    ): FocusAccessTimerSnapshot {
        require(durationMinutes in AVAILABLE_DURATION_MINUTES)
        require(nowElapsedRealtimeMillis >= 0L) {
            "Waktu monotonik tidak boleh negatif."
        }
        require(originalDeadlineElapsedRealtimeMillis > nowElapsedRealtimeMillis)
        val durationMillis = Math.multiplyExact(durationMinutes.toLong(), MILLIS_PER_MINUTE)
        val remainingMillis = Math.subtractExact(
            originalDeadlineElapsedRealtimeMillis,
            nowElapsedRealtimeMillis,
        )
        require(remainingMillis <= durationMillis) {
            "Sisa waktu pemulihan tidak boleh melebihi durasi grant."
        }
        currentSnapshot = FocusAccessTimerSnapshot(
            status = FocusAccessTimerStatus.ACTIVE,
            durationMinutes = durationMinutes,
            deadlineElapsedRealtimeMillis = originalDeadlineElapsedRealtimeMillis,
            remainingSeconds = ((remainingMillis - 1L) / MILLIS_PER_SECOND) + 1L,
        )
        return currentSnapshot
    }

    @Synchronized
    fun restoreInterrupted(durationMinutes: Int): FocusAccessTimerSnapshot {
        val safeDuration = durationMinutes.takeIf { it in AVAILABLE_DURATION_MINUTES }
            ?: DEFAULT_DURATION_MINUTES
        currentSnapshot = FocusAccessTimerSnapshot(
            status = FocusAccessTimerStatus.INTERRUPTED,
            durationMinutes = safeDuration,
        )
        return currentSnapshot
    }

    @Synchronized
    fun restoreExpired(durationMinutes: Int): FocusAccessTimerSnapshot {
        require(durationMinutes in AVAILABLE_DURATION_MINUTES)
        currentSnapshot = FocusAccessTimerSnapshot(
            status = FocusAccessTimerStatus.EXPIRED,
            durationMinutes = durationMinutes,
            remainingSeconds = 0L,
        )
        return currentSnapshot
    }

    @Synchronized
    fun reconcile(nowElapsedRealtimeMillis: Long): FocusAccessTimerReconciliation {
        require(nowElapsedRealtimeMillis >= 0L) {
            "Waktu monotonik tidak boleh negatif."
        }
        if (currentSnapshot.status != FocusAccessTimerStatus.ACTIVE) {
            return FocusAccessTimerReconciliation(currentSnapshot, expiredNow = false)
        }

        val deadline = checkNotNull(currentSnapshot.deadlineElapsedRealtimeMillis) {
            "Timer aktif harus memiliki deadline."
        }
        if (nowElapsedRealtimeMillis >= deadline) {
            currentSnapshot = currentSnapshot.copy(
                status = FocusAccessTimerStatus.EXPIRED,
                deadlineElapsedRealtimeMillis = null,
                remainingSeconds = 0L,
            )
            return FocusAccessTimerReconciliation(currentSnapshot, expiredNow = true)
        }

        val remainingMillis = deadline - nowElapsedRealtimeMillis
        val remainingSeconds = (remainingMillis + MILLIS_PER_SECOND - 1L) / MILLIS_PER_SECOND
        currentSnapshot = currentSnapshot.copy(remainingSeconds = remainingSeconds)
        return FocusAccessTimerReconciliation(currentSnapshot, expiredNow = false)
    }

    @Synchronized
    fun interrupt(): FocusAccessTimerSnapshot {
        if (currentSnapshot.status == FocusAccessTimerStatus.ACTIVE) {
            currentSnapshot = currentSnapshot.copy(
                status = FocusAccessTimerStatus.INTERRUPTED,
                deadlineElapsedRealtimeMillis = null,
                remainingSeconds = null,
            )
        }
        return currentSnapshot
    }

    @Synchronized
    fun reset(durationMinutes: Int = currentSnapshot.durationMinutes): FocusAccessTimerSnapshot {
        require(durationMinutes in AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        currentSnapshot = FocusAccessTimerSnapshot(durationMinutes = durationMinutes)
        return currentSnapshot
    }

    companion object {
        val AVAILABLE_DURATION_MINUTES: List<Int> = listOf(5, 10, 15, 30)
        const val DEFAULT_DURATION_MINUTES: Int = 15
        private const val MILLIS_PER_MINUTE = 60_000L
        private const val MILLIS_PER_SECOND = 1_000L
        private const val SECONDS_PER_MINUTE = 60L
    }
}
