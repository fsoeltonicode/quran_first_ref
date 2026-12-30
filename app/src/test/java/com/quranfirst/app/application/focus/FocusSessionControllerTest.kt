package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
import com.quranfirst.app.domain.focus.FocusPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionControllerTest {
    @Test
    fun runtimeFailurePublishesLimitedStateToTheSharedStore() {
        val stateStore = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", stateStore)
        controller.start(setOf("com.whatsapp"))

        controller.markRuntimeLimited()

        assertEquals(FocusSessionRuntimeStatus.LIMITED, stateStore.snapshot().sessionStatus)
    }

    @Test
    fun targetForegroundRequestsOverlay() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))

        val result = controller.observeForegroundPackage("com.whatsapp")

        assertEquals(FocusPhase.GATE_REQUIRED, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Show("com.whatsapp"), result.overlayCommand)
    }

    @Test
    fun anotherTargetUpdatesOverlayTarget() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp", "com.shopee.id"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.shopee.id")

        assertEquals(FocusOverlayCommand.Show("com.shopee.id"), result.overlayCommand)
    }

    @Test
    fun unrelatedAppAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.android.launcher")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide, result.overlayCommand)
    }

    @Test
    fun QuranFirstForegroundAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.quranfirst.app")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide, result.overlayCommand)
    }

    @Test
    fun repeatedTargetEventDoesNotDuplicateOverlayCommand() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.whatsapp")

        assertEquals(FocusOverlayCommand.None, result.overlayCommand)
    }
    @Test
    fun unselectedAppDoesNotRequestOverlay() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))

        val result = controller.observeForegroundPackage("com.shopee.id")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.None, result.overlayCommand)
    }

    @Test
    fun queuedShowCommandBecomesStaleAfterLeavingTargetApp() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        val show = controller.observeForegroundPackage("com.whatsapp").overlayCommand

        assertTrue(controller.isOverlayCommandCurrent(show))
        controller.observeForegroundPackage("com.android.launcher")
        assertFalse(controller.isOverlayCommandCurrent(show))
    }

    @Test
    fun queuedHideCommandBecomesStaleWhenAnotherTargetBecomesForeground() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp", "com.shopee.id"))
        controller.observeForegroundPackage("com.whatsapp")
        val hide = controller.observeForegroundPackage("com.android.launcher").overlayCommand

        assertTrue(controller.isOverlayCommandCurrent(hide))
        controller.observeForegroundPackage("com.shopee.id")
        assertFalse(controller.isOverlayCommandCurrent(hide))
    }

    @Test
    fun overlayCommandsAreNotCurrentAfterSessionStops() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        val show = controller.observeForegroundPackage("com.whatsapp").overlayCommand
        controller.stop()

        assertFalse(controller.isOverlayCommandCurrent(show))
        assertFalse(controller.isOverlayCommandCurrent(FocusOverlayCommand.Hide))
    }


    @Test
    fun temporaryAccessStartsOnlyWhenSessionIsRunningAndGateIsReleased() {
        val store = FocusSessionStateStore()
        assertTrue(store.updateAccessDurationMinutes(5))
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        val outcome = controller.startTemporaryAccess(nowElapsedRealtimeMillis = 1_000L)

        assertEquals(TemporaryAccessStartOutcome.STARTED, outcome)
        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, controller.current().phase)
        assertEquals(FocusAccessTimerStatus.ACTIVE, store.snapshot().accessTimerSnapshot.status)
        assertEquals(301_000L, store.snapshot().accessTimerSnapshot.deadlineElapsedRealtimeMillis)
    }

    @Test
    fun temporaryAccessIsRejectedWhenSelectedTargetGateIsStillActive() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        controller.observeForegroundPackage("com.whatsapp")

        val outcome = controller.startTemporaryAccess(nowElapsedRealtimeMillis = 1_000L)

        assertEquals(TemporaryAccessStartOutcome.FOCUS_GATE_ACTIVE, outcome)
        assertEquals(FocusAccessTimerStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
        assertFalse(controller.current().phase == FocusPhase.TEMP_ACCESS_ACTIVE)
    }

    @Test
    fun temporaryAccessIsRejectedWhenOverlayRemovalIsNotConfirmed() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)

        val outcome = controller.startTemporaryAccess(nowElapsedRealtimeMillis = 1_000L)

        assertEquals(TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_REMOVED, outcome)
        assertEquals(FocusAccessTimerStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun temporaryAccessIsRejectedWhenFocusSessionIsNotRunning() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))

        val outcome = controller.startTemporaryAccess(nowElapsedRealtimeMillis = 1_000L)

        assertEquals(TemporaryAccessStartOutcome.SESSION_NOT_RUNNING, outcome)
        assertEquals(FocusAccessTimerStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun targetOpenedDuringTemporaryAccessIsGatedImmediatelyAtExpiry() {
        val store = FocusSessionStateStore()
        assertTrue(store.updateAccessDurationMinutes(5))
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(nowElapsedRealtimeMillis = 10_000L),
        )

        val foreground = controller.observeForegroundPackage("com.whatsapp")
        assertEquals(FocusOverlayCommand.None, foreground.overlayCommand)
        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, foreground.snapshot.phase)

        val expired = controller.reconcileAccessTimer(nowElapsedRealtimeMillis = 310_000L)

        assertTrue(expired.expiredNow)
        assertEquals(FocusAccessTimerStatus.EXPIRED, expired.snapshot.status)
        assertEquals(FocusPhase.GATE_REQUIRED, controller.current().phase)
        assertEquals(FocusOverlayCommand.Show("com.whatsapp"), expired.overlayCommand)
    }

    @Test
    fun expiryWithoutForegroundTargetWaitsForNextTargetObservation() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(nowElapsedRealtimeMillis = 10_000L),
        )

        val expired = controller.reconcileAccessTimer(nowElapsedRealtimeMillis = 910_000L)

        assertTrue(expired.expiredNow)
        assertEquals(FocusOverlayCommand.None, expired.overlayCommand)
        assertEquals(FocusPhase.FOCUSING, controller.current().phase)

        val nextTarget = controller.observeForegroundPackage("com.whatsapp")
        assertEquals(FocusOverlayCommand.Show("com.whatsapp"), nextTarget.overlayCommand)
    }

    @Test
    fun runtimeFailureInterruptsTimerAndDoesNotGrantFreshDuration() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(nowElapsedRealtimeMillis = 20_000L),
        )

        controller.markRuntimeLimited()

        assertEquals(FocusSessionRuntimeStatus.LIMITED, store.snapshot().sessionStatus)
        assertEquals(FocusAccessTimerStatus.INTERRUPTED, store.snapshot().accessTimerSnapshot.status)
        assertFalse(controller.reconcileAccessTimer(nowElapsedRealtimeMillis = 500_000L).expiredNow)
        assertEquals(FocusAccessTimerStatus.INTERRUPTED, store.snapshot().accessTimerSnapshot.status)
    }

}
