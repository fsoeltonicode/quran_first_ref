package com.quranfirst.app.diagnostics

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DiagnosticReportJsonTest {
    @Test
    fun encodesBuildDevicePermissionAndFocusTestDetails() {
        val json = DiagnosticReportJson.encode(sampleReport())

        assertTrue(json.contains("\"reportSchemaVersion\": 3"))
        assertTrue(json.contains("\"reportType\": \"QURAN_FIRST_DIAGNOSTIC_REPORT\""))
        assertTrue(json.contains("\"versionName\": \"0.2.6\""))
        assertTrue(json.contains("\"versionCode\": 8"))
        assertTrue(json.contains("\"model\": \"Test Phone\""))
        assertTrue(json.contains("\"sdkInt\": 36"))
        assertTrue(json.contains("\"usageAccess\": \"GRANTED\""))
        assertTrue(json.contains("\"selectedAppCount\": 2"))
        assertTrue(json.contains("\"manualOverlayOutcome\": \"SHOWN\""))
        assertTrue(json.contains("\"code\": \"FOCUS_SESSION_START\""))
        assertTrue(json.contains("\"status\": \"NOT_IMPLEMENTED\""))
        assertTrue(json.contains("\"olderEventsOmitted\": 3"))
    }

    @Test
    fun escapesJsonControlCharacters() {
        val json = DiagnosticReportJson.encode(
            sampleReport().copy(
                deviceModel = "Phone \"A\"\nModel",
                events = listOf(
                    DiagnosticEvent(
                        occurredAtUtc = "2026-12-28T15:59:00Z",
                        code = "TEST_EVENT",
                        status = "NOTE",
                        detail = "Line 1\nLine 2\tTabbed",
                        sessionId = "app-session",
                        relatedSessionId = "tilawa-session",
                    ),
                ),
            ),
        )

        assertTrue(json.contains("Phone \\\"A\\\"\\nModel"))
        assertTrue(json.contains("Line 1\\nLine 2\\tTabbed"))
        assertTrue(json.contains("\"sessionId\": \"app-session\""))
        assertTrue(json.contains("\"relatedSessionId\": \"tilawa-session\""))
    }

    @Test
    fun excludesSelectedAppIdsUsageHistoryAndHardwareIdentifiers() {
        val json = DiagnosticReportJson.encode(sampleReport())

        assertTrue(json.contains("\"selectedAppIdentifiersIncluded\": false"))
        assertTrue(json.contains("\"foregroundAppIdentifiersIncluded\": false"))
        assertTrue(json.contains("\"usageHistoryIncluded\": false"))
        assertTrue(json.contains("\"deviceSerialOrHardwareIdIncluded\": false"))
        assertFalse(json.contains("com.whatsapp"))
        assertFalse(json.contains("WhatsApp"))
        assertFalse(json.contains("selectedAppPackageName"))
        assertFalse(json.contains("transcriptText"))
    }

    @Test
    fun encodesNullForegroundAgeWhenNoEventWasFound() {
        val json = DiagnosticReportJson.encode(
            sampleReport().copy(
                foregroundProbeOutcome = "NO_EVENT",
                foregroundEventAgeBucket = null,
            ),
        )
        assertTrue(json.contains("\"foregroundEventAgeBucket\": null"))
    }

    private fun sampleReport() = DiagnosticReport(
        generatedAtUtc = "2026-12-28T16:00:00Z",
        applicationId = "com.quranfirst.app",
        appVersionName = "0.2.6",
        appVersionCode = 8,
        gitCommit = "test-sha",
        buildType = "debug",
        targetSdk = 36,
        minSdk = 26,
        deviceManufacturer = "Test",
        deviceModel = "Test Phone",
        androidRelease = "16",
        sdkInt = 36,
        securityPatch = "2026-12-01",
        prototypeStage = "ANDROID_FOCUS_FEASIBILITY",
        usageAccessStatus = "GRANTED",
        overlayPermissionStatus = "GRANTED",
        notificationPermissionStatus = "GRANTED",
        notificationsEnabled = true,
        selectedAppCount = 2,
        pickerOutcome = "APP_ADDED",
        foregroundProbeOutcome = "EVENT_FOUND",
        foregroundEventAgeBucket = "10_TO_59_SECONDS",
        manualOverlayOutcome = "SHOWN",
        sessionStatus = "RUNNING",
        overlayStatus = "ATTACHED",
        events = listOf(
            DiagnosticEvent(
                occurredAtUtc = "2026-12-28T15:59:00Z",
                code = "FOCUS_SESSION_START",
                status = "STARTED",
                detail = "A focus session was requested.",
            ),
        ),
        droppedEventCount = 3,
        checks = listOf(
            DiagnosticCheck(
                "FOCUS_TIMER",
                "NOT_IMPLEMENTED",
                "Timer access has not been implemented.",
            ),
        ),
    )
}
