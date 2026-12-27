package com.quranfirst.app.diagnostics

data class DiagnosticCheck(val id: String, val status: String, val note: String)

data class DiagnosticReport(
    val generatedAtUtc: String,
    val appVersion: String,
    val gitCommit: String,
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidRelease: String,
    val sdkInt: Int,
    val prototypeStage: String,
    val checks: List<DiagnosticCheck>,
)

object DiagnosticReportJson {
    fun encode(report: DiagnosticReport): String = buildString {
        appendLine("{")
        appendLine("  \"reportSchemaVersion\": 1,")
        appendLine("  \"generatedAtUtc\": \"${escape(report.generatedAtUtc)}\",")
        appendLine("  \"appVersion\": \"${escape(report.appVersion)}\",")
        appendLine("  \"gitCommit\": \"${escape(report.gitCommit)}\",")
        appendLine("  \"device\": {")
        appendLine("    \"manufacturer\": \"${escape(report.deviceManufacturer)}\",")
        appendLine("    \"model\": \"${escape(report.deviceModel)}\",")
        appendLine("    \"androidRelease\": \"${escape(report.androidRelease)}\",")
        appendLine("    \"sdkInt\": ${report.sdkInt}")
        appendLine("  },")
        appendLine("  \"prototypeStage\": \"${escape(report.prototypeStage)}\",")
        appendLine("  \"checks\": [")
        report.checks.forEachIndexed { index, check ->
            append("    {")
            append("\"id\": \"${escape(check.id)}\", ")
            append("\"status\": \"${escape(check.status)}\", ")
            append("\"note\": \"${escape(check.note)}\"")
            append("}")
            if (index != report.checks.lastIndex) append(',')
            appendLine()
        }
        appendLine("  ],")
        appendLine("  \"privacy\": {")
        appendLine("    \"userDataIncluded\": false,")
        appendLine("    \"audioIncluded\": false,")
        appendLine("    \"transcriptIncluded\": false,")
        appendLine("    \"selectedAppIdentifiersIncluded\": false,")
        appendLine("    \"usageHistoryIncluded\": false")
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
