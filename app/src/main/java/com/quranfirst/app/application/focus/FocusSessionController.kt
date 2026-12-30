package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimer
import com.quranfirst.app.domain.focus.FocusAccessTimerReconciliation
import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
import com.quranfirst.app.domain.focus.FocusEngine
import com.quranfirst.app.domain.focus.FocusPhase
import com.quranfirst.app.domain.focus.FocusSnapshot

sealed interface FocusOverlayCommand {
    data class Show(val targetPackage: String) : FocusOverlayCommand
    data object Hide : FocusOverlayCommand
    data object None : FocusOverlayCommand
}

data class FocusSessionTransition(
    val snapshot: FocusSnapshot,
    val overlayCommand: FocusOverlayCommand,
)

enum class TemporaryAccessStartOutcome {
    STARTED,
    SESSION_NOT_RUNNING,
    FOCUS_GATE_ACTIVE,
    OVERLAY_NOT_CONFIRMED_REMOVED,
    TIMER_ALREADY_ACTIVE,
}

data class FocusAccessTimerTick(
    val snapshot: FocusTimerRuntimeSnapshot,
    val expiredNow: Boolean,
    val overlayCommand: FocusOverlayCommand = FocusOverlayCommand.None,
)

/**
 * Application-layer owner of focus decisions for the bounded Android prototype.
 * Platform services execute the returned overlay command; they do not decide
 * whether a foreground observation requires a gate or whether access is released.
 */
