package com.quranfirst.app.domain.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class FocusAccessRecoveryTest {
    private fun checkpoint(
        bootCount: Int = 10,
        lastObservedWallClockMillis: Long = 1_000_000L,
    ) = FocusAccessRecoveryCheckpoint(
        grantId = "grant-123",
        durationMinutes = 15,
        deadlineElapsedRealtimeMillis = 1_000_000L + 900_000L,
        startedAtWallClockMillis = 1_000_000L,
        deadlineWallClockMillis = 1_000_000L + 900_000L,
        lastObservedWallClockMillis = lastObservedWallClockMillis,
        bootCount = bootCount,
    )

    @Test
    fun sameBootRestoresOriginalMonotonicDeadline() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint(),
            nowElapsedRealtimeMillis = 1_000_000L + 420_000L,
            nowWallClockMillis = 1_420_000L,
            currentBootCount = 10,
        )

        assertEquals(FocusAccessRecoveryStatus.RESTORE_ACTIVE, result.status)
        assertEquals(480L, result.remainingSeconds)
        assertEquals(480_000L, result.remainingMillis)
    }

    @Test
    fun rebootRestoresSameGrantUsingWallClockDeadline() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint(),
            nowElapsedRealtimeMillis = 30_000L,
            nowWallClockMillis = 1_420_000L,
            currentBootCount = 11,
        )

        assertEquals(FocusAccessRecoveryStatus.RESTORE_ACTIVE, result.status)
        assertEquals(480L, result.remainingSeconds)
        assertEquals(480_000L, result.remainingMillis)
    }

    @Test
    fun rebootAfterDeadlineExpiresOriginalGrant() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint(),
            nowElapsedRealtimeMillis = 30_000L,
            nowWallClockMillis = 1_950_000L,
            currentBootCount = 11,
        )

        assertEquals(FocusAccessRecoveryStatus.EXPIRED, result.status)
        assertEquals(0L, result.remainingSeconds)
        assertEquals(0L, result.remainingMillis)
    }

    @Test
    fun backwardsWallClockAfterRebootFailsClosed() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint(lastObservedWallClockMillis = 1_500_000L),
            nowElapsedRealtimeMillis = 30_000L,
            nowWallClockMillis = 1_450_000L,
            currentBootCount = 11,
        )

        assertEquals(FocusAccessRecoveryStatus.FAIL_CLOSED, result.status)
        assertNull(result.remainingSeconds)
    }

    @Test
    fun malformedCheckpointFailsClosed() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint().copy(deadlineWallClockMillis = 1_500_000L),
            nowElapsedRealtimeMillis = 1_100_000L,
            nowWallClockMillis = 1_100_000L,
            currentBootCount = 10,
        )

        assertEquals(FocusAccessRecoveryStatus.FAIL_CLOSED, result.status)
        assertNull(result.remainingSeconds)
    }

    @Test
    fun corruptedSameBootDeadlineLongerThanGrantFailsClosed() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint().copy(deadlineElapsedRealtimeMillis = 1_000_000L + 1_800_000L),
            nowElapsedRealtimeMillis = 1_000_000L,
            nowWallClockMillis = 1_000_000L,
            currentBootCount = 10,
        )

        assertEquals(FocusAccessRecoveryStatus.FAIL_CLOSED, result.status)
    }

    @Test
    fun sameBootDeadlineIsNeverExtendedByWallClock() {
        val result = FocusAccessRecovery.recover(
            checkpoint = checkpoint(),
            nowElapsedRealtimeMillis = 1_950_000L,
            nowWallClockMillis = 1_100_000L,
            currentBootCount = 10,
        )

        assertEquals(FocusAccessRecoveryStatus.EXPIRED, result.status)
    }
}
