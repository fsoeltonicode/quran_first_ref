package com.quranfirst.app.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.file.Files

class DiagnosticLoggerTest {
    @Test
    fun exportsOnlyAllowlistedTechnicalEvents() {
        val directory = Files.createTempDirectory("qf-diagnostics").toFile()
        try {
            val logger = DiagnosticLogger(directory)
            logger.record(DiagnosticLogger.Event.APP_CREATED)
            logger.record(DiagnosticLogger.Event.MIC_PERMISSION_DENIED)
            logger.record(DiagnosticLogger.Event.CAPTURE_INTERRUPTED)

            val exported = logger.exportText()
            assertTrue(exported.contains("APP_CREATED"))
            assertTrue(exported.contains("MIC_PERMISSION_DENIED"))
            assertTrue(exported.contains("CAPTURE_INTERRUPTED"))
            assertFalse(exported.contains("PCM"))
            assertFalse(exported.contains("transcript"))
        } finally {
            directory.deleteRecursively()
        }
    }

    @Test
    fun rotatesOldLogAtConfiguredBound() {
        val directory = Files.createTempDirectory("qf-diagnostics-rotation").toFile()
        try {
            val logger = DiagnosticLogger(directory)
            repeat(20_000) { logger.record(DiagnosticLogger.Event.APP_RESUMED) }

            val exported = logger.exportText()
            assertTrue(exported.contains("APP_RESUMED"))
            assertTrue(directory.resolve("diagnostic.log").length() < 256 * 1024L)
            assertTrue(directory.resolve("diagnostic.log.1").exists())
        } finally {
            directory.deleteRecursively()
        }
    }
}