class FocusSessionController(
    ownPackageName: String,
    private val runtimeStateStore: FocusSessionStateStore = FocusSessionStateStore(),
) {
    private val engine = FocusEngine(ownPackageName)
    private val accessTimer = FocusAccessTimer()

    @Synchronized
    fun start(targetPackages: Set<String>): FocusSnapshot {
        val configuredMinutes = runtimeStateStore.snapshot().accessDurationMinutes
        val snapshot = engine.start(targetPackages)
        runtimeStateStore.updateAccessTimer(accessTimer.reset(configuredMinutes).toRuntimeSnapshot())
        return snapshot
    }

    @Synchronized
    fun observeForegroundPackage(packageName: String): FocusSessionTransition {
        val previous = engine.current()
        val current = engine.onForegroundPackage(packageName)
        val command = when {
            current.phase == FocusPhase.GATE_REQUIRED &&
                current.lastTargetPackage != null &&
                (previous.phase != FocusPhase.GATE_REQUIRED ||
                    previous.lastTargetPackage != current.lastTargetPackage) ->
                FocusOverlayCommand.Show(current.lastTargetPackage)

            previous.phase == FocusPhase.GATE_REQUIRED &&
                current.phase != FocusPhase.GATE_REQUIRED ->
                FocusOverlayCommand.Hide

            else -> FocusOverlayCommand.None
        }
        return FocusSessionTransition(current, command)
    }

    @Synchronized
    fun onTaskRemoved(): FocusSnapshot = engine.onTaskRemoved()

    @Synchronized
    fun markRuntimeLimited(): FocusSnapshot {
        val timerSnapshot = accessTimer.interrupt()
        runtimeStateStore.updateAccessTimer(timerSnapshot.toRuntimeSnapshot())
        return engine.markRuntimeLimited().also {
            runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        }
    }

    /**
     * Start temporary access only after the platform release condition is
     * confirmed. This controller checks the app-owned state; the Android
     * adapter separately rechecks required system capabilities before calling.
     */
    @Synchronized
    fun startTemporaryAccess(nowElapsedRealtimeMillis: Long): TemporaryAccessStartOutcome {
        val runtime = runtimeStateStore.snapshot()
        if (runtime.sessionStatus != FocusSessionRuntimeStatus.RUNNING) {
            return TemporaryAccessStartOutcome.SESSION_NOT_RUNNING
        }
        if (accessTimer.snapshot().status == FocusAccessTimerStatus.ACTIVE) {
            return TemporaryAccessStartOutcome.TIMER_ALREADY_ACTIVE
        }
        if (engine.current().phase != FocusPhase.FOCUSING) {
            return TemporaryAccessStartOutcome.FOCUS_GATE_ACTIVE
        }
        if (runtime.overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED) {
            return TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_REMOVED
        }

        val timerSnapshot = accessTimer.start(
            durationMinutes = runtime.accessDurationMinutes,
            nowElapsedRealtimeMillis = nowElapsedRealtimeMillis,
        )
        engine.beginTemporaryAccess()
        runtimeStateStore.updateAccessTimer(timerSnapshot.toRuntimeSnapshot())
        return TemporaryAccessStartOutcome.STARTED
    }

    /**
     * Reconciles against the monotonic clock. Delayed service polling cannot
     * extend access because the controller compares the actual deadline.
     */
    @Synchronized
    fun reconcileAccessTimer(nowElapsedRealtimeMillis: Long): FocusAccessTimerTick {
        val before = accessTimer.snapshot()
        if (before.status != FocusAccessTimerStatus.ACTIVE) {
            return FocusAccessTimerTick(before.toRuntimeSnapshot(), expiredNow = false)
        }

        val runtime = runtimeStateStore.snapshot()
        if (runtime.sessionStatus != FocusSessionRuntimeStatus.RUNNING ||
            engine.current().phase != FocusPhase.TEMP_ACCESS_ACTIVE
        ) {
            val interrupted = accessTimer.interrupt()
            runtimeStateStore.updateAccessTimer(interrupted.toRuntimeSnapshot())
            return FocusAccessTimerTick(interrupted.toRuntimeSnapshot(), expiredNow = false)
        }

        val reconciliation: FocusAccessTimerReconciliation =
            accessTimer.reconcile(nowElapsedRealtimeMillis)
        runtimeStateStore.updateAccessTimer(reconciliation.snapshot.toRuntimeSnapshot())
        if (!reconciliation.expiredNow) {
            return FocusAccessTimerTick(reconciliation.snapshot.toRuntimeSnapshot(), expiredNow = false)
        }

        val focusSnapshot = engine.expireTemporaryAccess()
        val overlayCommand = if (
            focusSnapshot.phase == FocusPhase.GATE_REQUIRED &&
            focusSnapshot.lastTargetPackage != null
        ) {
            FocusOverlayCommand.Show(focusSnapshot.lastTargetPackage)
        } else {
            FocusOverlayCommand.None
        }
        return FocusAccessTimerTick(
            snapshot = reconciliation.snapshot.toRuntimeSnapshot(),
            expiredNow = true,
            overlayCommand = overlayCommand,
        )
    }

    @Synchronized
    fun isOverlayCommandCurrent(command: FocusOverlayCommand): Boolean {
        val snapshot = engine.current()
        return when (command) {
            is FocusOverlayCommand.Show ->
                snapshot.phase == FocusPhase.GATE_REQUIRED &&
                    snapshot.lastTargetPackage == command.targetPackage
            FocusOverlayCommand.Hide -> snapshot.phase == FocusPhase.FOCUSING
            FocusOverlayCommand.None -> false
        }
    }

    @Synchronized
    fun current(): FocusSnapshot = engine.current()

    @Synchronized
    fun stop(): FocusSnapshot {
        val runtimeStatus = runtimeStateStore.snapshot().sessionStatus
        val timerSnapshot = accessTimer.snapshot()
        if (runtimeStatus == FocusSessionRuntimeStatus.LIMITED &&
            timerSnapshot.status == FocusAccessTimerStatus.INTERRUPTED
        ) {
            runtimeStateStore.updateAccessTimer(timerSnapshot.toRuntimeSnapshot())
        } else {
            runtimeStateStore.updateAccessTimer(
                accessTimer.reset(runtimeStateStore.snapshot().accessDurationMinutes).toRuntimeSnapshot(),
            )
        }
        return engine.stop()
    }
}


private fun com.quranfirst.app.domain.focus.FocusAccessTimerSnapshot.toRuntimeSnapshot() =
    FocusTimerRuntimeSnapshot(
        status = when (status) {
            FocusAccessTimerStatus.IDLE -> FocusTimerRuntimeStatus.IDLE
            FocusAccessTimerStatus.ACTIVE -> FocusTimerRuntimeStatus.ACTIVE
            FocusAccessTimerStatus.EXPIRED -> FocusTimerRuntimeStatus.EXPIRED
            FocusAccessTimerStatus.INTERRUPTED -> FocusTimerRuntimeStatus.INTERRUPTED
        },
        durationMinutes = durationMinutes,
        remainingSeconds = remainingSeconds,
    )
