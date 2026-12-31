package com.quranfirst.app.application.focus

import java.time.Instant
import java.util.ArrayDeque

internal data class FocusDiagnosticRecorderSnapshot(
    val events: List<FocusDiagnosticEvent>,
    val droppedEventCount: Int,
)

/**
 * Bounded process-local diagnostic storage. Callers are responsible for
 * supplying aggregate, package-free event content.
 */
internal class FocusDiagnosticRecorder(
    private val capacity: Int = 100,
    private val onRecord: (FocusDiagnosticEvent) -> Unit = {},
) {
    private val lock = Any()
    private val events = ArrayDeque<FocusDiagnosticEvent>()
    private var droppedEventCount = 0

    init {
        require(capacity > 0) { "Diagnostic capacity must be positive." }
    }

    fun record(code: String, status: String, detail: String) {
        synchronized(lock) {
            if (events.size >= capacity) {
                events.removeFirst()
                droppedEventCount += 1
            }
            val event = FocusDiagnosticEvent(
                occurredAtUtc = Instant.now().toString(),
                code = code.take(64),
                status = status.take(40),
                detail = detail.take(240),
            )
            events.addLast(event)
            runCatching { onRecord(event) }
        }
    }

    fun snapshot(): FocusDiagnosticRecorderSnapshot = synchronized(lock) {
        FocusDiagnosticRecorderSnapshot(events.toList(), droppedEventCount)
    }
}
