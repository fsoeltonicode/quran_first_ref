package com.quranfirst.app.application.focus

import com.quranfirst.app.domain.focus.FocusAccessTimer
import com.quranfirst.app.domain.focus.FocusAccessTimerSnapshot
import com.quranfirst.app.domain.focus.FocusAccessTimerStatus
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

data class FocusSessionRuntimeSnapshot(
    val sessionStatus: FocusSessionRuntimeStatus = FocusSessionRuntimeStatus.STOPPED,
    val overlayStatus: BlockingOverlayRuntimeStatus = BlockingOverlayRuntimeStatus.NOT_ATTACHED,
    val accessDurationMinutes: Int = FocusAccessTimer.DEFAULT_DURATION_MINUTES,
    val accessTimerSnapshot: FocusAccessTimerSnapshot = FocusAccessTimerSnapshot(),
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

    fun updateAccessTimer(snapshot: FocusAccessTimerSnapshot) {
        update { current ->
            if (current.accessTimerSnapshot == snapshot) current
            else current.copy(accessTimerSnapshot = snapshot)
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
                current.accessTimerSnapshot.status == FocusAccessTimerStatus.ACTIVE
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
