package com.quranfirst.app.platform.android.diagnostics

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.FocusDiagnosticSnapshot
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.diagnostics.DiagnosticCheck
import com.quranfirst.app.diagnostics.DiagnosticEvent
import com.quranfirst.app.diagnostics.DiagnosticReport
import com.quranfirst.app.diagnostics.DiagnosticReportJson
import com.quranfirst.app.platform.android.focus.FocusAccess
import java.time.Instant

/**
 * Creates a local-only Focus test report with aggregate selection data and
 * generic event outcomes; selected package names are not accepted here.
 */
internal class AndroidDiagnosticExporter(
    context: Context,
    private val sessionStateStore: FocusSessionStateStore,
    private val journal: FocusDeviceTestJournal,
) {
    private val appContext = context.applicationContext

    fun export(destination: Uri, focusSnapshot: FocusDiagnosticSnapshot): Result<Unit> = runCatching {
        val runtime = sessionStateStore.snapshot()
        val manager = appContext.getSystemService(NotificationManager::class.java)
        val notificationsEnabled = manager?.areNotificationsEnabled() == true
        val notificationPermissionStatus = when {
            Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU -> "NOT_REQUIRED"
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED -> "GRANTED"
            else -> "NOT_GRANTED"
        }
        val usageAccessStatus = if (FocusAccess.hasUsageAccess(appContext)) "GRANTED" else "NOT_GRANTED"
        val overlayPermissionStatus = if (Settings.canDrawOverlays(appContext)) "GRANTED" else "NOT_GRANTED"

        val journalSnapshot = journal.snapshot()
        val journalEvents = journalSnapshot.events
        val checks = listOf(
            DiagnosticCheck("APP_LAUNCH", "OBSERVED", "Proses aplikasi membuat catatan lokal."),
            DiagnosticCheck("DURABLE_EVENT_LOG", journalSnapshot.storageStatus, "Kejadian disimpan pada penyimpanan privat aplikasi."),
            DiagnosticCheck("SYSTEM_APP_PICKER", focusSnapshot.pickerOutcome, "Hasil picker Android; identitas pilihan tidak dicatat."),
            DiagnosticCheck(
                "SELECTED_APP_COUNT",
                if (focusSnapshot.selectedAppCount > 0) "HAS_SELECTION" else "NO_SELECTION",
                "Jumlah pilihan: " + focusSnapshot.selectedAppCount + "; nama dan package tidak disertakan.",
            ),
            DiagnosticCheck("USAGE_ACCESS", usageAccessStatus, "Izin membaca event aplikasi foreground."),
            DiagnosticCheck("OVERLAY_PERMISSION", overlayPermissionStatus, "Izin menampilkan overlay di atas aplikasi lain."),
            DiagnosticCheck("POST_NOTIFICATIONS", notificationPermissionStatus, "Status izin notifikasi Android."),
            DiagnosticCheck("NOTIFICATIONS_ENABLED", if (notificationsEnabled) "ENABLED" else "DISABLED", "Status notifikasi aplikasi."),
            DiagnosticCheck("FOREGROUND_EVENT_PROBE", focusSnapshot.foregroundProbeOutcome, "Hasil uji foreground manual; identitas aplikasi tidak disertakan."),
            DiagnosticCheck("MANUAL_OVERLAY", focusSnapshot.manualOverlayOutcome, "Hasil operasi overlay manual pada Activity."),
            DiagnosticCheck("FOCUS_SESSION_SERVICE", runtime.sessionStatus.name, "Status runtime service pada saat laporan dibuat."),
            DiagnosticCheck("AUTOMATIC_OVERLAY_RUNTIME", runtime.overlayStatus.name, "Status overlay yang diamati aplikasi; bukan bukti penguncian Android."),
            DiagnosticCheck("QURAN_READING_FLOW", "NOT_IN_SCOPE", "Pengujian ini memvalidasi runtime Focus, bukan verifikasi bacaan."),
            DiagnosticCheck("FOCUS_TIMER", if (journalEvents.any { it.code == "FOCUS_TIMER" }) "OBSERVED" else "NOT_RUN", "Timer hanya dinilai dari event yang benar-benar tercatat."),
            DiagnosticCheck("SESSION_PERSISTENCE_RECOVERY", journalEvents.lastOrNull { it.code == "FOCUS_RECOVERY_RESULT" }?.status ?: "NOT_RUN", "Hasil pemulihan ditampilkan apa adanya; tidak ada kelulusan otomatis tanpa bukti skenario lengkap."),
            DiagnosticCheck("BOOT_RECOVERY", journalEvents.lastOrNull { it.code == "BOOT_RECOVERY" }?.status ?: "NOT_RUN", "Broadcast boot dan keputusan pemulihan hanya tercatat bila Android mengirimkannya."),
            DiagnosticCheck("USER_REQUESTED_STOP", if (journalEvents.any { it.code == "PREVIOUS_PROCESS_EXIT" && it.status == "USER_REQUESTED_STOP" }) "OBSERVED" else "NOT_OBSERVED", "Kategori penghentian pengguna hanya ditampilkan bila dilaporkan Android."),
            DiagnosticCheck("GOOGLE_PLAY_DISTRIBUTION", "REVIEW_REQUIRED", "Laporan ini bukan persetujuan Google Play."),
        )

        val report = DiagnosticReport(
            generatedAtUtc = Instant.now().toString(),
            applicationId = BuildConfig.APPLICATION_ID,
            appVersionName = BuildConfig.VERSION_NAME,
            appVersionCode = BuildConfig.VERSION_CODE,
            gitCommit = BuildConfig.GIT_COMMIT,
            buildType = BuildConfig.BUILD_TYPE,
            targetSdk = appContext.applicationInfo.targetSdkVersion,
            minSdk = appContext.applicationInfo.minSdkVersion,
            deviceManufacturer = Build.MANUFACTURER.orEmpty(),
            deviceModel = Build.MODEL.orEmpty(),
            androidRelease = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = Build.VERSION.SECURITY_PATCH.orEmpty(),
            prototypeStage = "ANDROID_FOCUS_FEASIBILITY",
            usageAccessStatus = usageAccessStatus,
            overlayPermissionStatus = overlayPermissionStatus,
            notificationPermissionStatus = notificationPermissionStatus,
            notificationsEnabled = notificationsEnabled,
            selectedAppCount = focusSnapshot.selectedAppCount,
            pickerOutcome = focusSnapshot.pickerOutcome,
            foregroundProbeOutcome = focusSnapshot.foregroundProbeOutcome,
            foregroundEventAgeBucket = focusSnapshot.foregroundEventAgeBucket,
            manualOverlayOutcome = focusSnapshot.manualOverlayOutcome,
            sessionStatus = runtime.sessionStatus.name,
            overlayStatus = runtime.overlayStatus.name,
            events = (journalEvents.ifEmpty { focusSnapshot.events }).map {
                DiagnosticEvent(it.occurredAtUtc, it.code, it.status, it.detail)
            },
            droppedEventCount = if (journalEvents.isNotEmpty()) journalSnapshot.droppedEventCount else focusSnapshot.droppedEventCount,
            checks = checks,
        )

        val output = appContext.contentResolver.openOutputStream(destination)
            ?: error("Penyimpanan dokumen tidak tersedia.")
        output.bufferedWriter(Charsets.UTF_8).use { it.write(DiagnosticReportJson.encode(report)) }
    }
}
