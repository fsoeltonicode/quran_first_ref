package com.quranfirst.app.platform.android

import android.app.Activity
import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.diagnostics.TilawaSessionFeedback
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.focus.FocusAccessDurationCoordinator
import com.quranfirst.app.application.entry.OnboardingCompletionRepository
import com.quranfirst.app.application.entry.OnboardingEntryCoordinator
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.data.local.FocusPreferencesStore
import com.quranfirst.app.data.quran.QuranCorpusRepository
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import com.quranfirst.app.data.local.QuranFirstDatabase
import com.quranfirst.app.platform.android.focus.AndroidFocusPrototypeGateway
import com.quranfirst.app.platform.android.security.AndroidKeystoreDatabasePassphraseProvider
import com.quranfirst.app.platform.android.diagnostics.AndroidLocalDiagnosticJournal
import java.io.File
import java.util.UUID
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

/**
 * Explicit application composition root for the single-module prototype.
 * Dependencies are constructed once and passed to consumers; this is not a
 * global mutable Service state holder or a general-purpose service locator.
 */
class QuranFirstApplication : Application() {
    /** Process-scoped immutable Quran data cache; initialized on first reader access. */
    internal val quranCorpusRepository: QuranCorpusRepository by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        QuranCorpusRepository(assets)
    }

    /** Shared reference index for reader lookup and recording preparation. */
    internal val tilawaAssetBundle: TilawaLocalAssetBundle by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        TilawaLocalAssetBundle(this)
    }

    lateinit var focusSessionController: FocusSessionController
        private set

    lateinit var focusSessionStateStore: FocusSessionStateStore
        private set

    lateinit var focusPrototypeCoordinator: FocusPrototypeCoordinator
        private set

    lateinit var focusAccessDurationCoordinator: FocusAccessDurationCoordinator
        private set

    lateinit var focusPreferencesStore: FocusPreferencesStore
        private set

    lateinit var onboardingCompletionRepository: OnboardingCompletionRepository
        private set

    lateinit var onboardingEntryCoordinator: OnboardingEntryCoordinator
        private set

    /**
     * Completes only after the encrypted Room database has opened successfully.
     * Callers must treat exceptional completion as storage unavailable and must
     * never fall back to plaintext or create a replacement database.
     */
    lateinit var databaseReady: CompletableFuture<QuranFirstDatabase>
        private set

    private lateinit var applicationWorker: ExecutorService
    private lateinit var diagnosticJournal: AndroidLocalDiagnosticJournal
    private lateinit var diagnosticSessionId: String
    private var startedActivityCount: Int = 0
    private var processStartedAtElapsedRealtimeMillis: Long = 0L
    private var mainActivityCreationRecorded: Boolean = false

    override fun onCreate() {
        super.onCreate()
        processStartedAtElapsedRealtimeMillis = SystemClock.elapsedRealtime()
        diagnosticSessionId = UUID.randomUUID().toString()
        diagnosticJournal = AndroidLocalDiagnosticJournal(
            directory = File(noBackupFilesDir, "diagnostics"),
            sessionId = diagnosticSessionId,
        )
        val previousSessionId = diagnosticJournal.snapshot().lastOrNull()?.sessionId
        if (previousSessionId != null && previousSessionId != diagnosticSessionId) {
            diagnosticJournal.record(
                "PREVIOUS_PROCESS_END_UNOBSERVED",
                "UNKNOWN",
                "Previous process ended without a reliable shutdown signal; not classified as a crash.",
            )
        }
        diagnosticJournal.record("APP_PROCESS_START", "STARTED", "Application process started.")
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount += 1
                if (startedActivityCount == 1) {
                    diagnosticJournal.record("APP_FOREGROUND", "ACTIVE", "Application entered foreground.")
                }
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0) {
                    diagnosticJournal.record("APP_BACKGROUND", "INACTIVE", "Application left foreground.")
                }
            }

            override fun onActivityCreated(activity: Activity, state: Bundle?) = Unit
            override fun onActivityResumed(activity: Activity) = Unit
            override fun onActivityPaused(activity: Activity) = Unit
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) = Unit
            override fun onActivityDestroyed(activity: Activity) = Unit
        })
        installDiagnosticExceptionHandler()
        focusSessionStateStore = FocusSessionStateStore()
        focusSessionController = FocusSessionController(packageName, focusSessionStateStore)
        focusPreferencesStore = FocusPreferencesStore(this)
        onboardingCompletionRepository = focusPreferencesStore
        onboardingEntryCoordinator = OnboardingEntryCoordinator(onboardingCompletionRepository)
        applicationWorker = Executors.newSingleThreadExecutor { task ->
            Thread(task, "QuranFirstApplicationWorker")
        }

        databaseReady = CompletableFuture()
        applicationWorker.execute {
            try {
                val database = QuranFirstDatabase.open(
                    context = this,
                    passphraseProvider = AndroidKeystoreDatabasePassphraseProvider(this),
                )
                // Force key validation and schema creation on the worker thread.
                database.openHelper.writableDatabase
                databaseReady.complete(database)
            } catch (failure: Throwable) {
                // Fail closed. Do not silently fall back to an unencrypted store.
                databaseReady.completeExceptionally(failure)
            }
        }

        val gateway = AndroidFocusPrototypeGateway(this, focusSessionStateStore, databaseReady)
        focusPrototypeCoordinator = FocusPrototypeCoordinator(
            gateway = gateway,
            sessionStateStore = focusSessionStateStore,
            worker = applicationWorker,
            allowTimerTest = BuildConfig.DEBUG,
            diagnosticEventSink = diagnosticJournal::record,
            diagnosticEventProvider = diagnosticJournal::snapshot,
            diagnosticSessionId = diagnosticSessionId,
        )
        focusAccessDurationCoordinator = FocusAccessDurationCoordinator(
            repository = focusPreferencesStore,
            canChangeDuration = { focusPrototypeCoordinator.state().canChangeAccessDuration },
            applyRuntimeDuration = focusPrototypeCoordinator::setAccessDurationMinutes,
        )
        databaseReady.whenComplete { _, _ ->
            if (::focusPrototypeCoordinator.isInitialized) {
                focusPrototypeCoordinator.refreshSpecialAccess()
            }
        }
    }

    fun recordMainActivityCreated() {
        if (mainActivityCreationRecorded) return
        mainActivityCreationRecorded = true
        val elapsedMillis = (SystemClock.elapsedRealtime() - processStartedAtElapsedRealtimeMillis)
            .coerceAtLeast(0L)
        diagnosticJournal.record(
            "MAIN_ACTIVITY_CREATED",
            "COMPLETED",
            "elapsed_ms_$elapsedMillis",
        )
    }

    /**
     * Records the user's subjective rating for a completed Tilawa activity.
     * The rating is local diagnostic evidence, not a verified correctness label.
     */
    fun recordTilawaSessionFeedback(activitySessionId: String, feedback: TilawaSessionFeedback) {
        diagnosticJournal.recordTilawaFeedback(activitySessionId, feedback)
    }

    override fun onLowMemory() {
        diagnosticJournal.record("APP_LOW_MEMORY", "WARNING", "Android reported low memory.")
        super.onLowMemory()
    }

    override fun onTrimMemory(level: Int) {
        diagnosticJournal.record("APP_TRIM_MEMORY", "LEVEL_$level", "Android requested memory trimming.")
        super.onTrimMemory(level)
    }

    private fun installDiagnosticExceptionHandler() {
        val previous = Thread.getDefaultUncaughtExceptionHandler() ?: return
        Thread.setDefaultUncaughtExceptionHandler { thread, failure ->
            runCatching {
                diagnosticJournal.record(
                    "UNCAUGHT_EXCEPTION",
                    "CRASH",
                    failure.javaClass.simpleName,
                )
            }
            previous.uncaughtException(thread, failure)
        }
    }
}
