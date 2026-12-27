package com.quranfirst.app.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportJsonTest {
    @Test
    fun encodesDeviceAndBuildMetadata() {
        val json = DiagnosticReportJson.encode(sampleReport())
        assertTrue(json.contains("\"appVersion\": \"0.1.0\""))
        assertTrue(json.contains("\"model\": \"Test Phone\""))
        assertTrue(json.contains("\"sdkInt\": 36"))
        assertTrue(json.contains("\"status\": \"NOT_IMPLEMENTED\""))
    }

    @Test
    fun escapesJsonControlCharacters() {
        val json = DiagnosticReportJson.encode(sampleReport().copy(deviceModel = "Phone \"A\"\nModel"))
        assertTrue(json.contains("Phone \\\"A\\\"\\nModel"))
    }

    @Test
    fun declaresPrivateUserDataExcluded() {
        val json = DiagnosticReportJson.encode(sampleReport())
        assertTrue(json.contains("\"userDataIncluded\": false"))
        assertTrue(json.contains("\"audioIncluded\": false"))
        assertTrue(json.contains("\"selectedAppIdentifiersIncluded\": false"))
        assertFalse(json.contains("selectedAppPackageName"))
        assertFalse(json.contains("transcriptText"))
    }

    private fun sampleReport() = DiagnosticReport(
        generatedAtUtc = "2026-12-27T10:00:00Z",
        appVersion = "0.1.0",
        gitCommit = "test-sha",
        deviceManufacturer = "Test",
        deviceModel = "Test Phone",
        androidRelease = "16",
        sdkInt = 36,
        prototypeStage = "TEST",
        checks = listOf(DiagnosticCheck("OVERLAY", "NOT_IMPLEMENTED", "Not part of this build.")),
    )
}
