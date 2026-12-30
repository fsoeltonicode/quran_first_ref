package com.quranfirst.app.application.focus

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusDiagnosticRecorderTest {
    @Test
    fun recorderKeepsOnlyTheConfiguredNumberOfMostRecentEvents() {
        val recorder = FocusDiagnosticRecorder(capacity = 2)
        recorder.record("FIRST", "RECORDED", "first")
        recorder.record("SECOND", "RECORDED", "second")
        recorder.record("THIRD", "RECORDED", "third")

        val snapshot = recorder.snapshot()

        assertEquals(2, snapshot.events.size)
        assertEquals(listOf("SECOND", "THIRD"), snapshot.events.map { it.code })
        assertEquals(1, snapshot.droppedEventCount)
    }

    @Test
    fun recorderBoundsEventFields() {
        val recorder = FocusDiagnosticRecorder(capacity = 1)
        recorder.record("C".repeat(100), "S".repeat(100), "D".repeat(500))

        val event = recorder.snapshot().events.single()

        assertEquals(64, event.code.length)
        assertEquals(40, event.status.length)
        assertEquals(240, event.detail.length)
        assertTrue(event.occurredAtUtc.isNotBlank())
    }
}
