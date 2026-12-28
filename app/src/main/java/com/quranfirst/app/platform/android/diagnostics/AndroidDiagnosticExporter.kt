package com.quranfirst.app.platform.android.diagnostics

import android.content.Context
import android.net.Uri
import android.os.Build
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.FocusSessionRuntimeSnapshot
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.diagnostics.DiagnosticCheck
import com.quranfirst.app.diagnostics.DiagnosticReport
import com.quranfirst.app.diagnostics.DiagnosticReportJson
import java.time.Instant

/**
 * Android document-provider and device-metadata adapter for diagnostic export.
 * JSON composition remains separate from the Activity and Compose screen.
 */
internal class AndroidDiagnosticExporter(
    context: Context,
    private val sessionStateStore: FocusSessionStateStore,
) {
    private val appContext = context.applicationContext

    fun export(
        destination: Uri,
        usageAccessGranted: Boolean,
        overlayPermissionGranted: Boolean,
    ): Result<Unit> = runCatching {
        val runtime = sessionStateStore.snapshot()
        val running = runtime.sessionStatus.name == "RUNNING"
        val report = DiagnosticReport(
            generatedAtUtc = Instant.now().toString(),
            appVersion = BuildConfig.VERSION_NAME,
            gitCommit = BuildConfig.GIT_COMMIT,
            deviceManufacturer = Build.MANUFACTURER.orEmpty(),
            deviceModel = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            prototypeStage = "ANDROID_AUTOMATIC_OVERLAY_PROBE",
            checks = listOf(
                DiagnosticCheck("APP_LAUNCH", "PASS", "Aplikasi berhasil dibuka untuk membuat laporan."),
                DiagnosticCheck("USAGE_ACCESS", if (usageAccessGranted) "GRANTED" else "NOT_GRANTED", "Status izin khusus Usage Access."),
                DiagnosticCheck("OVERLAY_PERMISSION", if (overlayPermissionGranted) "GRANTED" else "NOT_GRANTED", "Status izin khusus tampil di atas aplikasi lain."),
                DiagnosticCheck("FOREGROUND_EVENT_PROBE", "MANUAL_PROBE_ONLY", "Uji tombol tetap manual; pemantauan foreground lokal hanya berjalan selama service uji aktif."),
                DiagnosticCheck("FOREGROUND_MONITOR", if (running) "RUNNING" else runtime.sessionStatus.name, "Service uji memeriksa event foreground untuk dua target uji secara lokal selama sesi aktif."),
                DiagnosticCheck("FOCUS_SESSION_RUNTIME", runtime.sessionStatus.name, "Status runtime service uji; bukan bukti pemulihan setelah proses dihentikan."),
                DiagnosticCheck("BLOCKING_OVERLAY", runtime.overlayStatus.name, "Status lampiran overlay yang diamati aplikasi; bukan attestation penguncian oleh Android."),
                DiagnosticCheck("QURAN_READING_FLOW", "NOT_IMPLEMENTED", "Konten tilawah, verifikasi bacaan, dan keputusan kelayakan belum tersedia."),
                DiagnosticCheck("FOCUS_TIMER", "NOT_IMPLEMENTED", "Timer akses dan penyimpanan/pemulihan sesi belum dibuat."),
            ),
        )

        val output = appContext.contentResolver.openOutputStream(destination)
            ?: error("Penyimpanan dokumen tidak tersedia.")
        output.bufferedWriter(Charsets.UTF_8).use {
            it.write(DiagnosticReportJson.encode(report))
        }
    }
}
