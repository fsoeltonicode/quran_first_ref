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
        val pendingResult = goAsync()

        app.executeOnWorker {
            try {
                val suppressed = runBlocking {
                    app.focusPreferencesStore.recoverySuppressed.first()
                }
                if (suppressed) return@executeOnWorker

                val database = app.databaseReady.get()
                val saved = database.focusSessionDao().loadActiveSession()
                if (saved?.session?.sessionStatus != SESSION_RUNNING) return@executeOnWorker

                FocusSessionService.requestRecovery(context.applicationContext)
            } catch (_: Exception) {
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
