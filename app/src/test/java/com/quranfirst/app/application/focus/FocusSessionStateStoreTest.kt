package com.quranfirst.app.application.focus

import org.junit.Assert.assertEquals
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
}
