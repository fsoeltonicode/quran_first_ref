package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessRecovery
import com.quranfirst.app.domain.focus.FocusAccessRecoveryCheckpoint
import com.quranfirst.app.domain.focus.FocusAccessRecoveryStatus
import com.quranfirst.app.domain.focus.FocusAccessTimer
import com.quranfirst.app.domain.focus.FocusAccessTimerReconciliation
import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
import com.quranfirst.app.domain.focus.FocusEngine
import com.quranfirst.app.domain.focus.FocusPhase
import com.quranfirst.app.domain.focus.FocusSnapshot
import java.util.UUID

sealed interface FocusOverlayCommand {
    data class Show(
        val targetPackage: String,
        val operationId: Long = 0L,
    ) : FocusOverlayCommand
    data class Hide(val operationId: Long = 0L) : FocusOverlayCommand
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
    OVERLAY_OPERATION_PENDING,
    OVERLAY_NOT_CONFIRMED_REMOVED,
    OVERLAY_NOT_CONFIRMED_DRAWN,
    FOREGROUND_NOT_CONFIRMED,
    FOREGROUND_OBSERVATION_STALE,
    CAPABILITIES_NOT_READY,
    TIMER_ALREADY_ACTIVE,
    STORAGE_FAILURE,
}

enum class OverlayRemovalConfirmationResult {
    CONFIRMED,
    OVERLAY_NOT_DRAWN,
    STORAGE_FAILURE,
    STALE_OPERATION,
}

data class FocusAccessTimerTick(
    val snapshot: FocusTimerRuntimeSnapshot,
    val expiredNow: Boolean,
    val overlayCommand: FocusOverlayCommand = FocusOverlayCommand.None,
    val storageFailure: Boolean = false,
)

/**
 * Application-layer owner of focus transitions and durable session/grant state.
 * Repository methods are synchronous and therefore every production caller
 * must execute this controller on the Focus monitor worker, never the main thread.
 */
