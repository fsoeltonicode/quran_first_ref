package com.quranfirst.app.application.focus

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
