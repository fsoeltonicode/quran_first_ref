package com.quranfirst.app.diagnostics

import java.io.File
import java.time.Instant

/**
 * Small app-private diagnostic journal. It stores allowlisted technical event names only:
 * never audio, transcript, account data, location, stack traces, or arbitrary exception text.
 * Export is initiated separately by the user from the UI.
 */
internal class DiagnosticLogger(directory: File) {
    private val lock = Any()
    private val logFile = File(directory, FILE_NAME)

    fun record(event: Event) = synchronized(lock) {
        runCatching {
            logFile.parentFile?.mkdirs()
            if (logFile.exists() && logFile.length() >= MAX_BYTES) {
                val previous = File(logFile.parentFile, "$FILE_NAME.1")
                previous.delete()
                logFile.renameTo(previous)
            }
            logFile.appendText("${Instant.now()} ${event.name}\n", Charsets.UTF_8)
        }
    }

    fun exportText(): String = synchronized(lock) {
        buildString {
            appendLine("Quran First - Log Diagnostik")
            appendLine("Hanya event teknis aplikasi; tidak berisi audio atau teks tilawah.")
            appendLine("Android API: ${androidApiLevel()}")
            appendLine()
            val previous = File(logFile.parentFile, "$FILE_NAME.1")
            if (previous.isFile) append(previous.readText(Charsets.UTF_8))
            if (logFile.isFile) append(logFile.readText(Charsets.UTF_8))
        }
    }

    private fun androidApiLevel(): String =
        runCatching { Class.forName("android.os.Build\$VERSION").getField("SDK_INT").getInt(null).toString() }
            .getOrDefault("unknown")

    internal enum class Event {
        APP_CREATED,
        APP_RESUMED,
        APP_PAUSED,
        APP_STOPPED,
        APP_DESTROYED,
        MIC_PERMISSION_REQUESTED,
        MIC_PERMISSION_GRANTED,
        MIC_PERMISSION_DENIED,
        MIC_PERMISSION_SETTINGS_OPENED,
        CAPTURE_START_REQUESTED,
        CAPTURE_STARTED,
        CAPTURE_START_FAILED,
        CAPTURE_STOP_REQUESTED,
        CAPTURE_STOPPED_MANUAL,
        CAPTURE_STOPPED_LIFECYCLE,
        CAPTURE_INTERRUPTED,
        CAPTURE_FAILED,
        DIAGNOSTIC_EXPORT_REQUESTED,
        DIAGNOSTIC_EXPORT_COMPLETED,
        DIAGNOSTIC_EXPORT_FAILED,
    }

    private companion object {
        const val FILE_NAME = "diagnostic.log"
        const val MAX_BYTES = 256 * 1024L
    }
}
