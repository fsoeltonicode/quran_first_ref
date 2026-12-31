package com.quranfirst.app.application.focus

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
        val firstShow = controller.observeForegroundPackage("com.whatsapp")
            .overlayCommand as FocusOverlayCommand.Show

        val result = controller.observeForegroundPackage("com.shopee.id")
        val secondShow = result.overlayCommand as FocusOverlayCommand.Show

        assertEquals("com.shopee.id", secondShow.targetPackage)
        assertTrue(secondShow.operationId > firstShow.operationId)
    }

    @Test
    fun unrelatedAppAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.android.launcher")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide(), result.overlayCommand)
    }

    @Test
    fun QuranFirstForegroundAfterTargetRequestsOverlayRemoval() {
        val controller = FocusSessionController("com.quranfirst.app")
        controller.start(setOf("com.whatsapp"))
        controller.observeForegroundPackage("com.whatsapp")

        val result = controller.observeForegroundPackage("com.quranfirst.app")

        assertEquals(FocusPhase.FOCUSING, result.snapshot.phase)
        assertEquals(FocusOverlayCommand.Hide(), result.overlayCommand)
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
        assertFalse(controller.isOverlayCommandCurrent(FocusOverlayCommand.Hide()))
    }


    @Test
    fun temporaryAccessStartsOnlyWhenSessionIsRunningAndGateIsReleased() {
        val store = FocusSessionStateStore()
        assertTrue(store.updateAccessDurationMinutes(5))
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertTrue(controller.recordAppForegroundForTimerRequest(1_000L))

        val outcome = controller.startTemporaryAccess(
            nowElapsedRealtimeMillis = 1_000L,
            requiredCapabilitiesReady = true,
        )

        assertEquals(TemporaryAccessStartOutcome.STARTED, outcome)
        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, controller.current().phase)
        assertEquals(FocusTimerRuntimeStatus.ACTIVE, store.snapshot().accessTimerSnapshot.status)
        assertEquals(300L, store.snapshot().accessTimerSnapshot.remainingSeconds)
    }

    @Test
    fun temporaryAccessIsRejectedWhenSelectedTargetGateIsStillActive() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        controller.observeForegroundPackage("com.whatsapp")

        val outcome = controller.startTemporaryAccess(
            nowElapsedRealtimeMillis = 1_000L,
            requiredCapabilitiesReady = true,
        )

        assertEquals(TemporaryAccessStartOutcome.FOCUS_GATE_ACTIVE, outcome)
        assertEquals(FocusTimerRuntimeStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
        assertFalse(controller.current().phase == FocusPhase.TEMP_ACCESS_ACTIVE)
    }

    @Test
    fun temporaryAccessIsRejectedWhenOverlayRemovalIsNotConfirmed() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)

        val outcome = controller.startTemporaryAccess(
            nowElapsedRealtimeMillis = 1_000L,
            requiredCapabilitiesReady = true,
        )

        assertEquals(TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_REMOVED, outcome)
        assertEquals(FocusTimerRuntimeStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun temporaryAccessIsRejectedWhenFocusSessionIsNotRunning() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))

        val outcome = controller.startTemporaryAccess(
            nowElapsedRealtimeMillis = 1_000L,
            requiredCapabilitiesReady = true,
        )

        assertEquals(TemporaryAccessStartOutcome.SESSION_NOT_RUNNING, outcome)
        assertEquals(FocusTimerRuntimeStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun targetOpenedDuringTemporaryAccessIsGatedImmediatelyAtExpiry() {
        val store = FocusSessionStateStore()
        assertTrue(store.updateAccessDurationMinutes(5))
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertTrue(controller.recordAppForegroundForTimerRequest(10_000L))
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(
                nowElapsedRealtimeMillis = 10_000L,
                requiredCapabilitiesReady = true,
            ),
        )

        val foreground = controller.observeForegroundPackage("com.whatsapp")
        assertEquals(FocusOverlayCommand.None, foreground.overlayCommand)
        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, foreground.snapshot.phase)

        val expired = controller.reconcileAccessTimer(nowElapsedRealtimeMillis = 310_000L)

        assertTrue(expired.expiredNow)
        assertEquals(FocusTimerRuntimeStatus.EXPIRED, expired.snapshot.status)
        assertEquals(FocusPhase.GATE_REQUIRED, controller.current().phase)
        assertEquals(FocusOverlayCommand.Show("com.whatsapp"), expired.overlayCommand)
    }

    @Test
    fun expiryWithoutForegroundTargetWaitsForNextTargetObservation() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertTrue(controller.recordAppForegroundForTimerRequest(10_000L))
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(
                nowElapsedRealtimeMillis = 10_000L,
                requiredCapabilitiesReady = true,
            ),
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
        assertTrue(controller.recordAppForegroundForTimerRequest(20_000L))
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(
                nowElapsedRealtimeMillis = 20_000L,
                requiredCapabilitiesReady = true,
            ),
        )

        controller.markRuntimeLimited()

        assertEquals(FocusSessionRuntimeStatus.LIMITED, store.snapshot().sessionStatus)
        assertEquals(FocusTimerRuntimeStatus.INTERRUPTED, store.snapshot().accessTimerSnapshot.status)
        assertFalse(controller.reconcileAccessTimer(nowElapsedRealtimeMillis = 500_000L).expiredNow)
        assertEquals(FocusTimerRuntimeStatus.INTERRUPTED, store.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun temporaryAccessRequiresFreshNonTargetForegroundEvidence() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        assertEquals(
            TemporaryAccessStartOutcome.FOREGROUND_NOT_CONFIRMED,
            controller.startTemporaryAccess(1_000L, requiredCapabilitiesReady = true),
        )
        assertTrue(controller.recordAppForegroundForTimerRequest(1_000L))
        assertEquals(
            TemporaryAccessStartOutcome.FOREGROUND_OBSERVATION_STALE,
            controller.startTemporaryAccess(7_000L, requiredCapabilitiesReady = true),
        )
    }

    @Test
    fun temporaryAccessRequiresCapabilitiesToBeConfirmedAtRequestTime() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        assertTrue(controller.recordAppForegroundForTimerRequest(1_000L))

        assertEquals(
            TemporaryAccessStartOutcome.CAPABILITIES_NOT_READY,
            controller.startTemporaryAccess(1_000L, requiredCapabilitiesReady = false),
        )
    }

    @Test
    fun overlayRemovalWithoutCompletedDrawFailsClosed() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        assertEquals(
            FocusOverlayCommand.Show("com.whatsapp"),
            controller.observeForegroundPackage("com.whatsapp", 1_000L).overlayCommand,
        )
        assertTrue(controller.confirmOverlayAttached("com.whatsapp"))
        val hide = controller.observeForegroundPackage("com.quranfirst.app", 2_000L).overlayCommand
            as FocusOverlayCommand.Hide
        assertEquals(FocusOverlayCommand.Hide(hide.operationId), hide)
        assertEquals(
            OverlayRemovalConfirmationResult.OVERLAY_NOT_DRAWN,
            controller.confirmOverlayRemoved(hide.operationId),
        )
        assertEquals(FocusSessionRuntimeStatus.LIMITED, store.snapshot().sessionStatus)
        assertEquals(BlockingOverlayRuntimeStatus.NOT_ATTACHED, store.snapshot().overlayStatus)
        assertEquals(
            TemporaryAccessStartOutcome.SESSION_NOT_RUNNING,
            controller.startTemporaryAccess(2_000L, requiredCapabilitiesReady = true),
        )
    }

    @Test
    fun overlayDrawMustBeConfirmedBeforeRemovalCanReleaseTimer() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        controller.observeForegroundPackage("com.whatsapp", 1_000L)
        assertTrue(controller.confirmOverlayAttached("com.whatsapp"))
        assertTrue(controller.confirmOverlayDrawn("com.whatsapp"))
        assertEquals(BlockingOverlayRuntimeStatus.DRAW_CONFIRMED, store.snapshot().overlayStatus)

        val hide = controller.observeForegroundPackage("com.quranfirst.app", 2_000L).overlayCommand
            as FocusOverlayCommand.Hide
        assertEquals(FocusOverlayCommand.Hide(hide.operationId), hide)
        assertEquals(
            OverlayRemovalConfirmationResult.CONFIRMED,
            controller.confirmOverlayRemoved(hide.operationId),
        )
        assertTrue(controller.recordAppForegroundForTimerRequest(2_500L))
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(2_500L, requiredCapabilitiesReady = true),
        )
    }

    @Test
    fun pendingOverlayHidePreventsTimerGrant() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        controller.observeForegroundPackage("com.whatsapp", 1_000L)
        controller.observeForegroundPackage("com.quranfirst.app", 2_000L)

        assertEquals(
            TemporaryAccessStartOutcome.OVERLAY_OPERATION_PENDING,
            controller.startTemporaryAccess(2_000L, requiredCapabilitiesReady = true),
        )
    }

    @Test
    fun repeatedTargetGateRequiresFreshDrawEvidenceForEachCycle() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        val firstGate = controller.observeForegroundPackage("com.whatsapp", 1_000L)
        val firstShow = firstGate.overlayCommand as FocusOverlayCommand.Show
        assertTrue(controller.confirmOverlayAttached("com.whatsapp", firstShow.operationId))
        assertTrue(controller.confirmOverlayDrawn("com.whatsapp", firstShow.operationId))
        val firstHide = controller.observeForegroundPackage("com.quranfirst.app", 2_000L)
            .overlayCommand as FocusOverlayCommand.Hide
        assertEquals(
            OverlayRemovalConfirmationResult.CONFIRMED,
            controller.confirmOverlayRemoved(firstHide.operationId),
        )

        val secondGate = controller.observeForegroundPackage("com.whatsapp", 3_000L)
        val secondShow = secondGate.overlayCommand as FocusOverlayCommand.Show
        assertTrue(secondShow.operationId > firstShow.operationId)
        assertFalse(controller.confirmOverlayAttached("com.whatsapp", firstShow.operationId))
        assertTrue(controller.confirmOverlayAttached("com.whatsapp", secondShow.operationId))
        // A late frame callback from the first gate must not confirm the second.
        assertFalse(controller.confirmOverlayDrawn("com.whatsapp", firstShow.operationId))
        val secondHide = controller.observeForegroundPackage("com.quranfirst.app", 4_000L)
            .overlayCommand as FocusOverlayCommand.Hide

        assertEquals(
            OverlayRemovalConfirmationResult.OVERLAY_NOT_DRAWN,
            controller.confirmOverlayRemoved(secondHide.operationId),
        )
        assertEquals(FocusSessionRuntimeStatus.LIMITED, store.snapshot().sessionStatus)
    }

    @Test
    fun staleOverlayHideConfirmationCannotConfirmALaterGateCycle() {
        val store = FocusSessionStateStore()
        val controller = FocusSessionController("com.quranfirst.app", store)
        controller.start(setOf("com.whatsapp"))
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)

        val firstShow = controller.observeForegroundPackage("com.whatsapp", 1_000L)
            .overlayCommand as FocusOverlayCommand.Show
        assertTrue(controller.confirmOverlayAttached("com.whatsapp", firstShow.operationId))
        assertTrue(controller.confirmOverlayDrawn("com.whatsapp", firstShow.operationId))
        val firstHide = controller.observeForegroundPackage("com.quranfirst.app", 2_000L)
            .overlayCommand as FocusOverlayCommand.Hide

        val secondShow = controller.observeForegroundPackage("com.whatsapp", 3_000L)
            .overlayCommand as FocusOverlayCommand.Show
        assertTrue(controller.confirmOverlayAttached("com.whatsapp", secondShow.operationId))
        assertTrue(controller.confirmOverlayDrawn("com.whatsapp", secondShow.operationId))
        val secondHide = controller.observeForegroundPackage("com.quranfirst.app", 4_000L)
            .overlayCommand as FocusOverlayCommand.Hide

        assertTrue(secondHide.operationId > firstHide.operationId)
        assertEquals(
            OverlayRemovalConfirmationResult.STALE_OPERATION,
            controller.confirmOverlayRemoved(firstHide.operationId),
        )
        assertEquals(BlockingOverlayRuntimeStatus.DRAW_CONFIRMED, store.snapshot().overlayStatus)
        assertEquals(
            OverlayRemovalConfirmationResult.CONFIRMED,
            controller.confirmOverlayRemoved(secondHide.operationId),
        )
    }

}

