package com.quranfirst.app.diagnostics

data class DiagnosticCheck(val id: String, val status: String, val note: String)

data class DiagnosticEvent(
    val occurredAtUtc: String,
    val code: String,
    val status: String,
    val detail: String,
    val sessionId: String? = null,
    val relatedSessionId: String? = null,
)

data class DiagnosticReport(
    val generatedAtUtc: String,
    val applicationId: String,
    val appVersionName: String,
    val appVersionCode: Int,
    val gitCommit: String,
    val buildType: String,
    val targetSdk: Int,
    val minSdk: Int,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidRelease: String,
    val sdkInt: Int,
    val securityPatch: String,
    val prototypeStage: String,
    val usageAccessStatus: String,
    val overlayPermissionStatus: String,
    val notificationPermissionStatus: String,
    val notificationsEnabled: Boolean,
    val selectedAppCount: Int,
    val pickerOutcome: String,
    val foregroundProbeOutcome: String,
    val foregroundEventAgeBucket: String?,
    val manualOverlayOutcome: String,
    val sessionStatus: String,
    val overlayStatus: String,
    val events: List<DiagnosticEvent>,
    val droppedEventCount: Int,
    val checks: List<DiagnosticCheck>,
    val appSessionId: String? = null,
    val processMemoryUsedBytes: Long = 0L,
    val processMemoryMaxBytes: Long = 0L,
)

object DiagnosticReportJson {
    fun encode(report: DiagnosticReport): String = buildString {
        appendLine("{")
        appendLine("  \"reportSchemaVersion\": 3,")
        appendLine("  \"reportType\": \"QURAN_FIRST_DIAGNOSTIC_REPORT\",")
        appendLine("  \"generatedAtUtc\": \"" + escape(report.generatedAtUtc) + "\",")
        appendLine("  \"appSessionId\": " + (report.appSessionId?.let { "\"" + escape(it) + "\"" } ?: "null") + ",")
        appendLine("  \"application\": {")
        appendLine("    \"applicationId\": \"" + escape(report.applicationId) + "\",")
        appendLine("    \"versionName\": \"" + escape(report.appVersionName) + "\",")
        appendLine("    \"versionCode\": " + report.appVersionCode + ",")
        appendLine("    \"gitCommit\": \"" + escape(report.gitCommit) + "\",")
        appendLine("    \"buildType\": \"" + escape(report.buildType) + "\",")
        appendLine("    \"targetSdk\": " + report.targetSdk + ",")
        appendLine("    \"minSdk\": " + report.minSdk)
        appendLine("  },")
        appendLine("  \"device\": {")
        appendLine("    \"manufacturer\": \"" + escape(report.deviceManufacturer) + "\",")
        appendLine("    \"model\": \"" + escape(report.deviceModel) + "\",")
        appendLine("    \"androidRelease\": \"" + escape(report.androidRelease) + "\",")
        appendLine("    \"sdkInt\": " + report.sdkInt + ",")
        appendLine("    \"securityPatch\": \"" + escape(report.securityPatch) + "\"")
        appendLine("  },")
        appendLine("  \"processMemory\": {")
        appendLine("    \"usedBytes\": " + report.processMemoryUsedBytes + ",")
        appendLine("    \"maxBytes\": " + report.processMemoryMaxBytes)
        appendLine("  },")
        appendLine("  \"prototypeStage\": \"" + escape(report.prototypeStage) + "\",")
        appendLine("  \"permissions\": {")
        appendLine("    \"usageAccess\": \"" + escape(report.usageAccessStatus) + "\",")
        appendLine("    \"displayOverOtherApps\": \"" + escape(report.overlayPermissionStatus) + "\",")
        appendLine("    \"postNotifications\": \"" + escape(report.notificationPermissionStatus) + "\",")
        appendLine("    \"notificationsEnabled\": " + report.notificationsEnabled)
        appendLine("  },")
        appendLine("  \"focusTest\": {")
        appendLine("    \"selectedAppCount\": " + report.selectedAppCount + ",")
        appendLine("    \"pickerOutcome\": \"" + escape(report.pickerOutcome) + "\",")
        appendLine("    \"foregroundProbeOutcome\": \"" + escape(report.foregroundProbeOutcome) + "\",")
        appendLine("    \"foregroundEventAgeBucket\": " + (report.foregroundEventAgeBucket?.let { "\"" + escape(it) + "\"" } ?: "null") + ",")
        appendLine("    \"manualOverlayOutcome\": \"" + escape(report.manualOverlayOutcome) + "\",")
        appendLine("    \"sessionStatus\": \"" + escape(report.sessionStatus) + "\",")
        appendLine("    \"overlayRuntimeStatus\": \"" + escape(report.overlayStatus) + "\"")
        appendLine("  },")
        appendLine("  \"checks\": [")
        report.checks.forEachIndexed { index, check ->
            append("    {")
            append("\"id\": \"" + escape(check.id) + "\", ")
            append("\"status\": \"" + escape(check.status) + "\", ")
            append("\"note\": \"" + escape(check.note) + "\"")
            append("}")
            if (index != report.checks.lastIndex) append(',')
            appendLine()
        }
        appendLine("  ],")
        appendLine("  \"testEvents\": [")
        report.events.forEachIndexed { index, event ->
            append("    {")
            append("\"occurredAtUtc\": \"" + escape(event.occurredAtUtc) + "\", ")
            append("\"code\": \"" + escape(event.code) + "\", ")
            append("\"status\": \"" + escape(event.status) + "\", ")
            append("\"detail\": \"" + escape(event.detail) + "\"")
            event.sessionId?.let { append(", \"sessionId\": \"" + escape(it) + "\"") }
            event.relatedSessionId?.let { append(", \"relatedSessionId\": \"" + escape(it) + "\"") }
            append("}")
            if (index != report.events.lastIndex) append(',')
            appendLine()
        }
        appendLine("  ],")
        appendLine("  \"eventLog\": {")
        appendLine("    \"includedEventCount\": " + report.events.size + ",")
        appendLine("    \"olderEventsOmitted\": " + report.droppedEventCount)
        appendLine("  }," )
        appendLine("  \"privacy\": {")
        appendLine("    \"selectedAppIdentifiersIncluded\": false,")
        appendLine("    \"foregroundAppIdentifiersIncluded\": false,")
        appendLine("    \"usageHistoryIncluded\": false,")
        appendLine("    \"audioIncluded\": false,")
        appendLine("    \"transcriptIncluded\": false,")
        appendLine("    \"deviceSerialOrHardwareIdIncluded\": false,")
        appendLine("    \"rawExceptionMessagesIncluded\": false,")
        appendLine("    \"stackTracesIncluded\": false,")
        appendLine("    \"networkUploadPerformed\": false")
        appendLine("  }")
        appendLine("}")
    }

    private fun escape(value: String): String = buildString {
        value.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (character.code < 0x20) append("\\u%04x".format(character.code)) else append(character)
            }
        }
    }
}
