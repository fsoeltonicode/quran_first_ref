package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
import com.quranfirst.app.domain.focus.FocusPhase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusSessionRecoveryIntegrationTest {
    @Test
    fun sameBootProcessDeathRestoresSameGrantAndOriginalElapsedDeadline() {
        val repository = MemoryFocusSessionRepository()
        val original = startGrant(repository, bootCount = 7)
        val restoredStore = FocusSessionStateStore()
        val restoredController = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = restoredStore,
            repository = repository,
        )

        val result = restoredController.restoreActiveSession(
            nowElapsedRealtimeMillis = 130_000L,
            nowWallClockMillis = 1_125_000L,
            currentBootCount = 7,
        )

        assertEquals(FocusSessionRestoreOutcome.RESTORED, result)
        assertEquals(FocusPhase.TEMP_ACCESS_ACTIVE, restoredController.current().phase)
        assertEquals(5, restoredStore.snapshot().accessDurationMinutes)
        assertEquals(FocusTimerRuntimeStatus.ACTIVE, restoredStore.snapshot().accessTimerSnapshot.status)
        assertEquals(180L, restoredStore.snapshot().accessTimerSnapshot.remainingSeconds)
        val saved = requireNotNull(repository.active)
        assertEquals(original.sessionId, saved.sessionId)
        assertEquals(original.grantId, saved.grantId)
        assertEquals(original.deadlineElapsedRealtimeMillis, saved.deadlineElapsedRealtimeMillis)
        assertEquals(original.grantDeadlineWallClockMillis, saved.grantDeadlineWallClockMillis)
    }

    @Test
    fun rebootRestoresSameGrantAndRebasesOnlyMonotonicDeadline() {
        val repository = MemoryFocusSessionRepository()
        val original = startGrant(repository, bootCount = 7)
        val restoredStore = FocusSessionStateStore()
        val restoredController = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = restoredStore,
            repository = repository,
        )

        val result = restoredController.restoreActiveSession(
            nowElapsedRealtimeMillis = 30_000L,
            nowWallClockMillis = 1_125_000L,
            currentBootCount = 8,
        )

        assertEquals(FocusSessionRestoreOutcome.RESTORED, result)
        val saved = requireNotNull(repository.active)
        assertEquals(original.grantId, saved.grantId)
        assertEquals(original.grantStartedAtWallClockMillis, saved.grantStartedAtWallClockMillis)
        assertEquals(original.grantDeadlineWallClockMillis, saved.grantDeadlineWallClockMillis)
        assertEquals(210_000L, saved.deadlineElapsedRealtimeMillis)
        assertEquals(8, saved.bootCount)
        assertEquals(180L, restoredStore.snapshot().accessTimerSnapshot.remainingSeconds)
    }

    @Test
    fun rebootAfterOriginalDeadlineExpiresRatherThanIssuingNewGrant() {
        val repository = MemoryFocusSessionRepository()
        val original = startGrant(repository, bootCount = 7)
        val restoredStore = FocusSessionStateStore()
        val restoredController = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = restoredStore,
            repository = repository,
        )

        val result = restoredController.restoreSession(
            checkpoint = original,
            nowElapsedRealtimeMillis = 30_000L,
            nowWallClockMillis = 1_400_000L,
            currentBootCount = 8,
        )

        assertEquals(FocusSessionRestoreOutcome.EXPIRED_GRANT, result)
        assertEquals(FocusPhase.FOCUSING, restoredController.current().phase)
        assertEquals(FocusTimerRuntimeStatus.EXPIRED, restoredStore.snapshot().accessTimerSnapshot.status)
        assertEquals(original.grantId, repository.active!!.grantId)
        assertEquals(FocusAccessTimerStatus.EXPIRED.name, repository.active!!.timerStatus)
    }

    @Test
    fun explicitStopDeletesSessionAndGrantSoNothingCanBeRestored() {
        val repository = MemoryFocusSessionRepository()
        startGrant(repository, bootCount = 7)
        val controller = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = FocusSessionStateStore(),
            repository = repository,
        )
        controller.stop(clearPersistedSession = true)

        assertNull(repository.active)
        val nextProcess = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = FocusSessionStateStore(),
            repository = repository,
        )
        assertEquals(
            FocusSessionRestoreOutcome.NO_SESSION,
            nextProcess.restoreActiveSession(50_000L, 1_500_000L, 8),
        )
    }

    @Test
    fun userRequestedExitAndSuppressionBothDenyAutomaticRecovery() {
        assertFalse(
            FocusRecoveryAdmissionPolicy.mayResume(
                recoverySuppressed = false,
                lastExitReason = USER_REQUESTED_EXIT,
                userRequestedStopReason = USER_REQUESTED_EXIT,
            ),
        )
        assertFalse(
            FocusRecoveryAdmissionPolicy.mayResume(
                recoverySuppressed = true,
                lastExitReason = null,
                userRequestedStopReason = USER_REQUESTED_EXIT,
            ),
        )
        assertTrue(
            FocusRecoveryAdmissionPolicy.mayResume(
                recoverySuppressed = false,
                lastExitReason = LOW_MEMORY_EXIT,
                userRequestedStopReason = USER_REQUESTED_EXIT,
            ),
        )
    }

    @Test
    fun interruptedCheckpointCannotRestoreOldGrant() {
        val repository = MemoryFocusSessionRepository()
        val original = startGrant(repository, bootCount = 7)
        val stopped = original.copy(
            sessionStatus = "LIMITED",
            timerStatus = FocusAccessTimerStatus.INTERRUPTED.name,
            deadlineElapsedRealtimeMillis = null,
        )
        val restoredStore = FocusSessionStateStore()
        val controller = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = restoredStore,
            repository = repository,
        )

        assertEquals(
            FocusSessionRestoreOutcome.FAIL_CLOSED,
            controller.restoreSession(stopped, 30_000L, 1_125_000L, 7),
        )
        assertEquals(FocusSessionRuntimeStatus.LIMITED, restoredStore.snapshot().sessionStatus)
        assertEquals(FocusTimerRuntimeStatus.INTERRUPTED, restoredStore.snapshot().accessTimerSnapshot.status)
    }

    @Test
    fun lostRecoveryCapabilityInvalidatesOldGrantInsteadOfResumingIt() {
        val repository = MemoryFocusSessionRepository()
        val original = startGrant(repository, bootCount = 7)
        val controller = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = FocusSessionStateStore(),
            repository = repository,
        )

        controller.invalidateActiveSession()

        assertEquals("LIMITED", repository.active!!.sessionStatus)
        assertEquals(FocusAccessTimerStatus.INTERRUPTED.name, repository.active!!.timerStatus)
        assertEquals(original.grantId, repository.active!!.grantId)
        val nextProcess = FocusSessionController(
            ownPackageName = OWN_PACKAGE,
            runtimeStateStore = FocusSessionStateStore(),
            repository = repository,
        )
        assertEquals(
            FocusSessionRestoreOutcome.FAIL_CLOSED,
            nextProcess.restoreActiveSession(30_000L, 1_125_000L, 8),
        )
    }

    @Test
    fun failedGrantCheckpointNeverPublishesActiveTimer() {
        val repository = MemoryFocusSessionRepository()
        val store = FocusSessionStateStore()
        val controller = FocusSessionController(OWN_PACKAGE, store, repository)
        controller.start(
            setOf(TARGET_PACKAGE),
            FocusSessionStartContext("session-1", 1_000_000L, 5_000L, 7),
        )
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
        assertTrue(controller.recordAppForegroundForTimerRequest(10_000L))
        repository.failWrites = true

        val outcome = controller.startTemporaryAccess(
            nowElapsedRealtimeMillis = 10_000L,
            nowWallClockMillis = 1_005_000L,
            currentBootCount = 7,
            requiredCapabilitiesReady = true,
        )

        assertEquals(TemporaryAccessStartOutcome.STORAGE_FAILURE, outcome)
        assertEquals(FocusTimerRuntimeStatus.IDLE, store.snapshot().accessTimerSnapshot.status)
        assertEquals(FocusPhase.FOCUSING, controller.current().phase)
    }

    private fun startGrant(
        repository: MemoryFocusSessionRepository,
        bootCount: Int,
    ): FocusSessionCheckpoint {
        val store = FocusSessionStateStore()
        assertTrue(store.updateAccessDurationMinutes(5))
        val controller = FocusSessionController(OWN_PACKAGE, store, repository)
        controller.start(
            targetPackages = setOf(TARGET_PACKAGE),
            context = FocusSessionStartContext(
                sessionId = "session-123",
                startedAtWallClockMillis = 1_000_000L,
                startedAtElapsedRealtimeMillis = 5_000L,
                bootCount = bootCount,
            ),
        )
        store.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        store.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
        assertTrue(controller.recordAppForegroundForTimerRequest(10_000L))
        assertEquals(
            TemporaryAccessStartOutcome.STARTED,
            controller.startTemporaryAccess(
                nowElapsedRealtimeMillis = 10_000L,
                nowWallClockMillis = 1_005_000L,
                currentBootCount = bootCount,
                requiredCapabilitiesReady = true,
            ),
        )
        return requireNotNull(repository.active)
    }

    private class MemoryFocusSessionRepository : FocusSessionRepository {
        var active: FocusSessionCheckpoint? = null
        var failWrites: Boolean = false

        override fun saveActiveSession(checkpoint: FocusSessionCheckpoint) {
            if (failWrites) error("simulated storage failure")
            active = checkpoint.copy(selectedTargetPackageIds = checkpoint.selectedTargetPackageIds.toSet())
        }

        override fun loadActiveSession(): FocusSessionCheckpoint? = active

        override fun deleteActiveSession() {
            active = null
        }
    }

    private companion object {
        const val OWN_PACKAGE = "com.quranfirst.app"
        const val TARGET_PACKAGE = "com.example.target"
        const val USER_REQUESTED_EXIT = 10
        const val LOW_MEMORY_EXIT = 3
    }
}
