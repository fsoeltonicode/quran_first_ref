package com.quranfirst.app.platform.android.diagnostics

import com.quranfirst.app.application.focus.FocusDiagnosticEvent
import com.quranfirst.app.diagnostics.TilawaSessionFeedback
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.Base64

/**
 * App-private, no-backup diagnostic journal.
 *
 * Only fixed event codes/statuses and short technical descriptions are accepted.
 * It never records microphone samples, transcripts, screen contents, package
 * identifiers, exception messages, or arbitrary user-entered text.
 */
internal class AndroidLocalDiagnosticJournal(
    private val directory: File,
    private val sessionId: String,
    private val maxFileBytes: Long = DEFAULT_MAX_FILE_BYTES,
) {
    private val lock = Any()
    private val currentFile = File(directory, FILE_NAME)
    private val previousFile = File(directory, PREVIOUS_FILE_NAME)

    init {
        require(sessionId.isNotBlank())
        require(maxFileBytes >= 1024L)
    }

    fun record(code: String, status: String, detail: String = "") {
        val event = FocusDiagnosticEvent(
            occurredAtUtc = Instant.now().toString(),
            code = safeToken(code, 64),
            status = safeToken(status, 40),
            detail = safeDetail(detail),
            sessionId = sessionId,
        )
        append(event)
    }

    fun record(event: FocusDiagnosticEvent) {
        append(
            event.copy(
                code = safeToken(event.code, 64),
                status = safeToken(event.status, 40),
                detail = safeDetail(event.detail),
                sessionId = sessionId,
                relatedSessionId = safeSessionId(event.relatedSessionId),
            ),
        )
    }

    fun recordTilawaFeedback(activitySessionId: String, feedback: TilawaSessionFeedback) {
        require(activitySessionId.matches(UUID_SESSION_PATTERN)) {
            "Tilawa activity session ID must be a UUID."
        }
        append(
            FocusDiagnosticEvent(
                occurredAtUtc = Instant.now().toString(),
                code = "TILAWA_SESSION_FEEDBACK",
                status = feedback.name,
                detail = "User feedback for a completed local recitation session.",
                sessionId = sessionId,
                relatedSessionId = activitySessionId,
            ),
        )
    }

    fun snapshot(): List<FocusDiagnosticEvent> = synchronized(lock) {
        buildList {
            addAll(readEvents(previousFile))
            addAll(readEvents(currentFile))
        }
    }

    private fun append(event: FocusDiagnosticEvent) {
        synchronized(lock) {
            runCatching {
                directory.mkdirs()
                if (currentFile.exists() && currentFile.length() >= maxFileBytes) {
                    if (previousFile.exists()) previousFile.delete()
                    currentFile.renameTo(previousFile)
                }
                val line = listOf(
                    event.occurredAtUtc,
                    event.sessionId.orEmpty(),
                    event.relatedSessionId.orEmpty(),
                    event.code,
                    event.status,
                    event.detail,
                ).joinToString(FIELD_SEPARATOR.toString()) { encode(it) } + "\n"
                FileOutputStream(currentFile, true).bufferedWriter(Charsets.UTF_8).use { writer ->
                    writer.append(line)
                }
            }
        }
    }

    private fun readEvents(file: File): List<FocusDiagnosticEvent> {
        if (!file.isFile) return emptyList()
        return runCatching {
            file.readLines(Charsets.UTF_8).mapNotNull { line ->
                runCatching {
                    val fields = line.split(FIELD_SEPARATOR)
                    if (fields.size != FIELD_COUNT) return@runCatching null
                    val decoded = fields.map(::decode)
                    FocusDiagnosticEvent(
                        occurredAtUtc = decoded[0],
                        sessionId = decoded[1].ifBlank { null },
                        relatedSessionId = decoded[2].ifBlank { null },
                        code = decoded[3],
                        status = decoded[4],
                        detail = decoded[5],
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
    }

    private fun encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))

    private fun decode(value: String): String =
        String(Base64.getUrlDecoder().decode(value), Charsets.UTF_8)

    private fun safeToken(value: String, maxLength: Int): String =
        value.uppercase()
            .filter { it in 'A'..'Z' || it in '0'..'9' || it == '_' }
            .take(maxLength)
            .ifBlank { "UNKNOWN" }

    private fun safeDetail(value: String): String =
        value.replace(PACKAGE_LIKE_TOKEN, "REDACTED")
            .filter { it == ' ' || it in 'A'..'Z' || it in 'a'..'z' ||
                it in '0'..'9' || it in ".,:;_-/()" }
            .take(MAX_DETAIL_LENGTH)

    private fun safeSessionId(value: String?): String? =
        value?.takeIf { it.matches(UUID_SESSION_PATTERN) }

    companion object {
        private const val FILE_NAME = "quran_first_diagnostics.log"
        private const val PREVIOUS_FILE_NAME = "quran_first_diagnostics.previous.log"
        private const val FIELD_SEPARATOR = '|'
        private const val FIELD_COUNT = 6
        private const val MAX_DETAIL_LENGTH = 160
        private val UUID_SESSION_PATTERN = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")
        private val PACKAGE_LIKE_TOKEN = Regex("\\b[A-Za-z0-9_]+(?:\\.[A-Za-z0-9_]+){2,}\\b")
        private const val DEFAULT_MAX_FILE_BYTES = 512 * 1024L
    }
}
