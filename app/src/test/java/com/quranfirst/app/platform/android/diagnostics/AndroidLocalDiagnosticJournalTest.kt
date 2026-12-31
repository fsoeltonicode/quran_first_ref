package com.quranfirst.app.platform.android.diagnostics

import com.quranfirst.app.application.focus.FocusDiagnosticEvent
import com.quranfirst.app.diagnostics.TilawaSessionFeedback
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AndroidLocalDiagnosticJournalTest {
    @Test
    fun eventsSurviveJournalRecreationAndKeepSessionIdentity() {
        val directory = Files.createTempDirectory("quran-first-diagnostics").toFile()
        try {
            val first = AndroidLocalDiagnosticJournal(directory, "session-one")
            first.record("APP_PROCESS_START", "STARTED", "Application process started.")

            val second = AndroidLocalDiagnosticJournal(directory, "session-two")
            second.record("APP_FOREGROUND", "ACTIVE", "Application entered foreground.")

            val events = second.snapshot()
            assertEquals(2, events.size)
            assertEquals("session-one", events[0].sessionId)
            assertEquals("session-two", events[1].sessionId)
            assertEquals("APP_PROCESS_START", events[0].code)
            assertEquals("APP_FOREGROUND", events[1].code)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun eventInputIsBoundedAndTechnicalTokensAreNormalized() {
        val directory = Files.createTempDirectory("quran-first-diagnostics").toFile()
        try {
            val journal = AndroidLocalDiagnosticJournal(directory, "session")
            journal.record(
                FocusDiagnosticEvent(
                    occurredAtUtc = "2026-12-31T00:00:00Z",
                    code = "tilawa session feedback",
                    status = "partially accurate",
                    detail = "A detail with newline\nand unsupported symbols ☺.",
                ),
            )

            val event = journal.snapshot().single()
            assertEquals("TILAWASESSIONFEEDBACK", event.code)
            assertEquals("PARTIALLYACCURATE", event.status)
            assertTrue(event.detail.length <= 160)
            assertTrue(!event.detail.contains("com.whatsapp"))
            assertTrue('\n' !in event.detail)
            assertEquals("session", event.sessionId)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun tilawaFeedbackIsLinkedToItsCompletedActivitySession() {
        val directory = Files.createTempDirectory("quran-first-diagnostics").toFile()
        try {
            val journal = AndroidLocalDiagnosticJournal(directory, "app-session")
            val activitySessionId = "12345678-1234-1234-1234-123456789abc"
            journal.recordTilawaFeedback(activitySessionId, TilawaSessionFeedback.PARTIALLY_ACCURATE)

            val event = journal.snapshot().single()
            assertEquals("TILAWA_SESSION_FEEDBACK", event.code)
            assertEquals("PARTIALLY_ACCURATE", event.status)
            assertEquals("app-session", event.sessionId)
            assertEquals(activitySessionId, event.relatedSessionId)
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun journalRotatesToOnePreviousFileWhenBoundIsReached() {
        val directory = Files.createTempDirectory("quran-first-diagnostics").toFile()
        try {
            val journal = AndroidLocalDiagnosticJournal(directory, "session", maxFileBytes = 1024L)
            repeat(12) { index ->
                journal.record("EVENT_$index", "RECORDED", "Diagnostic event number $index.")
            }

            val events = journal.snapshot()
            assertTrue(events.isNotEmpty())
            assertEquals("EVENT_11", events.last().code)
            assertTrue((directory.listFiles()?.size ?: 0) <= 2)
        } finally {
            directory.deleteRecursively()
        }
    }
}
