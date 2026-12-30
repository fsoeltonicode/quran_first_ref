package com.quranfirst.app.platform.android.diagnostics

import android.content.Context
import android.util.AtomicFile
import com.quranfirst.app.application.focus.FocusDiagnosticEvent
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant

internal data class FocusDeviceTestJournalSnapshot(
    val events: List<FocusDiagnosticEvent>,
    val droppedEventCount: Int,
    val storageStatus: String,
)

/** Crash-safe, bounded, app-private log for physical-device Focus tests. */
internal class FocusDeviceTestJournal(context: Context) {
    private val file = AtomicFile(File(context.applicationContext.filesDir, "focus-device-test-journal.json"))
    private val lock = Any()
    private var lastStorageStatus = "AVAILABLE"

    fun record(code: String, status: String, detail: String) {
        synchronized(lock) {
            val prior = readLocked()
            val safeCode = code.takeIf { TOKEN.matches(it) } ?: "UNCLASSIFIED_EVENT"
            val safeStatus = status.takeIf { TOKEN.matches(it) } ?: "UNCLASSIFIED"
            val safeDetail = detail
                .replace(Regex("[A-Za-z0-9_]+\\.[A-Za-z0-9_.]+"), "[identifier]")
                .filter { it == '\\n' || it == '\\t' || it.code >= 0x20 }
                .take(180)
            val events = (prior.events + FocusDiagnosticEvent(
                occurredAtUtc = Instant.now().toString(),
                code = safeCode,
                status = safeStatus,
                detail = safeDetail,
            )).takeLast(MAX_EVENTS)
            val dropped = prior.droppedEventCount + (prior.events.size + 1 - events.size)
            val root = JSONObject()
                .put("schemaVersion", 1)
                .put("droppedEventCount", dropped)
                .put("events", JSONArray().apply {
                    events.forEach { event ->
                        put(JSONObject()
                            .put("occurredAtUtc", event.occurredAtUtc)
                            .put("code", event.code)
                            .put("status", event.status)
                            .put("detail", event.detail))
                    }
                })
            var output: java.io.FileOutputStream? = null
            try {
                output = file.startWrite()
                output.write(root.toString().toByteArray(Charsets.UTF_8))
                file.finishWrite(output)
                lastStorageStatus = "AVAILABLE"
            } catch (_: Exception) {
                output?.let { file.failWrite(it) }
                lastStorageStatus = "WRITE_FAILED"
            }
        }
    }

    fun snapshot(): FocusDeviceTestJournalSnapshot = synchronized(lock) { readLocked() }

    private fun readLocked(): FocusDeviceTestJournalSnapshot {
        return try {
            val root = JSONObject(file.openRead().bufferedReader(Charsets.UTF_8).use { it.readText() })
            val array = root.optJSONArray("events") ?: JSONArray()
            val events = buildList {
                for (index in 0 until array.length()) {
                    val item = array.optJSONObject(index) ?: continue
                    add(FocusDiagnosticEvent(
                        occurredAtUtc = item.optString("occurredAtUtc", ""),
                        code = item.optString("code", "UNKNOWN"),
                        status = item.optString("status", "UNKNOWN"),
                        detail = item.optString("detail", ""),
                    ))
                }
            }
            FocusDeviceTestJournalSnapshot(
                events = events,
                droppedEventCount = root.optInt("droppedEventCount", 0).coerceAtLeast(0),
                storageStatus = lastStorageStatus,
            )
        } catch (_: Exception) {
            FocusDeviceTestJournalSnapshot(
                events = emptyList(),
                droppedEventCount = 0,
                storageStatus = if (lastStorageStatus == "WRITE_FAILED") "WRITE_FAILED" else "EMPTY_OR_UNREADABLE",
            )
        }
    }

    companion object {
        private const val MAX_EVENTS = 300
        private val TOKEN = Regex("[A-Z0-9_]{1,64}")
    }
}