class FocusSessionController(
    private val ownPackageName: String,
    private val runtimeStateStore: FocusSessionStateStore = FocusSessionStateStore(),
    private val repository: FocusSessionRepository? = null,
) {
    private val engine = FocusEngine(ownPackageName)
    private val accessTimer = FocusAccessTimer()
    private var persistedCheckpoint: FocusSessionCheckpoint? = null
    private var pendingOverlayCommand: FocusOverlayCommand? = null
    private var currentGateTargetPackage: String? = null
    private var currentGateOperationId: Long? = null
    private var nextOverlayOperationId = 0L
    private var currentHideOperationId: Long? = null
    private var nextHideOperationId = 0L
    private var currentGateRequiredVisibleOverlay = false
    private var currentGateOverlayDrawConfirmed = false
    /** Only a target/non-target classification is retained, never a package ID. */
    private var foregroundIsSelectedTarget: Boolean? = null
    private var foregroundObservedAtElapsedRealtimeMillis: Long? = null

    @Synchronized
    fun start(
        targetPackages: Set<String>,
        context: FocusSessionStartContext? = null,
    ): FocusSnapshot {
        clearReleaseEvidence()
        val configuredMinutes = runtimeStateStore.snapshot().accessDurationMinutes
        val checkpoint = if (repository != null) {
            val start = requireNotNull(context) { "Konteks waktu sesi wajib tersedia." }
            FocusSessionCheckpoint(
                sessionId = start.sessionId,
                startedAtWallClockMillis = start.startedAtWallClockMillis,
                startedAtElapsedRealtimeMillis = start.startedAtElapsedRealtimeMillis,
                bootCount = start.bootCount,
                sessionStatus = SESSION_RUNNING,
                accessDurationMinutes = configuredMinutes,
                timerStatus = FocusAccessTimerStatus.IDLE.name,
                grantId = null,
                deadlineElapsedRealtimeMillis = null,
                grantStartedAtWallClockMillis = null,
                grantDeadlineWallClockMillis = null,
                lastObservedWallClockMillis = start.startedAtWallClockMillis,
                overlayStatus = BlockingOverlayRuntimeStatus.UNKNOWN.name,
                selectedTargetPackageIds = targetPackages.toSet(),
            ).also(repository::saveActiveSession)
        } else {
            null
        }

        val snapshot = engine.start(targetPackages)
        persistedCheckpoint = checkpoint
        runtimeStateStore.updateAccessTimer(accessTimer.reset(configuredMinutes).toRuntimeSnapshot())
        return snapshot
    }

    @Synchronized
    fun restoreActiveSession(
        nowElapsedRealtimeMillis: Long,
        nowWallClockMillis: Long,
        currentBootCount: Int,
    ): FocusSessionRestoreOutcome {
        val checkpoint = try {
            repository?.loadActiveSession()
        } catch (_: Exception) {
            runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
            return FocusSessionRestoreOutcome.FAIL_CLOSED
        } ?: return FocusSessionRestoreOutcome.NO_SESSION
        return restoreSession(
            checkpoint = checkpoint,
            nowElapsedRealtimeMillis = nowElapsedRealtimeMillis,
            nowWallClockMillis = nowWallClockMillis,
            currentBootCount = currentBootCount,
        )
    }

    @Synchronized
    fun restoreSession(
        checkpoint: FocusSessionCheckpoint,
        nowElapsedRealtimeMillis: Long,
        nowWallClockMillis: Long,
        currentBootCount: Int,
    ): FocusSessionRestoreOutcome {
        if (checkpoint.sessionStatus != SESSION_RUNNING ||
            checkpoint.sessionId.isBlank() ||
            checkpoint.selectedTargetPackageIds.isEmpty() ||
            ownPackageName in checkpoint.selectedTargetPackageIds ||
            checkpoint.selectedTargetPackageIds.any(String::isBlank) ||
            checkpoint.selectedTargetPackageIds.size != checkpoint.selectedTargetPackageIds.distinct().size ||
            checkpoint.accessDurationMinutes !in FocusAccessTimer.AVAILABLE_DURATION_MINUTES ||
            checkpoint.bootCount < 0 ||
            checkpoint.startedAtWallClockMillis < 0L ||
            checkpoint.startedAtElapsedRealtimeMillis < 0L ||
            nowElapsedRealtimeMillis < 0L ||
            nowWallClockMillis < 0L ||
            currentBootCount < 0
        ) {
            failClosed(checkpoint)
            return FocusSessionRestoreOutcome.FAIL_CLOSED
        }

        var restored = checkpoint.copy(
            overlayStatus = BlockingOverlayRuntimeStatus.UNKNOWN.name,
            lastObservedWallClockMillis = maxOf(checkpoint.lastObservedWallClockMillis, nowWallClockMillis),
        )
        var temporaryAccessActive = false
        var outcome = FocusSessionRestoreOutcome.RESTORED

        when (checkpoint.timerStatus) {
            FocusAccessTimerStatus.IDLE.name -> {
                if (checkpoint.grantId != null ||
                    checkpoint.deadlineElapsedRealtimeMillis != null ||
                    checkpoint.grantStartedAtWallClockMillis != null ||
                    checkpoint.grantDeadlineWallClockMillis != null
                ) {
                    failClosed(checkpoint)
                    return FocusSessionRestoreOutcome.FAIL_CLOSED
                }
                accessTimer.reset(checkpoint.accessDurationMinutes)
            }

            FocusAccessTimerStatus.ACTIVE.name -> {
                val grantId = checkpoint.grantId
                val elapsedDeadline = checkpoint.deadlineElapsedRealtimeMillis
                val wallStart = checkpoint.grantStartedAtWallClockMillis
                val wallDeadline = checkpoint.grantDeadlineWallClockMillis
                if (grantId.isNullOrBlank() || elapsedDeadline == null ||
                    wallStart == null || wallDeadline == null ||
                    (currentBootCount != checkpoint.bootCount && wallStart < checkpoint.startedAtWallClockMillis) ||
                    checkpoint.lastObservedWallClockMillis < wallStart
                ) {
                    failClosed(checkpoint)
                    return FocusSessionRestoreOutcome.FAIL_CLOSED
                }
                val recovery = FocusAccessRecovery.recover(
                    checkpoint = FocusAccessRecoveryCheckpoint(
                        grantId = grantId,
                        durationMinutes = checkpoint.accessDurationMinutes,
                        deadlineElapsedRealtimeMillis = elapsedDeadline,
                        startedAtWallClockMillis = wallStart,
                        deadlineWallClockMillis = wallDeadline,
                        lastObservedWallClockMillis = checkpoint.lastObservedWallClockMillis,
                        bootCount = checkpoint.bootCount,
                    ),
                    nowElapsedRealtimeMillis = nowElapsedRealtimeMillis,
                    nowWallClockMillis = nowWallClockMillis,
                    currentBootCount = currentBootCount,
                )
                when (recovery.status) {
                    FocusAccessRecoveryStatus.RESTORE_ACTIVE -> {
                        val remainingMillis = requireNotNull(recovery.remainingMillis)
                        val restoredElapsedDeadline = if (currentBootCount == checkpoint.bootCount) {
                            elapsedDeadline
                        } else {
                            runCatching { Math.addExact(nowElapsedRealtimeMillis, remainingMillis) }
                                .getOrElse {
                                    failClosed(checkpoint)
                                    return FocusSessionRestoreOutcome.FAIL_CLOSED
                                }
                        }
                        accessTimer.restoreActive(
                            durationMinutes = checkpoint.accessDurationMinutes,
                            originalDeadlineElapsedRealtimeMillis = restoredElapsedDeadline,
                            nowElapsedRealtimeMillis = nowElapsedRealtimeMillis,
                        )
                        temporaryAccessActive = true
                        restored = restored.copy(
                            bootCount = currentBootCount,
                            deadlineElapsedRealtimeMillis = restoredElapsedDeadline,
                        )
                    }
                    FocusAccessRecoveryStatus.EXPIRED -> {
                        accessTimer.restoreExpired(checkpoint.accessDurationMinutes)
                        restored = restored.copy(timerStatus = FocusAccessTimerStatus.EXPIRED.name)
                        outcome = FocusSessionRestoreOutcome.EXPIRED_GRANT
                    }
                    FocusAccessRecoveryStatus.FAIL_CLOSED -> {
                        failClosed(checkpoint)
                        return FocusSessionRestoreOutcome.FAIL_CLOSED
                    }
                }
            }

            FocusAccessTimerStatus.EXPIRED.name -> {
                accessTimer.restoreExpired(checkpoint.accessDurationMinutes)
                outcome = FocusSessionRestoreOutcome.EXPIRED_GRANT
            }

            FocusAccessTimerStatus.INTERRUPTED.name -> {
                failClosed(checkpoint)
                return FocusSessionRestoreOutcome.FAIL_CLOSED
            }

            else -> {
                failClosed(checkpoint)
                return FocusSessionRestoreOutcome.FAIL_CLOSED
            }
        }

        try {
            repository?.saveActiveSession(restored)
        } catch (_: Exception) {
            failClosed(checkpoint)
            return FocusSessionRestoreOutcome.FAIL_CLOSED
        }

        persistedCheckpoint = restored
        clearReleaseEvidence()
        runtimeStateStore.restoreAccessDurationMinutes(checkpoint.accessDurationMinutes)
        engine.restoreSession(checkpoint.selectedTargetPackageIds, temporaryAccessActive)
        runtimeStateStore.updateAccessTimer(accessTimer.snapshot().toRuntimeSnapshot())
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
        runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        return outcome
    }

    @Synchronized
    fun observeForegroundPackage(
        packageName: String,
        nowElapsedRealtimeMillis: Long? = null,
    ): FocusSessionTransition {
        val previous = engine.current()
        val current = engine.onForegroundPackage(packageName)
        if (nowElapsedRealtimeMillis != null && nowElapsedRealtimeMillis >= 0L) {
            foregroundIsSelectedTarget = packageName in current.targetPackages
            foregroundObservedAtElapsedRealtimeMillis = nowElapsedRealtimeMillis
        }

        val command = when {
            current.phase == FocusPhase.GATE_REQUIRED &&
                current.lastTargetPackage != null &&
                (previous.phase != FocusPhase.GATE_REQUIRED ||
                    previous.lastTargetPackage != current.lastTargetPackage) ->
                newOverlayShowCommand(current.lastTargetPackage)

            previous.phase == FocusPhase.GATE_REQUIRED &&
                current.phase != FocusPhase.GATE_REQUIRED ->
                newOverlayHideCommand()

            else -> FocusOverlayCommand.None
        }

        when (command) {
            is FocusOverlayCommand.Show -> {
                // Every new gate cycle needs fresh draw evidence, even when the
                // same target package is entered again.
                currentGateTargetPackage = command.targetPackage
                currentGateOperationId = command.operationId
                currentGateRequiredVisibleOverlay = true
                currentGateOverlayDrawConfirmed = false
                pendingOverlayCommand = command
            }
            is FocusOverlayCommand.Hide -> {
                currentHideOperationId = command.operationId
                pendingOverlayCommand = command
            }
            FocusOverlayCommand.None -> Unit
        }
        return FocusSessionTransition(current, command)
    }

    /**
     * A real tap handled by Quran First's UI is the freshest positive signal
     * that the app window is currently interactive. This never clears a gate,
     * pending overlay operation, or a selected-target foreground state.
     */
    @Synchronized
    fun recordAppForegroundForTimerRequest(nowElapsedRealtimeMillis: Long): Boolean {
        val runtime = runtimeStateStore.snapshot()
        if (nowElapsedRealtimeMillis < 0L ||
            runtime.sessionStatus != FocusSessionRuntimeStatus.RUNNING ||
            runtime.overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED ||
            pendingOverlayCommand != null ||
            engine.current().phase != FocusPhase.FOCUSING
        ) {
            return false
        }
        foregroundIsSelectedTarget = false
        foregroundObservedAtElapsedRealtimeMillis = nowElapsedRealtimeMillis
        return true
    }

    /** Called after WindowManager.addView succeeds; attachment is not visibility. */
    @Synchronized
    fun confirmOverlayAttached(
        targetPackage: String,
        operationId: Long = 0L,
    ): Boolean {
        val command = FocusOverlayCommand.Show(targetPackage, operationId)
        if (pendingOverlayCommand != command || !isOverlayCommandCurrent(command)) return false
        val current = persistedCheckpoint
        if (repository != null && current == null) {
            markRuntimeLimited()
            return false
        }
        if (current != null) {
            val attached = current.copy(overlayStatus = BlockingOverlayRuntimeStatus.ATTACHED.name)
            try {
                repository?.saveActiveSession(attached)
            } catch (_: Exception) {
                markRuntimeLimited()
                return false
            }
            persistedCheckpoint = attached
        }
        pendingOverlayCommand = null
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.ATTACHED)
        return true
    }

    /**
     * A frame-commit callback on hardware-accelerated API 29+ (or a post-OnDraw
     * fallback on older or software-rendered views) confirms an app-observable draw traversal for the
     * attached overlay. It is not an attestation that every pixel reached the
     * display or that another app is fully interactive.
     */
    @Synchronized
    fun confirmOverlayDrawn(
        targetPackage: String,
        operationId: Long = 0L,
    ): Boolean {
        val current = engine.current()
        if (currentGateOperationId != operationId ||
            current.phase != FocusPhase.GATE_REQUIRED ||
            current.lastTargetPackage != targetPackage ||
            runtimeStateStore.snapshot().overlayStatus != BlockingOverlayRuntimeStatus.ATTACHED
        ) return false

        val checkpoint = persistedCheckpoint
        if (repository != null && checkpoint == null) {
            markRuntimeLimited()
            return false
        }
        if (checkpoint != null) {
            val drawn = checkpoint.copy(overlayStatus = BlockingOverlayRuntimeStatus.DRAW_CONFIRMED.name)
            try {
                repository?.saveActiveSession(drawn)
            } catch (_: Exception) {
                markRuntimeLimited()
                return false
            }
            persistedCheckpoint = drawn
        }
        currentGateTargetPackage = targetPackage
        currentGateRequiredVisibleOverlay = true
        currentGateOverlayDrawConfirmed = true
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.DRAW_CONFIRMED)
        return true
    }

    /** Persist confirmed removal before the release condition can be accepted. */
    @Synchronized
    fun confirmOverlayRemoved(operationId: Long? = null): OverlayRemovalConfirmationResult {
        val pending = pendingOverlayCommand
        if (pending != null) {
            val pendingHide = pending as? FocusOverlayCommand.Hide
                ?: return OverlayRemovalConfirmationResult.STALE_OPERATION
            if (operationId == null || pendingHide.operationId != operationId) {
                return OverlayRemovalConfirmationResult.STALE_OPERATION
            }
        } else if (operationId != null && currentHideOperationId != operationId) {
            return OverlayRemovalConfirmationResult.STALE_OPERATION
        }
        val checkpoint = persistedCheckpoint
        if (repository != null && checkpoint == null) {
            markRuntimeLimited()
            return OverlayRemovalConfirmationResult.STORAGE_FAILURE
        }
        if (checkpoint != null) {
            val removed = checkpoint.copy(overlayStatus = BlockingOverlayRuntimeStatus.NOT_ATTACHED.name)
            try {
                repository?.saveActiveSession(removed)
            } catch (_: Exception) {
                markRuntimeLimited()
                return OverlayRemovalConfirmationResult.STORAGE_FAILURE
            }
            persistedCheckpoint = removed
        }
        pendingOverlayCommand = null
        currentHideOperationId = null
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)

        if (currentGateRequiredVisibleOverlay && !currentGateOverlayDrawConfirmed) {
            markRuntimeLimited()
            return OverlayRemovalConfirmationResult.OVERLAY_NOT_DRAWN
        }
        return OverlayRemovalConfirmationResult.CONFIRMED
    }

    @Synchronized
    fun onTaskRemoved(): FocusSnapshot = engine.onTaskRemoved()

    @Synchronized
    fun markRuntimeLimited(): FocusSnapshot {
        val timerSnapshot = accessTimer.interrupt()
        runtimeStateStore.updateAccessTimer(timerSnapshot.toRuntimeSnapshot())
        persistedCheckpoint?.let { current ->
            val limited = current.copy(
                sessionStatus = SESSION_LIMITED,
                timerStatus = FocusAccessTimerStatus.INTERRUPTED.name,
                deadlineElapsedRealtimeMillis = null,
                overlayStatus = runtimeStateStore.snapshot().overlayStatus.name,
                lastObservedWallClockMillis = maxOf(current.lastObservedWallClockMillis, System.currentTimeMillis()),
            )
            runCatching { repository?.saveActiveSession(limited) }
            persistedCheckpoint = limited
        }
        return engine.markRuntimeLimited().also {
            runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        }
    }

    /**
     * The durable grant is committed before the controller publishes ACTIVE.
     * If persistence fails, the timer is reset and no new grant is exposed.
     */
    @Synchronized
    fun startTemporaryAccess(
        nowElapsedRealtimeMillis: Long,
        nowWallClockMillis: Long = System.currentTimeMillis(),
        currentBootCount: Int = persistedCheckpoint?.bootCount ?: 0,
        requiredCapabilitiesReady: Boolean = false,
    ): TemporaryAccessStartOutcome {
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
        if (pendingOverlayCommand != null) {
            return TemporaryAccessStartOutcome.OVERLAY_OPERATION_PENDING
        }
        if (runtime.overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED) {
            return TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_REMOVED
        }
        if (currentGateRequiredVisibleOverlay && !currentGateOverlayDrawConfirmed) {
            return TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_DRAWN
        }
        if (!requiredCapabilitiesReady) {
            return TemporaryAccessStartOutcome.CAPABILITIES_NOT_READY
        }
        val foregroundAt = foregroundObservedAtElapsedRealtimeMillis
            ?: return TemporaryAccessStartOutcome.FOREGROUND_NOT_CONFIRMED
        if (foregroundIsSelectedTarget != false) {
            return TemporaryAccessStartOutcome.FOREGROUND_NOT_CONFIRMED
        }
        if (nowElapsedRealtimeMillis < foregroundAt ||
            nowElapsedRealtimeMillis - foregroundAt > FOREGROUND_OBSERVATION_MAX_AGE_MILLIS
        ) {
            return TemporaryAccessStartOutcome.FOREGROUND_OBSERVATION_STALE
        }

        val timerSnapshot = accessTimer.start(
            durationMinutes = runtime.accessDurationMinutes,
            nowElapsedRealtimeMillis = nowElapsedRealtimeMillis,
        )
        val current = persistedCheckpoint
        if (repository != null && current == null) {
            accessTimer.reset(runtime.accessDurationMinutes)
            return TemporaryAccessStartOutcome.STORAGE_FAILURE
        }
        if (current != null) {
            val durationMillis = runtime.accessDurationMinutes.toLong() * 60_000L
            val updated = current.copy(
                timerStatus = FocusAccessTimerStatus.ACTIVE.name,
                grantId = UUID.randomUUID().toString(),
                deadlineElapsedRealtimeMillis = requireNotNull(timerSnapshot.deadlineElapsedRealtimeMillis),
                grantStartedAtWallClockMillis = nowWallClockMillis,
                grantDeadlineWallClockMillis = Math.addExact(nowWallClockMillis, durationMillis),
                lastObservedWallClockMillis = maxOf(current.lastObservedWallClockMillis, nowWallClockMillis),
                bootCount = currentBootCount,
            )
            try {
                repository?.saveActiveSession(updated)
            } catch (_: Exception) {
                accessTimer.reset(runtime.accessDurationMinutes)
                return TemporaryAccessStartOutcome.STORAGE_FAILURE
            }
            persistedCheckpoint = updated
        }

        engine.beginTemporaryAccess()
        currentGateTargetPackage = null
        currentGateOperationId = null
        currentHideOperationId = null
        currentGateRequiredVisibleOverlay = false
        currentGateOverlayDrawConfirmed = false
        pendingOverlayCommand = null
        foregroundIsSelectedTarget = null
        foregroundObservedAtElapsedRealtimeMillis = null
        runtimeStateStore.updateAccessTimer(timerSnapshot.toRuntimeSnapshot())
        return TemporaryAccessStartOutcome.STARTED
    }

    /**
     * Reconcile against elapsedRealtime and durably advance the checkpoint.
     * Expiry is committed before an overlay-restoration command is returned.
     */
    @Synchronized
    fun reconcileAccessTimer(
        nowElapsedRealtimeMillis: Long,
        nowWallClockMillis: Long = System.currentTimeMillis(),
    ): FocusAccessTimerTick {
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
        val current = persistedCheckpoint
        if (repository != null && current == null) {
            return storageFailure(reconciliation.snapshot.durationMinutes)
        }
        if (current != null) {
            val updated = if (reconciliation.expiredNow) {
                current.copy(
                    timerStatus = FocusAccessTimerStatus.EXPIRED.name,
                    deadlineElapsedRealtimeMillis = null,
                    lastObservedWallClockMillis = maxOf(current.lastObservedWallClockMillis, nowWallClockMillis),
                )
            } else if (nowWallClockMillis - current.lastObservedWallClockMillis >= WALL_CLOCK_CHECKPOINT_INTERVAL_MILLIS) {
                current.copy(lastObservedWallClockMillis = nowWallClockMillis)
            } else {
                current
            }
            if (updated != current) {
                try {
                    repository?.saveActiveSession(updated)
                } catch (_: Exception) {
                    return storageFailure(reconciliation.snapshot.durationMinutes)
                }
                persistedCheckpoint = updated
            }
        }

        runtimeStateStore.updateAccessTimer(reconciliation.snapshot.toRuntimeSnapshot())
        if (!reconciliation.expiredNow) {
            return FocusAccessTimerTick(reconciliation.snapshot.toRuntimeSnapshot(), expiredNow = false)
        }

        val focusSnapshot = engine.expireTemporaryAccess()
        val overlayCommand = if (
            focusSnapshot.phase == FocusPhase.GATE_REQUIRED &&
            focusSnapshot.lastTargetPackage != null
        ) {
            newOverlayShowCommand(focusSnapshot.lastTargetPackage)
        } else {
            FocusOverlayCommand.None
        }
        if (overlayCommand is FocusOverlayCommand.Show) {
            currentGateTargetPackage = overlayCommand.targetPackage
            currentGateOperationId = overlayCommand.operationId
            currentGateRequiredVisibleOverlay = true
            currentGateOverlayDrawConfirmed = false
            pendingOverlayCommand = overlayCommand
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
                    snapshot.lastTargetPackage == command.targetPackage &&
                    currentGateOperationId == command.operationId
            is FocusOverlayCommand.Hide ->
                snapshot.phase == FocusPhase.FOCUSING &&
                    currentHideOperationId == command.operationId
            FocusOverlayCommand.None -> false
        }
    }

    /**
     * Persistently invalidate an existing checkpoint when required Android
     * capabilities cannot be re-established. This never creates a new grant.
     */
    @Synchronized
    fun invalidateActiveSession() {
        val current = persistedCheckpoint ?: runCatching {
            repository?.loadActiveSession()
        }.getOrNull() ?: return
        val limited = current.copy(
            sessionStatus = SESSION_LIMITED,
            timerStatus = FocusAccessTimerStatus.INTERRUPTED.name,
            deadlineElapsedRealtimeMillis = null,
            lastObservedWallClockMillis = maxOf(
                current.lastObservedWallClockMillis,
                System.currentTimeMillis(),
            ),
            overlayStatus = BlockingOverlayRuntimeStatus.UNKNOWN.name,
        )
        runCatching { repository?.saveActiveSession(limited) }
        persistedCheckpoint = limited
        accessTimer.restoreInterrupted(current.accessDurationMinutes)
        engine.markRuntimeLimited()
        runtimeStateStore.updateAccessTimer(accessTimer.snapshot().toRuntimeSnapshot())
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
        runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
    }

    @Synchronized
    fun current(): FocusSnapshot = engine.current()

    @Synchronized
    fun currentSessionStartedAtWallClockMillis(): Long? = persistedCheckpoint?.startedAtWallClockMillis

    /**
     * Persisted state is deleted only for an explicit Stop action. Service
     * destruction after system process death must leave the checkpoint intact.
     */
    @Synchronized
    fun stop(clearPersistedSession: Boolean = false): FocusSnapshot {
        if (clearPersistedSession) {
            repository?.deleteActiveSession()
            persistedCheckpoint = null
            clearReleaseEvidence()
        }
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

    private fun newOverlayShowCommand(targetPackage: String): FocusOverlayCommand.Show {
        val command = FocusOverlayCommand.Show(targetPackage, nextOverlayOperationId)
        nextOverlayOperationId += 1L
        return command
    }

    private fun newOverlayHideCommand(): FocusOverlayCommand.Hide {
        val command = FocusOverlayCommand.Hide(nextHideOperationId)
        nextHideOperationId += 1L
        return command
    }

    private fun clearReleaseEvidence() {
        pendingOverlayCommand = null
        currentGateTargetPackage = null
        currentGateOperationId = null
        currentHideOperationId = null
        currentGateRequiredVisibleOverlay = false
        currentGateOverlayDrawConfirmed = false
        foregroundIsSelectedTarget = null
        foregroundObservedAtElapsedRealtimeMillis = null
    }

    private fun failClosed(checkpoint: FocusSessionCheckpoint) {
        clearReleaseEvidence()
        accessTimer.restoreInterrupted(checkpoint.accessDurationMinutes)
        engine.markRuntimeLimited()
        runtimeStateStore.updateAccessTimer(accessTimer.snapshot().toRuntimeSnapshot())
        runtimeStateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
        runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        val limited = checkpoint.copy(
            sessionStatus = SESSION_LIMITED,
            timerStatus = FocusAccessTimerStatus.INTERRUPTED.name,
            deadlineElapsedRealtimeMillis = null,
            overlayStatus = BlockingOverlayRuntimeStatus.UNKNOWN.name,
        )
        runCatching { repository?.saveActiveSession(limited) }
        persistedCheckpoint = limited
    }

    private fun storageFailure(durationMinutes: Int): FocusAccessTimerTick {
        val interrupted = accessTimer.restoreInterrupted(durationMinutes)
        engine.markRuntimeLimited()
        runtimeStateStore.updateAccessTimer(interrupted.toRuntimeSnapshot())
        runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        persistedCheckpoint?.let { current ->
            val limited = current.copy(
                sessionStatus = SESSION_LIMITED,
                timerStatus = FocusAccessTimerStatus.INTERRUPTED.name,
                deadlineElapsedRealtimeMillis = null,
                lastObservedWallClockMillis = maxOf(current.lastObservedWallClockMillis, System.currentTimeMillis()),
            )
            runCatching { repository?.saveActiveSession(limited) }
            persistedCheckpoint = limited
        }
        return FocusAccessTimerTick(
            snapshot = interrupted.toRuntimeSnapshot().copy(durationMinutes = durationMinutes),
            expiredNow = false,
            storageFailure = true,
        )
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

    companion object {
        private const val FOREGROUND_OBSERVATION_MAX_AGE_MILLIS = 5_000L
        private const val SESSION_RUNNING = "RUNNING"
        private const val SESSION_LIMITED = "LIMITED"
        private const val WALL_CLOCK_CHECKPOINT_INTERVAL_MILLIS = 15_000L
    }
}
