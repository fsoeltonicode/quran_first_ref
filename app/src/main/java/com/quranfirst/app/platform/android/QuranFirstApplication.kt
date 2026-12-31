package com.quranfirst.app.platform.android

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.os.Build
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.application.focus.FocusRecoveryAdmissionPolicy
import com.quranfirst.app.data.local.FocusPreferencesStore
import com.quranfirst.app.data.local.QuranFirstDatabase
import com.quranfirst.app.data.local.RoomFocusSessionRepository
import com.quranfirst.app.platform.android.focus.AndroidFocusPrototypeGateway
import com.quranfirst.app.platform.android.diagnostics.FocusDeviceTestJournal
import com.quranfirst.app.platform.android.security.AndroidKeystoreDatabasePassphraseProvider
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Explicit application composition root for the single-module prototype.
 * Dependencies are constructed once and passed to consumers; this is not a
 * global mutable Service state holder or a general-purpose service locator.
 */
class QuranFirstApplication : Application() {
    lateinit var focusSessionController: FocusSessionController
        private set

    lateinit var focusSessionStateStore: FocusSessionStateStore
        private set

    lateinit var focusPrototypeCoordinator: FocusPrototypeCoordinator
        private set

    lateinit var focusPreferencesStore: FocusPreferencesStore
        private set

    internal lateinit var focusDeviceTestJournal: FocusDeviceTestJournal
        private set

    /**
     * Completes only after encrypted storage is opened and user-stop recovery
     * markers have been reconciled. Callers must fail closed on exceptional
     * completion and never fall back to plaintext or an empty database.
     */
    lateinit var databaseReady: CompletableFuture<QuranFirstDatabase>
        private set

    private lateinit var applicationWorker: ExecutorService

    override fun onCreate() {
        super.onCreate()
        focusSessionStateStore = FocusSessionStateStore()
        focusPreferencesStore = FocusPreferencesStore(this)
        focusDeviceTestJournal = FocusDeviceTestJournal(this)
        focusDeviceTestJournal.record("APP_PROCESS_STARTED", "OBSERVED", "Proses aplikasi dibuat oleh Android.")
        applicationWorker = Executors.newSingleThreadExecutor { task ->
            Thread(task, "QuranFirstApplicationWorker")
        }

        databaseReady = CompletableFuture()
        val focusSessionRepository = RoomFocusSessionRepository(databaseReady)
        focusSessionController = FocusSessionController(
            ownPackageName = packageName,
            runtimeStateStore = focusSessionStateStore,
            repository = focusSessionRepository,
        )

        applicationWorker.execute {
            try {
                val database = QuranFirstDatabase.open(
                    context = this,
                    passphraseProvider = AndroidKeystoreDatabasePassphraseProvider(this),
                )
                database.openHelper.writableDatabase
                invalidateRecoveryAfterUserRequestedStop(database)
                databaseReady.complete(database)
            } catch (failure: Throwable) {
                databaseReady.completeExceptionally(failure)
            }
        }

        val gateway = AndroidFocusPrototypeGateway(this, focusSessionStateStore, databaseReady, focusDeviceTestJournal)
        focusPrototypeCoordinator = FocusPrototypeCoordinator(
            gateway = gateway,
            sessionStateStore = focusSessionStateStore,
            worker = applicationWorker,
            allowTimerTest = BuildConfig.DEBUG,
            diagnosticEventSink = { event -> focusDeviceTestJournal.record(event.code, event.status, event.detail) },
            accessDurationPreferences = focusPreferencesStore,
            focusSessionController = focusSessionController,
        )
    }

    /** Used only by the narrowly scoped BOOT_COMPLETED receiver. */
    fun executeOnWorker(block: () -> Unit) {
        applicationWorker.execute(block)
    }

    /**
     * Legacy fallback for API 26-29, where ApplicationExitInfo is unavailable.
     * A manual Activity launch with no running Focus service invalidates any
     * orphaned session. On API 30+, the precise public exit-reason API is used.
     */
    fun reconcileLegacyManualLaunch() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) return
        executeOnWorker {
            runCatching {
                val database = databaseReady.get()
                val activityManager = getSystemService(ActivityManager::class.java) ?: return@runCatching
                val focusServiceRunning = activityManager.getRunningServices(Int.MAX_VALUE)
                    .any { it.service.className == "com.quranfirst.app.platform.android.focus.FocusSessionService" }
                if (!focusServiceRunning) {
                    runBlocking { focusPreferencesStore.setRecoverySuppressed(true) }
                    database.focusSessionDao().deleteActiveSessionAndTargets()
                }
            }
        }
    }

    private fun invalidateRecoveryAfterUserRequestedStop(database: QuranFirstDatabase) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        val activityManager = getSystemService(ActivityManager::class.java) ?: return
        val latestExit = runCatching {
            activityManager.getHistoricalProcessExitReasons(packageName, 0, 8)
                .maxByOrNull { it.timestamp }
        }.getOrNull() ?: return

        val exitToken = when (latestExit.reason) {
            ApplicationExitInfo.REASON_USER_REQUESTED -> "USER_REQUESTED_STOP"
            ApplicationExitInfo.REASON_CRASH -> "PROCESS_CRASH"
            ApplicationExitInfo.REASON_CRASH_NATIVE -> "NATIVE_CRASH"
            ApplicationExitInfo.REASON_LOW_MEMORY -> "LOW_MEMORY"
            ApplicationExitInfo.REASON_ANR -> "ANR"
            ApplicationExitInfo.REASON_SIGNALED -> "SIGNALED"
            else -> "OTHER_EXIT"
        }
        focusDeviceTestJournal.record("PREVIOUS_PROCESS_EXIT", exitToken, "Android melaporkan kategori penghentian proses sebelumnya.")

        if (FocusRecoveryAdmissionPolicy.mayResume(
                recoverySuppressed = false,
                lastExitReason = latestExit.reason,
                userRequestedStopReason = ApplicationExitInfo.REASON_USER_REQUESTED,
            )
        ) return

        val handledTimestamp = runBlocking {
            focusPreferencesStore.handledUserStopExitTimestamp.first()
        }
        if (latestExit.timestamp <= handledTimestamp) return

        // Persist suppression before attempting DB deletion. If deletion fails,
        // the boot receiver still cannot revive the old session/grant.
        runBlocking {
            focusPreferencesStore.setRecoverySuppressed(true)
            focusPreferencesStore.markUserStopExitHandled(latestExit.timestamp)
        }
        database.focusSessionDao().deleteActiveSessionAndTargets()
    }
}
