package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionStateStoreTest {
    @Test
    fun observersReceiveInitialAndUpdatedImmutableSnapshots() {
        val store = FocusSessionStateStore()
        val snapshots = mutableListOf<FocusSessionRuntimeSnapshot>()
        val subscription = store.observe { snapshots += it }

        store.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.ATTACHED)

        assertEquals(4, snapshots.size)
        assertEquals(FocusSessionRuntimeStatus.STOPPED, snapshots[0].sessionStatus)
        assertEquals(FocusSessionRuntimeStatus.STARTING, snapshots[1].sessionStatus)
        assertEquals(FocusSessionRuntimeStatus.RUNNING, snapshots[2].sessionStatus)
        assertEquals(BlockingOverlayRuntimeStatus.ATTACHED, snapshots[3].overlayStatus)

        subscription.close()
        store.updateSessionStatus(FocusSessionRuntimeStatus.STOPPED)
        assertEquals(4, snapshots.size)
    }

    @Test
    fun independentSessionAndOverlayUpdatesPreserveOtherState() {
        val store = FocusSessionStateStore()

        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.FAILED)
        store.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)

        assertEquals(
            FocusSessionRuntimeSnapshot(
                sessionStatus = FocusSessionRuntimeStatus.LIMITED,
                overlayStatus = BlockingOverlayRuntimeStatus.FAILED,
            ),
            store.snapshot(),
        )
    }

    @Test
    fun accessDurationCanChangeOnlyWhileSessionIsStopped() {
        val store = FocusSessionStateStore()

        assertTrue(store.updateAccessDurationMinutes(30))
        assertEquals(30, store.snapshot().accessDurationMinutes)
        assertEquals(30, store.snapshot().accessTimerSnapshot.durationMinutes)

        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertFalse(store.updateAccessDurationMinutes(5))
        assertEquals(30, store.snapshot().accessDurationMinutes)
    }

    @Test
    fun accessDurationOptionsAreValidated() {
        val store = FocusSessionStateStore()

        org.junit.Assert.assertThrows(IllegalArgumentException::class.java) {
            store.updateAccessDurationMinutes(7)
        }
        assertEquals(15, store.snapshot().accessDurationMinutes)
    }

    @Test
    fun activeTimerPreventsDurationChangesEvenIfRuntimeHasStopped() {
        val store = FocusSessionStateStore()
        store.updateAccessTimer(
            store.snapshot().accessTimerSnapshot.copy(
                status = FocusAccessTimerStatus.ACTIVE,
                deadlineElapsedRealtimeMillis = 60_000L,
                remainingSeconds = 60L,
            ),
        )

        assertFalse(store.updateAccessDurationMinutes(10))
        assertEquals(15, store.snapshot().accessDurationMinutes)
    }

}
