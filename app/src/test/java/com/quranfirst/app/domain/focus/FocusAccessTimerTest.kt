package com.quranfirst.app.domain.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusAccessTimerTest {
    private val timer = FocusAccessTimer()

    @Test
    fun defaultDurationIsFifteenMinutesAndOptionsAreBounded() {
        assertEquals(15, FocusAccessTimer.DEFAULT_DURATION_MINUTES)
        assertEquals(listOf(5, 10, 15, 30), FocusAccessTimer.AVAILABLE_DURATION_MINUTES)
        assertEquals(15, timer.snapshot().durationMinutes)
    }

    @Test
    fun configureAcceptsOnlyApprovedDurations() {
        val configured = timer.configure(30)

        assertEquals(30, configured.durationMinutes)
        assertEquals(FocusAccessTimerStatus.IDLE, configured.status)
        assertThrows(IllegalArgumentException::class.java) { timer.configure(7) }
    }

    @Test
    fun countdownUsesElapsedTimeRatherThanWallClockOrTargetUsage() {
        val started = timer.start(durationMinutes = 5, nowElapsedRealtimeMillis = 10_000L)

        assertEquals(310_000L, started.deadlineElapsedRealtimeMillis)
        assertEquals(300L, started.remainingSeconds)

        val firstTick = timer.reconcile(nowElapsedRealtimeMillis = 70_001L)

        assertFalse(firstTick.expiredNow)
        assertEquals(240L, firstTick.snapshot.remainingSeconds)
        assertEquals(5, firstTick.snapshot.durationMinutes)
    }

    @Test
    fun deadlineExpiresEvenWhenReconciliationRunsLate() {
        timer.start(durationMinutes = 5, nowElapsedRealtimeMillis = 100L)

        val expired = timer.reconcile(nowElapsedRealtimeMillis = 400_100L)

        assertTrue(expired.expiredNow)
        assertEquals(FocusAccessTimerStatus.EXPIRED, expired.snapshot.status)
        assertEquals(0L, expired.snapshot.remainingSeconds)
        assertNull(expired.snapshot.deadlineElapsedRealtimeMillis)

        val later = timer.reconcile(nowElapsedRealtimeMillis = 900_000L)
        assertFalse(later.expiredNow)
        assertEquals(FocusAccessTimerStatus.EXPIRED, later.snapshot.status)
    }

    @Test
    fun activeTimerCannotBeConfiguredOrStartedAgain() {
        timer.start(durationMinutes = 10, nowElapsedRealtimeMillis = 0L)

        assertThrows(IllegalStateException::class.java) { timer.configure(15) }
        assertThrows(IllegalStateException::class.java) {
            timer.start(durationMinutes = 15, nowElapsedRealtimeMillis = 10L)
        }
    }

    @Test
    fun interruptionClearsDeadlineAndDoesNotResumeAutomatically() {
        timer.start(durationMinutes = 15, nowElapsedRealtimeMillis = 5_000L)

        val interrupted = timer.interrupt()

        assertEquals(FocusAccessTimerStatus.INTERRUPTED, interrupted.status)
        assertNull(interrupted.deadlineElapsedRealtimeMillis)
        assertNull(interrupted.remainingSeconds)
        assertFalse(timer.reconcile(nowElapsedRealtimeMillis = 900_000L).expiredNow)
        assertEquals(FocusAccessTimerStatus.INTERRUPTED, timer.snapshot().status)
    }

    @Test
    fun overflowingDeadlineDoesNotCreateAnActiveTimer() {
        assertThrows(ArithmeticException::class.java) {
            timer.start(
                durationMinutes = 30,
                nowElapsedRealtimeMillis = Long.MAX_VALUE - 1L,
            )
        }
        assertEquals(FocusAccessTimerStatus.IDLE, timer.snapshot().status)
    }

    @Test
    fun restoreActiveAcceptsValidDeadlineWithinConfiguredDuration() {
        val restored = timer.restoreActive(
            durationMinutes = 15,
            originalDeadlineElapsedRealtimeMillis = 1_000_000L,
            nowElapsedRealtimeMillis = 100_000L,
        )
        assertEquals(FocusAccessTimerStatus.ACTIVE, restored.status)
        assertEquals(1_000_000L, restored.deadlineElapsedRealtimeMillis)
        assertEquals(900L, restored.remainingSeconds)
    }

    @Test
    fun restoreActiveRejectsDeadlineBeyondConfiguredGrantDuration() {
        assertThrows(IllegalArgumentException::class.java) {
            timer.restoreActive(
                durationMinutes = 5,
                originalDeadlineElapsedRealtimeMillis = 600_001L,
                nowElapsedRealtimeMillis = 0L,
            )
        }
        assertEquals(FocusAccessTimerStatus.IDLE, timer.snapshot().status)
    }

    @Test
    fun restoreActiveRejectsNegativeMonotonicTime() {
        assertThrows(IllegalArgumentException::class.java) {
            timer.restoreActive(
                durationMinutes = 5,
                originalDeadlineElapsedRealtimeMillis = 300_000L,
                nowElapsedRealtimeMillis = -1L,
            )
        }
        assertEquals(FocusAccessTimerStatus.IDLE, timer.snapshot().status)
    }

    @Test
    fun restoreActiveRejectsMaximumDeadlineInsteadOfOverflowingRemainingTime() {
        assertThrows(IllegalArgumentException::class.java) {
            timer.restoreActive(
                durationMinutes = 5,
                originalDeadlineElapsedRealtimeMillis = Long.MAX_VALUE,
                nowElapsedRealtimeMillis = 0L,
            )
        }
        assertEquals(FocusAccessTimerStatus.IDLE, timer.snapshot().status)
    }
}
