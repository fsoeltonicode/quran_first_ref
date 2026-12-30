package com.quranfirst.app.application.focus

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

/**
 * Application-layer owner of focus decisions for the bounded Android prototype.
 * Platform services execute the returned overlay command; they do not decide
 * whether a foreground observation requires a gate.
 */
class FocusSessionController(
    ownPackageName: String,
    private val runtimeStateStore: FocusSessionStateStore = FocusSessionStateStore(),
) {
    private val engine = FocusEngine(ownPackageName)

    @Synchronized
    fun start(targetPackages: Set<String>): FocusSnapshot = engine.start(targetPackages)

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
    fun markRuntimeLimited(): FocusSnapshot =
        engine.markRuntimeLimited().also {
            runtimeStateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        }

    /**
     * Allows the Android adapter to reject queued commands that became stale
     * without inspecting domain state directly.
     */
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
    fun stop(): FocusSnapshot = engine.stop()
}
