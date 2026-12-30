package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimer

import java.util.concurrent.CopyOnWriteArraySet

enum class FocusSessionRuntimeStatus {
    STOPPED,
    STARTING,
    RUNNING,
    LIMITED,
}

enum class BlockingOverlayRuntimeStatus {
    NOT_ATTACHED,
    ATTACHED,
    FAILED,
    UNKNOWN,
}

enum class FocusTimerRuntimeStatus {
    IDLE,
    ACTIVE,
    EXPIRED,
    INTERRUPTED,
}

data class FocusTimerRuntimeSnapshot(
    val status: FocusTimerRuntimeStatus = FocusTimerRuntimeStatus.IDLE,
    val durationMinutes: Int = 15,
    val remainingSeconds: Long? = null,
)

data class FocusSessionRuntimeSnapshot(
    val sessionStatus: FocusSessionRuntimeStatus = FocusSessionRuntimeStatus.STOPPED,
    val overlayStatus: BlockingOverlayRuntimeStatus = BlockingOverlayRuntimeStatus.NOT_ATTACHED,
    val accessDurationMinutes: Int = 15,
    val accessTimerSnapshot: FocusTimerRuntimeSnapshot = FocusTimerRuntimeSnapshot(),
)

/**
 * Process-local, application-owned runtime state shared explicitly by the
 * Activity, application coordinator, and started service. It replaces mutable
 * state on the Service companion object and is intentionally not persisted.
 */
class FocusSessionStateStore {
    private val lock = Any()
    private val observers = CopyOnWriteArraySet<(FocusSessionRuntimeSnapshot) -> Unit>()

    @Volatile
    private var currentSnapshot = FocusSessionRuntimeSnapshot()

    fun snapshot(): FocusSessionRuntimeSnapshot = currentSnapshot

    fun updateSessionStatus(status: FocusSessionRuntimeStatus) {
        update { it.copy(sessionStatus = status) }
    }

    fun updateOverlayStatus(status: BlockingOverlayRuntimeStatus) {
        update { it.copy(overlayStatus = status) }
    }

    fun updateAccessTimer(snapshot: FocusTimerRuntimeSnapshot) {
        update { current ->
            if (current.accessTimerSnapshot == snapshot) current
            else current.copy(accessTimerSnapshot = snapshot)
        }
    }

    /** Restore the duration belonging to an already-persisted active session. */
    fun restoreAccessDurationMinutes(minutes: Int) {
        require(minutes in FocusAccessTimer.AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        update { current ->
            current.copy(
                accessDurationMinutes = minutes,
                accessTimerSnapshot = current.accessTimerSnapshot.copy(durationMinutes = minutes),
            )
        }
    }

    /**
     * The feasibility prototype keeps this preference in process memory only.
     * It can be changed only when the user-started Focus service is stopped.
     */
    fun updateAccessDurationMinutes(minutes: Int): Boolean {
        require(minutes in FocusAccessTimer.AVAILABLE_DURATION_MINUTES) {
            "Durasi akses tidak didukung."
        }
        var accepted = false
        update { current ->
            if (current.sessionStatus != FocusSessionRuntimeStatus.STOPPED ||
                current.accessTimerSnapshot.status == FocusTimerRuntimeStatus.ACTIVE
            ) {
                current
            } else {
                accepted = true
                current.copy(
                    accessDurationMinutes = minutes,
                    accessTimerSnapshot = current.accessTimerSnapshot.copy(
                        durationMinutes = minutes,
                    ),
                )
            }
        }
        return accepted
    }

    fun observe(observer: (FocusSessionRuntimeSnapshot) -> Unit): AutoCloseable {
        observers += observer
        runCatching { observer(snapshot()) }
        return AutoCloseable { observers -= observer }
    }

    private fun update(
        reducer: (FocusSessionRuntimeSnapshot) -> FocusSessionRuntimeSnapshot,
    ) {
        val updated = synchronized(lock) {
            reducer(currentSnapshot).also { currentSnapshot = it }
        }
        observers.forEach { observer -> runCatching { observer(updated) } }
    }
}
