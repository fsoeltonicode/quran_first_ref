package com.quranfirst.app.platform.android

import android.app.Application
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.data.local.FocusPreferencesStore
import com.quranfirst.app.data.local.QuranFirstDatabase
import com.quranfirst.app.data.local.RoomFocusSessionRepository
import com.quranfirst.app.platform.android.focus.AndroidFocusPrototypeGateway
import com.quranfirst.app.platform.android.security.AndroidKeystoreDatabasePassphraseProvider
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

    /**
     * Completes only after the encrypted Room database has opened successfully.
     * Callers must treat exceptional completion as storage unavailable and must
     * never fall back to plaintext or create a replacement database.
     */
    lateinit var databaseReady: CompletableFuture<QuranFirstDatabase>
        private set

    private lateinit var applicationWorker: ExecutorService

    override fun onCreate() {
        super.onCreate()
        focusSessionStateStore = FocusSessionStateStore()
        focusPreferencesStore = FocusPreferencesStore(this)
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
        )
    }
}
