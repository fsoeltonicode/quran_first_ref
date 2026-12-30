package com.quranfirst.app.platform.android.focus

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.quranfirst.app.platform.android.QuranFirstApplication
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/**
 * Best-effort post-unlock reboot recovery. Android remains free to reject the
 * specialUse foreground-service start; this receiver never retries or uses an
 * alarm/WorkManager workaround. Force-stopped packages do not receive boot
 * delivery until the user launches them again.
 */
class FocusBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return
        val app = context.applicationContext as? QuranFirstApplication ?: return
        app.focusDeviceTestJournal.record("BOOT_COMPLETED", "RECEIVED", "Android mengirim broadcast boot selesai.")
        val pendingResult = goAsync()

        app.executeOnWorker {
            try {
                val suppressed = runBlocking {
                    app.focusPreferencesStore.recoverySuppressed.first()
                }
                if (suppressed) {
                    app.focusDeviceTestJournal.record("BOOT_RECOVERY", "SUPPRESSED", "Pemulihan otomatis ditahan oleh penanda penghentian pengguna.")
                    return@executeOnWorker
                }
                val database = app.databaseReady.get()
                val saved = database.focusSessionDao().loadActiveSession()
                if (saved?.session?.sessionStatus != SESSION_RUNNING) {
                    app.focusDeviceTestJournal.record("BOOT_RECOVERY", "NO_ACTIVE_CHECKPOINT", "Tidak ditemukan checkpoint sesi aktif untuk dipulihkan.")
                    return@executeOnWorker
                }
                app.focusDeviceTestJournal.record("BOOT_RECOVERY", "REQUESTED", "Permintaan pemulihan sesi lama dikirim ke service.")
                FocusSessionService.requestRecovery(context.applicationContext)
            } catch (failure: Exception) {
                app.focusDeviceTestJournal.record("BOOT_RECOVERY", "FAILED", "Pemeriksaan boot gagal: " + failure.javaClass.simpleName + ".")
                // Recovery is best-effort. Do not create a new grant or session.
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val SESSION_RUNNING = "RUNNING"
    }
}
