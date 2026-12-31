package com.quranfirst.app.platform.android.focus

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.pm.ServiceInfo
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import com.quranfirst.app.BuildConfig
import com.quranfirst.app.application.focus.BlockingOverlayRuntimeStatus
import com.quranfirst.app.application.focus.FocusOverlayCommand
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.OverlayRemovalConfirmationResult
import com.quranfirst.app.application.focus.FocusSessionRestoreOutcome
import com.quranfirst.app.application.focus.FocusSessionStartContext
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.application.focus.FocusTimerRuntimeStatus
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.application.focus.TemporaryAccessStartOutcome
import com.quranfirst.app.platform.android.QuranFirstApplication
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.flow.first
import java.util.UUID

/**
 * Device-feasibility runtime only.
 *
 * A user explicitly starts this service while the Activity is visible. It
 * observes only packages explicitly selected by the user in the in-app
 * launcher catalog and executes overlay commands
 * returned by the application-layer focus controller. The prototype also
 * exercises a debug-only temporary-access timer through the same controller;
 * it does not verify Quran reading or qualify production Quran activity.
 *
 * The service is sticky only after a durable active-session checkpoint exists.
 * A system process restart may restore that same record; Force Stop and Android
 * Task Manager stop are detected through ApplicationExitInfo and suppress recovery.
 */
class FocusSessionService : Service() {
    private lateinit var monitorThread: HandlerThread
    private lateinit var monitorHandler: Handler
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var controller: FocusSessionController
    private lateinit var overlayHost: BlockingOverlayHost
    private lateinit var stateStore: FocusSessionStateStore
    @Volatile
    private var targetPackages: Set<String> = emptySet()

    @Volatile
    private var targetDisplayNames: Map<String, String> = emptyMap()

    private val seenEventKeys = LinkedHashSet<String>()
    private val seenEventKeysLock = Any()
    private var sessionStartMillis: Long = 0L
    private var lastTimerNotificationMinute: Long? = null

    @Volatile
    private var sessionRunning: Boolean = false
    @Volatile private var recoveryInProgress: Boolean = false
    @Volatile private var recoveryGeneration: Int = 0
    @Volatile private var overlayCleanupForStart: Boolean = false

    private val pollTask = object : Runnable {
        override fun run() {
            pollForegroundEvents()
        }
    }

    override fun onCreate() {
        super.onCreate()
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SERVICE", "CREATED", "Service Focus dibuat oleh Android.")
        val app = application as QuranFirstApplication
        stateStore = app.focusSessionStateStore
        controller = app.focusSessionController
        monitorThread = HandlerThread("QuranFirstFocusMonitor").apply { start() }
        monitorHandler = Handler(monitorThread.looper)
        overlayHost = BlockingOverlayHost(applicationContext)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val actionToken = when (intent?.action) {
            ACTION_START -> "START"
            ACTION_STOP -> "STOP"
            ACTION_RECOVER_AFTER_REBOOT -> "RECOVER_AFTER_REBOOT"
            ACTION_START_ACCESS_TIMER_TEST -> "TIMER_TEST"
            null -> "SYSTEM_RESTART_OR_NULL_INTENT"
            else -> "OTHER"
        }
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SERVICE_COMMAND", actionToken, "Service menerima perintah; identitas aplikasi target tidak dicatat.")
        when (intent?.action) {
            ACTION_STOP -> stopSession()
            ACTION_START_ACCESS_TIMER_TEST -> monitorHandler.post {
                startTemporaryAccessTimerTest(startId)
            }
            ACTION_START -> {
                val packages = intent.getStringArrayListExtra(EXTRA_TARGET_PACKAGES).orEmpty()
                val labels = intent.getStringArrayListExtra(EXTRA_TARGET_LABELS).orEmpty()
                val selectedApps = packages.mapIndexed { index, packageName ->
                    SelectableTargetApp(
                        packageName = packageName,
                        displayName = labels.getOrNull(index).orEmpty(),
                    )
                }
                if (enterForeground()) monitorHandler.post { startSession(selectedApps) }
            }
            ACTION_RECOVER_AFTER_REBOOT -> {
                if (enterForeground()) monitorHandler.post { recoverActiveSession() }
            }
            null -> {
                // START_STICKY restarts after ordinary system process death with
                // a null intent. A Force Stop/Task Manager stop is not restarted.
                if (enterForeground()) monitorHandler.post { recoverActiveSession() }
            }
            else -> stopSelf(startId)
        }
        return START_STICKY
    }

    /** Called on the service main thread before any asynchronous DB work. */
    private fun enterForeground(): Boolean {
        createNotificationChannel()
        if (!notificationsAvailable()) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            monitorHandler.post {
                runCatching {
                    runBlocking {
                        (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true)
                    }
                }
                controller.invalidateActiveSession()
            }
            stopSelf()
            return false
        }
        return try {
            val notification = buildNotification(
                "Memulihkan sesi Focus lokal. Memeriksa status perangkat.",
                ongoing = true,
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (_: Exception) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            monitorHandler.post {
                runCatching {
                    runBlocking { (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true) }
                }
                controller.invalidateActiveSession()
            }
            stopSelf()
            false
        }
    }

    private fun startSession(selectedApps: List<SelectableTargetApp>) {
        val selectedPackages = selectedApps.mapTo(linkedSetOf()) { it.packageName }
        if (selectedApps.isEmpty() ||
            selectedPackages.size != selectedApps.size ||
            selectedApps.any { it.packageName.isBlank() || it.packageName == packageName }
        ) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            stopSelf()
            return
        }

        if (sessionRunning) {
            updateNotification("Sesi uji aktif. Pemantauan lokal tetap berjalan.")
            return
        }
        if (recoveryInProgress) {
            updateNotification("Pemulihan sesi sebelumnya sedang berlangsung. Tunggu hingga pemeriksaan selesai.")
            return
        }
        if (stateStore.snapshot().overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED) {
            if (overlayCleanupForStart) return
            overlayCleanupForStart = true
            val generation = ++recoveryGeneration
            mainHandler.post {
                if (generation != recoveryGeneration) return@post
                val cleanup = runCatching { overlayHost.hide() }
                    .getOrElse { OverlayOperationResult.FAILED }
                monitorHandler.post startCleanup@{
                    if (generation != recoveryGeneration) return@startCleanup
                    overlayCleanupForStart = false
                    if (cleanup == OverlayOperationResult.REMOVED ||
                        cleanup == OverlayOperationResult.ALREADY_REMOVED
                    ) {
                        stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
                        startSession(selectedApps)
                    } else {
                        runCatching {
                            runBlocking {
                                (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true)
                            }
                        }
                        controller.invalidateActiveSession()
                        stateStore.updateOverlayStatus(cleanup.toRuntimeStatus())
                        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
                        updateNotification("Sesi baru tidak dimulai: overlay lama belum dapat dipastikan tertutup.")
                        mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
                    }
                }
            }
            return
        }

        // An explicit new Start supersedes any orphaned previous checkpoint.
        // Suppress recovery before deletion so a failed delete cannot revive the old grant.
        val suppressionSaved = runCatching {
            runBlocking {
                (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true)
            }
        }.isSuccess
        val previousSessionDeleted = runCatching {
            controller.stop(clearPersistedSession = true)
        }.isSuccess
        if (!suppressionSaved || !previousSessionDeleted) {
            controller.invalidateActiveSession()
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi baru tidak dimulai: status pemulihan atau penghapusan checkpoint sebelumnya belum dapat dipastikan.")
            mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return
        }

        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        if (!FocusAccess.hasUsageAccess(this)) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak aktif: izin Usage Access tidak tersedia.")
            mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak aktif: izin overlay belum tersedia.")
            mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return
        }

        targetPackages = selectedPackages
        targetDisplayNames = selectedApps.associate { app ->
            app.packageName to TargetAppPresentation.safeDisplayName(app.displayName, app.packageName)
        }
        val bootCount = currentBootCount()
        if (bootCount == null) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak dimulai: identitas boot Android tidak tersedia.")
            mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return
        }
        val startedAtWallClock = System.currentTimeMillis()
        try {
            controller.start(
                targetPackages = targetPackages,
                context = FocusSessionStartContext(
                    sessionId = UUID.randomUUID().toString(),
                    startedAtWallClockMillis = startedAtWallClock,
                    startedAtElapsedRealtimeMillis = SystemClock.elapsedRealtime(),
                    bootCount = bootCount,
                ),
            )
            runBlocking { (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(false) }
        } catch (_: Exception) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak dimulai: checkpoint terenkripsi gagal disimpan.")
            monitorHandler.post {
                runCatching {
                    runBlocking { (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true) }
                }
                controller.markRuntimeLimited()
            }
            mainHandler.post { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
            return
        }
        sessionStartMillis = startedAtWallClock
        synchronized(seenEventKeysLock) { seenEventKeys.clear() }
        sessionRunning = true
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SESSION", "STARTED", "Checkpoint sesi tersimpan dan service mulai memantau.")
        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        updateNotification("Sesi uji aktif. Memantau aplikasi pilihan secara lokal.")
        monitorHandler.removeCallbacks(pollTask)
        monitorHandler.post(pollTask)
    }

    /**
     * Debug-only timer exercise. The application controller remains the sole
     * authority for release eligibility; this service rechecks system access.
     */
    private fun startTemporaryAccessTimerTest(startId: Int) {
        if (!BuildConfig.DEBUG) {
            stopSelf(startId)
            return
        }
        if (!sessionRunning) {
            stopSelf(startId)
            return
        }
        if (!FocusAccess.hasUsageAccess(this) || !Settings.canDrawOverlays(this)) {
            transitionToLimited("Izin Focus tidak lagi tersedia. Sesi masuk status terbatas.")
            return
        }

        val bootCount = currentBootCount()
        if (bootCount == null) {
            transitionToLimited("Timer tidak dimulai: identitas boot Android tidak tersedia.")
            return
        }
        when (
            controller.startTemporaryAccess(
                nowElapsedRealtimeMillis = SystemClock.elapsedRealtime(),
                nowWallClockMillis = System.currentTimeMillis(),
                currentBootCount = bootCount,
                requiredCapabilitiesReady = true,
            )
        ) {
            TemporaryAccessStartOutcome.STARTED -> {
                (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_TIMER", "STARTED", "Timer akses sementara dimulai melalui jalur debug.")
                lastTimerNotificationMinute = null
                val timer = stateStore.snapshot().accessTimerSnapshot
                updateNotification(
                    "Simulasi akses sementara aktif. Sisa waktu: " +
                        formatRemaining(timer.remainingSeconds ?: 0L) + ".",
                )
            }
            TemporaryAccessStartOutcome.SESSION_NOT_RUNNING ->
                updateNotification("Timer tidak dimulai: sesi fokus tidak aktif.")
            TemporaryAccessStartOutcome.FOCUS_GATE_ACTIVE ->
                updateNotification("Timer tidak dimulai: gerbang fokus belum terlepas. Kembali ke Quran First setelah aplikasi target ditinggalkan.")
            TemporaryAccessStartOutcome.OVERLAY_OPERATION_PENDING ->
                updateNotification("Timer tidak dimulai: operasi gerbang fokus masih diproses.")
            TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_REMOVED ->
                updateNotification("Timer tidak dimulai: pelepasan overlay belum dapat dipastikan.")
            TemporaryAccessStartOutcome.OVERLAY_NOT_CONFIRMED_DRAWN ->
                transitionToLimited("Timer tidak dimulai: overlay target belum pernah terkonfirmasi selesai digambar sebelum dilepas.")
            TemporaryAccessStartOutcome.FOREGROUND_NOT_CONFIRMED ->
                updateNotification("Timer tidak dimulai: aplikasi target atau status foreground belum dapat dipastikan.")
            TemporaryAccessStartOutcome.FOREGROUND_OBSERVATION_STALE ->
                updateNotification("Timer tidak dimulai: bukti foreground sudah kedaluwarsa. Kembali ke Quran First lalu coba ulang.")
            TemporaryAccessStartOutcome.CAPABILITIES_NOT_READY ->
                updateNotification("Timer tidak dimulai: izin Usage Access atau overlay belum terkonfirmasi.")
            TemporaryAccessStartOutcome.TIMER_ALREADY_ACTIVE ->
                updateNotification("Timer akses sudah aktif. Timer tidak dapat dijeda atau diperpanjang.")
            TemporaryAccessStartOutcome.STORAGE_FAILURE ->
                transitionToLimited("Checkpoint timer gagal disimpan. Akses sementara tidak diaktifkan.")
        }
    }

    /** Reconcile on the existing monitor cycle; no separate scheduler is added. */
    private fun reconcileTemporaryAccessTimer() {
        val tick = controller.reconcileAccessTimer(
            nowElapsedRealtimeMillis = SystemClock.elapsedRealtime(),
            nowWallClockMillis = System.currentTimeMillis(),
        )
        if (tick.storageFailure) {
            transitionToLimited("Penyimpanan timer gagal diperbarui. Status Focus menjadi terbatas.")
            return
        }
        if (tick.snapshot.status == FocusTimerRuntimeStatus.ACTIVE) {
            val remainingSeconds = tick.snapshot.remainingSeconds ?: 0L
            val remainingMinute = (remainingSeconds + 59L) / 60L
            if (lastTimerNotificationMinute != remainingMinute) {
                lastTimerNotificationMinute = remainingMinute
                updateNotification(
                    "Akses sementara aktif. Sisa waktu: " +
                        formatRemaining(remainingSeconds) + ".",
                )
            }
        }

        if (!tick.expiredNow) return
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_TIMER", "EXPIRED", "Deadline timer akses tercapai.")
        lastTimerNotificationMinute = null
        when (val command = tick.overlayCommand) {
            is FocusOverlayCommand.Show -> {
                updateNotification("Waktu akses habis. Gerbang fokus sedang diaktifkan kembali.")
                mainHandler.post { applyOverlayShow(command) }
            }
            is FocusOverlayCommand.Hide,
            FocusOverlayCommand.None -> {
                updateNotification(
                    "Waktu akses habis. Focus kembali aktif dan menunggu aplikasi pilihan berikutnya.",
                )
            }
        }
    }

    /**
     * Restore only the existing durable session/grant. The repository and
     * controller run on the monitor worker; overlay reconciliation runs on main.
     */
    private fun recoverActiveSession() {
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_RECOVERY", "STARTED", "Pemeriksaan checkpoint sesi lama dimulai.")
        val generation = ++recoveryGeneration
        recoveryInProgress = true
        val app = application as QuranFirstApplication
        val suppressed = runCatching {
            runBlocking { app.focusPreferencesStore.recoverySuppressed.first() }
        }.getOrElse { true }
        if (suppressed) {
            finishRecoveryFailure(generation, "Pemulihan dibatalkan: sesi sebelumnya dihentikan pengguna. Mulai sesi baru secara manual.")
            return
        }
        if (!FocusAccess.hasUsageAccess(this) || !Settings.canDrawOverlays(this)) {
            runCatching { runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) } }
            controller.invalidateActiveSession()
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            finishRecoveryFailure(generation, "Sesi tidak dipulihkan: izin Usage Access atau overlay belum tersedia.")
            return
        }

        val bootCount = currentBootCount() ?: run {
            runCatching { runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) } }
            controller.invalidateActiveSession()
            finishRecoveryFailure(generation, "Sesi tidak dipulihkan: identitas boot Android tidak tersedia.")
            return
        }
        val outcome = runCatching {
            controller.restoreActiveSession(
                nowElapsedRealtimeMillis = SystemClock.elapsedRealtime(),
                nowWallClockMillis = System.currentTimeMillis(),
                currentBootCount = bootCount,
            )
        }.getOrElse {
            runCatching { runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) } }
            controller.invalidateActiveSession()
            FocusSessionRestoreOutcome.FAIL_CLOSED
        }
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_RECOVERY_CHECKPOINT", outcome.name, "Hasil pemeriksaan checkpoint; tidak ada grant baru yang dibuat oleh pencatat.")
        when (outcome) {
            FocusSessionRestoreOutcome.NO_SESSION -> {
                finishRecoveryFailure(generation, "Tidak ada sesi Focus aktif yang dapat dipulihkan.")
            }
            FocusSessionRestoreOutcome.FAIL_CLOSED -> {
                runCatching { runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) } }
                finishRecoveryFailure(generation, "Sesi tidak dipulihkan: checkpoint tidak valid atau penyimpanan tidak tersedia. Tidak ada grant baru dibuat.")
            }
            FocusSessionRestoreOutcome.RESTORED,
            FocusSessionRestoreOutcome.EXPIRED_GRANT -> {
                // Remove any orphaned overlay before trusting the restored state.
                mainHandler.post {
                    if (generation != recoveryGeneration) return@post
                    val overlayResult = runCatching { overlayHost.hide() }
                        .getOrElse { OverlayOperationResult.FAILED }
                    monitorHandler.post monitor@{
                        if (generation != recoveryGeneration) return@monitor
                        if (overlayResult != OverlayOperationResult.REMOVED &&
                            overlayResult != OverlayOperationResult.ALREADY_REMOVED
                        ) {
                            runCatching {
                                runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) }
                            }
                            controller.markRuntimeLimited()
                            stateStore.updateOverlayStatus(overlayResult.toRuntimeStatus())
                            finishRecoveryFailure(
                                generation,
                                "Sesi dipulihkan secara terbatas: status overlay lama tidak dapat dipastikan.",
                            )
                            return@monitor
                        }
                        when (controller.confirmOverlayRemoved()) {
                            OverlayRemovalConfirmationResult.CONFIRMED -> Unit
                            else -> {
                                controller.markRuntimeLimited()
                                stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
                                finishRecoveryFailure(
                                    generation,
                                    "Pemulihan dibatasi: status penghapusan overlay lama atau bukti tampilnya tidak dapat dipastikan.",
                                )
                                return@monitor
                            }
                        }
                        targetPackages = controller.current().targetPackages
                        targetDisplayNames = targetPackages.associateWith { "Aplikasi pilihan" }
                        sessionStartMillis = controller.currentSessionStartedAtWallClockMillis() ?: 0L
                        synchronized(seenEventKeysLock) { seenEventKeys.clear() }

                        val foregroundObservation = reconcileForegroundAfterRecovery()
                        if (!foregroundObservation.canResumeMonitoring) {
                            runCatching {
                                runBlocking { app.focusPreferencesStore.setRecoverySuppressed(true) }
                            }
                            controller.markRuntimeLimited()
                            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
                            finishRecoveryFailure(
                                generation,
                                "Sesi tidak dilanjutkan: status aplikasi foreground tidak dapat diverifikasi. " +
                                    "Pemantauan tetap dihentikan demi keamanan.",
                            )
                            return@monitor
                        }

                        recoveryInProgress = false
                        sessionRunning = true
                        app.focusDeviceTestJournal.record("FOCUS_RECOVERY_RESULT", if (outcome == FocusSessionRestoreOutcome.EXPIRED_GRANT) "EXPIRED" else "RESTORED", "Grant lama direkonsiliasi dan observasi foreground memenuhi syarat.")
                        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
                        when (foregroundObservation.result) {
                            ForegroundRecoveryResult.TARGET_FOREGROUND ->
                                foregroundObservation.targetPackage?.let(::applyRecoveredForegroundObservation)
                            ForegroundRecoveryResult.NON_TARGET_FOREGROUND ->
                                applyRecoveredForegroundObservation(NON_TARGET_FOREGROUND_MARKER)
                            ForegroundRecoveryResult.UNKNOWN -> Unit
                        }
                        val timerText = if (outcome == FocusSessionRestoreOutcome.EXPIRED_GRANT) {
                            "Grant lama telah kedaluwarsa. Focus aktif kembali."
                        } else {
                            val remaining = stateStore.snapshot().accessTimerSnapshot.remainingSeconds ?: 0L
                            "Grant yang sama dipulihkan. Sisa waktu: ${formatRemaining(remaining)}."
                        }
                        updateNotification("$timerText Pemantauan lokal dilanjutkan.")
                        monitorHandler.removeCallbacks(pollTask)
                        monitorHandler.post(pollTask)
                    }
                }
            }
        }
    }

    private fun finishRecoveryFailure(generation: Int, message: String) {
        if (generation != recoveryGeneration) return
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_RECOVERY_RESULT", "NOT_RESUMED", "Pemulihan tidak dilanjutkan; periksa status runtime pada laporan.")
        recoveryInProgress = false
        updateNotification(message)
        mainHandler.post {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    /**
     * Reconstruct foreground state from the beginning of this active session.
     * A short lookback could miss a target app that was already foreground when
     * the process died, so the complete current-session event window is used.
     * Null, empty, incomplete, or failed reads return UNKNOWN.
     */
    private fun reconcileForegroundAfterRecovery(): ForegroundRecoveryObservation {
        val targets = targetPackages
        val now = System.currentTimeMillis()
        val sessionStarted = controller.currentSessionStartedAtWallClockMillis()
            ?: return ForegroundRecoveryObservation.unknown()
        if (targets.isEmpty() || sessionStarted > now) {
            return ForegroundRecoveryObservation.unknown()
        }

        val manager = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            ?: return ForegroundRecoveryObservation.unknown()
        val events = runCatching { manager.queryEvents(sessionStarted, now) }
            .getOrNull() ?: return ForegroundRecoveryObservation.unknown()

        return ForegroundRecoveryReconciler.reconcile(
            targetPackages = targets,
            sessionStartedAtWallClockMillis = sessionStarted,
            nowWallClockMillis = now,
        ) {
            sequence {
                val event = UsageEvents.Event()
                while (events.hasNextEvent()) {
                    events.getNextEvent(event)
                    val transition = when (event.eventType) {
                        UsageEvents.Event.ACTIVITY_RESUMED,
                        UsageEvents.Event.MOVE_TO_FOREGROUND ->
                            ForegroundEventTransition.FOREGROUND
                        UsageEvents.Event.ACTIVITY_PAUSED,
                        UsageEvents.Event.ACTIVITY_STOPPED,
                        UsageEvents.Event.MOVE_TO_BACKGROUND ->
                            ForegroundEventTransition.BACKGROUND
                        else -> ForegroundEventTransition.OTHER
                    }
                    yield(
                        ForegroundRecoveryEvent(
                            timestampMillis = event.timeStamp,
                            packageName = event.packageName,
                            transition = transition,
                        ),
                    )
                }
            }
        }
    }

    private fun applyRecoveredForegroundObservation(packageForController: String) {
        val transition = controller.observeForegroundPackage(packageForController, SystemClock.elapsedRealtime())
        when (val command = transition.overlayCommand) {
            is FocusOverlayCommand.Show -> mainHandler.post { applyOverlayShow(command) }
            is FocusOverlayCommand.Hide -> mainHandler.post { applyOverlayHide(command) }
            FocusOverlayCommand.None -> Unit
        }
    }

    private fun currentBootCount(): Int? =
        runCatching {
            android.provider.Settings.Global.getInt(
                contentResolver,
                android.provider.Settings.Global.BOOT_COUNT,
            )
        }.getOrNull()?.takeIf { it >= 0 }

    private fun formatRemaining(totalSeconds: Long): String {
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        return "%02d:%02d".format(minutes, seconds)
    }

    private fun pollForegroundEvents() {
        if (!sessionRunning) return

        if (!FocusAccess.hasUsageAccess(this)) {
            stopForCapabilityLoss("Izin Usage Access dicabut. Sesi dihentikan.")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopForCapabilityLoss("Izin overlay dicabut. Sesi dihentikan.")
            return
        }

        reconcileTemporaryAccessTimer()

        val now = System.currentTimeMillis()
        val queryStart = maxOf(sessionStartMillis, now - EVENT_LOOKBACK_MILLIS)
        val events = runCatching {
            val usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager
            usageStats?.queryEvents(queryStart, now)
        }.getOrNull()
        if (events == null) {
            stopForCapabilityLoss("Data foreground tidak dapat dipastikan. Sesi masuk status terbatas.")
            return
        }

        val currentTargetPackages = targetPackages
        val currentTargetDisplayNames = targetDisplayNames
        try {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                if (!sessionRunning) break
                events.getNextEvent(event)
                val foregroundTransition =
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (!foregroundTransition) continue

                val observedPackage = event.packageName.orEmpty()
                if (observedPackage.isBlank()) continue

                val isSelectedTarget = observedPackage in currentTargetPackages
                // Do not retain unselected package IDs. A generic marker still
                // lets the state machine remove the gate when the user leaves
                // a target app for Quran First, Home, or another app.
                val packageForController = if (isSelectedTarget) {
                    observedPackage
                } else {
                    NON_TARGET_FOREGROUND_MARKER
                }
                val eventKey = "${event.timeStamp}:${event.eventType}:" +
                    if (isSelectedTarget) observedPackage else NON_TARGET_FOREGROUND_MARKER
                val isNewEvent = synchronized(seenEventKeysLock) {
                    seenEventKeys.add(eventKey)
                }
                if (!isNewEvent) continue

                val transition = controller.observeForegroundPackage(packageForController, SystemClock.elapsedRealtime())
                when (val command = transition.overlayCommand) {
                    is FocusOverlayCommand.Show -> {
                        val displayName = currentTargetDisplayNames[command.targetPackage] ?: "Aplikasi pilihan"
                        updateNotification(TargetAppPresentation.pendingMessage(displayName))
                        mainHandler.post { applyOverlayShow(command) }
                    }
                    is FocusOverlayCommand.Hide -> {
                        mainHandler.post { applyOverlayHide(command) }
                    }
                    FocusOverlayCommand.None -> Unit
                }
            }
        } catch (_: Exception) {
            stopForCapabilityLoss("Pembacaan event foreground gagal. Sesi masuk status terbatas.")
            return
        }
        trimSeenEvents()

        if (!sessionRunning) return
        monitorHandler.removeCallbacks(pollTask)
        monitorHandler.postDelayed(pollTask, POLL_INTERVAL_MILLIS)
        // A main-thread runtime failure may race with scheduling this next poll.
        if (!sessionRunning) monitorHandler.removeCallbacks(pollTask)
    }

    private fun stopForCapabilityLoss(message: String) {
        // Runtime state and observers are updated on the main thread, matching
        // the service's other overlay and UI-facing state transitions.
        mainHandler.post {
            if (!sessionRunning) return@post
            transitionToLimited(message)
        }
    }

    /**
     * A failed or uncertain platform operation ends automatic monitoring.
     * The foreground notification is retained only when overlay removal cannot
     * be confirmed, so the user still has a visible Stop/retry control.
     */
    private fun transitionToLimited(message: String) {
        if (Looper.myLooper() != Looper.getMainLooper()) {
            mainHandler.post { transitionToLimited(message) }
            return
        }
        if (!sessionRunning) return

        sessionRunning = false
        monitorHandler.removeCallbacks(pollTask)
        clearSessionSelection()

        val cleanupResult = runCatching { overlayHost.hide() }
            .getOrElse { OverlayOperationResult.FAILED }
        stateStore.updateOverlayStatus(cleanupResult.toRuntimeStatus())
        val overlayClosed = cleanupResult == OverlayOperationResult.REMOVED ||
            cleanupResult == OverlayOperationResult.ALREADY_REMOVED
        val notificationMessage = if (overlayClosed) {
            message
        } else {
            "$message Gerbang fokus belum dapat dipastikan tertutup. " +
                "Notifikasi tetap aktif agar Anda dapat mencoba penutupan kembali."
        }
        updateNotification(notificationMessage)
        monitorHandler.post {
            runCatching {
                runBlocking { (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true) }
            }
            controller.markRuntimeLimited()
            if (overlayClosed) {
                mainHandler.post {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                }
            }
        }
    }

    private fun applyOverlayShow(command: FocusOverlayCommand.Show) {
        val targetPackage = command.targetPackage
        if (!sessionRunning || !controller.isOverlayCommandCurrent(command)) {
            return
        }

        val displayName = targetDisplayNames[targetPackage] ?: "Aplikasi pilihan"
        val result = runCatching {
            overlayHost.show(displayName) {
                monitorHandler.post {
                    val drawn = controller.confirmOverlayDrawn(targetPackage, command.operationId)
                    if (!drawn &&
                        (controller.isOverlayCommandCurrent(command) ||
                            stateStore.snapshot().sessionStatus == FocusSessionRuntimeStatus.LIMITED)
                    ) {
                        mainHandler.post {
                            transitionToLimited("Status gerbang fokus tidak dapat dikonfirmasi setelah proses gambar. Sesi masuk status terbatas.")
                        }
                    }
                }
            }
        }.getOrElse { OverlayOperationResult.FAILED }
        when (result) {
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> {
                monitorHandler.post {
                    val attached = controller.confirmOverlayAttached(targetPackage, command.operationId)
                    if (!attached) {
                        if (controller.isOverlayCommandCurrent(command) ||
                            stateStore.snapshot().sessionStatus == FocusSessionRuntimeStatus.LIMITED
                        ) {
                            mainHandler.post {
                                transitionToLimited("Status pemasangan gerbang fokus tidak dapat disimpan atau sudah tidak berlaku.")
                            }
                        }
                    } else {
                        updateNotification(TargetAppPresentation.notificationMessage(displayName))
                    }
                }
            }
            OverlayOperationResult.PERMISSION_MISSING ->
                transitionToLimited("Izin overlay tidak tersedia. Sesi masuk status terbatas.")
            OverlayOperationResult.FAILED ->
                transitionToLimited("Gerbang fokus gagal dipasang. Sesi masuk status terbatas.")
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED ->
                transitionToLimited("Gerbang fokus tidak berhasil dipastikan terpasang. Sesi masuk status terbatas.")
        }
    }

    private fun applyOverlayHide(command: FocusOverlayCommand.Hide) {
        if (!sessionRunning || !controller.isOverlayCommandCurrent(command)) return

        val result = runCatching { overlayHost.hide() }
            .getOrElse { OverlayOperationResult.FAILED }
        when (result) {
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> {
                monitorHandler.post {
                    when (controller.confirmOverlayRemoved(command.operationId)) {
                        OverlayRemovalConfirmationResult.CONFIRMED -> {
                            updateNotification("Gerbang fokus ditutup dan status pelepasan disimpan. Pemantauan lokal tetap aktif.")
                        }
                        OverlayRemovalConfirmationResult.OVERLAY_NOT_DRAWN -> {
                            mainHandler.post {
                                transitionToLimited("Timer tidak dapat dimulai: overlay terpasang tetapi tidak pernah terkonfirmasi selesai digambar.")
                            }
                        }
                        OverlayRemovalConfirmationResult.STORAGE_FAILURE,
                        OverlayRemovalConfirmationResult.STALE_OPERATION -> {
                            mainHandler.post {
                                transitionToLimited("Status pelepasan gerbang fokus tidak dapat dipastikan. Sesi masuk status terbatas.")
                            }
                        }
                    }
                }
            }
            OverlayOperationResult.PERMISSION_MISSING,
            OverlayOperationResult.FAILED,
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED ->
                transitionToLimited(
                    "Gerbang fokus gagal ditutup atau status penutupannya tidak dapat dipastikan. " +
                        "Sesi masuk status terbatas.",
                )
        }
    }

    private fun clearSessionSelection() {
        targetPackages = emptySet()
        targetDisplayNames = emptyMap()
        sessionStartMillis = 0L
        synchronized(seenEventKeysLock) { seenEventKeys.clear() }
    }

    private fun trimSeenEvents() {
        synchronized(seenEventKeysLock) {
            while (seenEventKeys.size > MAX_SEEN_EVENTS) {
                val iterator = seenEventKeys.iterator()
                if (iterator.hasNext()) {
                    iterator.next()
                    iterator.remove()
                } else {
                    break
                }
            }
        }
    }

    /**
     * Recent Apps task removal is not a Stop Session command. The service does
     * not set stopWithTask and does not stop itself from this callback.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        controller.onTaskRemoved()
        if (sessionRunning) {
            updateNotification("Layar Quran First ditutup. Sesi uji tetap berjalan.")
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun stopSession() {
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SESSION_STOP", "REQUESTED", "Perintah penghentian sesi diterima oleh service.")
        recoveryGeneration++
        recoveryInProgress = false
        overlayCleanupForStart = false
        sessionRunning = false
        monitorHandler.removeCallbacks(pollTask)
        clearSessionSelection()

        val overlayResult = runCatching { overlayHost.hide() }
            .getOrElse { OverlayOperationResult.FAILED }
        stateStore.updateOverlayStatus(overlayResult.toRuntimeStatus())
        val overlayClosed = overlayResult == OverlayOperationResult.REMOVED ||
            overlayResult == OverlayOperationResult.ALREADY_REMOVED

        if (overlayClosed) {
            monitorHandler.post {
                runCatching {
                    runBlocking {
                        (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true)
                    }
                }
                val deletion = runCatching {
                    controller.stop(clearPersistedSession = true)
                }
                if (deletion.isSuccess) {
                    stateStore.updateSessionStatus(FocusSessionRuntimeStatus.STOPPED)
                    (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SESSION_STOP", "CONFIRMED", "Overlay tertutup dan checkpoint aktif berhasil dihapus.")
                    mainHandler.post {
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    }
                } else {
                    controller.invalidateActiveSession()
                    stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
                    mainHandler.post {
                        updateNotification("Sesi belum dapat dihentikan sepenuhnya: penghapusan checkpoint gagal. Notifikasi tetap tersedia; coba Hentikan sesi kembali.")
                    }
                }
            }
        } else {
            // Never report STOPPED while the overlay may still be attached.
            // Keep the foreground Stop action available for another attempt.
            monitorHandler.post {
                runCatching {
                    runBlocking { (application as QuranFirstApplication).focusPreferencesStore.setRecoverySuppressed(true) }
                }
                controller.markRuntimeLimited()
            }
            updateNotification(
                "Sesi dibatasi: gerbang fokus belum dapat dipastikan tertutup. " +
                    "Gunakan Hentikan sesi kembali untuk mencoba penutupan ulang.",
            )
        }
    }

    override fun onDestroy() {
        sessionRunning = false
        (application as QuranFirstApplication).focusDeviceTestJournal.record("FOCUS_SERVICE", "DESTROYED", "Callback onDestroy dipanggil; ini bukan bukti penyebab proses berhenti.")
        monitorHandler.removeCallbacks(pollTask)
        val overlayResult = runCatching { overlayHost.hide() }
            .getOrElse { OverlayOperationResult.FAILED }
        stateStore.updateOverlayStatus(overlayResult.toRuntimeStatus())

        // Do not delete or rewrite the durable checkpoint here. Android may
        // destroy this process during ordinary recovery; only explicit Stop
        // clears the persisted session. System process death normally has no
        // onDestroy callback at all.
        monitorThread.quitSafely()
        controller.stop(clearPersistedSession = false)
        clearSessionSelection()
        super.onDestroy()
    }

    private fun OverlayOperationResult.toRuntimeStatus(): BlockingOverlayRuntimeStatus =
        when (this) {
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> BlockingOverlayRuntimeStatus.ATTACHED
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> BlockingOverlayRuntimeStatus.NOT_ATTACHED
            OverlayOperationResult.PERMISSION_MISSING,
            OverlayOperationResult.FAILED -> BlockingOverlayRuntimeStatus.FAILED
        }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Sesi fokus Quran First",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Menampilkan status sesi fokus yang dimulai pengguna."
                setShowBadge(false)
            }
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun notificationsAvailable(): Boolean {
        val manager = getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            return manager.getNotificationChannel(CHANNEL_ID)?.importance != NotificationManager.IMPORTANCE_NONE
        }
        return true
    }

    private fun buildNotification(text: String, ongoing: Boolean): Notification {
        val stopIntent = Intent(this, FocusSessionService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this,
            STOP_REQUEST_CODE,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val openPendingIntent = packageManager.getLaunchIntentForPackage(packageName)?.let { launchIntent ->
            PendingIntent.getActivity(
                this,
                OPEN_REQUEST_CODE,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
            )
        }

        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_lock_idle_lock)
            .setContentTitle("Quran First — sesi fokus")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(openPendingIntent)
            .setCategory(Notification.CATEGORY_SERVICE)
            .setVisibility(Notification.VISIBILITY_PRIVATE)
            .setOngoing(ongoing)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    "Hentikan sesi",
                    stopPendingIntent,
                ).build(),
            )
            .build()
    }

    private fun updateNotification(text: String) {
        getSystemService(NotificationManager::class.java)
            ?.notify(NOTIFICATION_ID, buildNotification(text, ongoing = true))
    }

    companion object {
        private const val ACTION_START = "com.quranfirst.app.focus.action.START"
        private const val ACTION_STOP = "com.quranfirst.app.focus.action.STOP"
        private const val ACTION_START_ACCESS_TIMER_TEST = "com.quranfirst.app.focus.action.START_ACCESS_TIMER_TEST"
        private const val ACTION_RECOVER_AFTER_REBOOT = "com.quranfirst.app.focus.action.RECOVER_AFTER_REBOOT"
        private const val CHANNEL_ID = "quran_first_focus_session"
        private const val NOTIFICATION_ID = 4107
        private const val STOP_REQUEST_CODE = 4108
        private const val OPEN_REQUEST_CODE = 4109
        private const val POLL_INTERVAL_MILLIS = 1_000L
        private const val EVENT_LOOKBACK_MILLIS = 5_000L
        private const val MAX_SEEN_EVENTS = 128
        private const val NON_TARGET_FOREGROUND_MARKER = "NON_TARGET_FOREGROUND_EVENT"
        private const val EXTRA_TARGET_PACKAGES = "com.quranfirst.app.focus.extra.TARGET_PACKAGES"
        private const val EXTRA_TARGET_LABELS = "com.quranfirst.app.focus.extra.TARGET_LABELS"

        fun start(context: Context, selectedTargetApps: List<SelectableTargetApp>) {
            require(selectedTargetApps.isNotEmpty()) {
                "The focus session requires one or more user-selected apps."
            }
            require(
                selectedTargetApps.all {
                    it.packageName.isNotBlank() && it.packageName != context.packageName
                } && selectedTargetApps.map { it.packageName }.distinct().size == selectedTargetApps.size,
            ) {
                "The focus session can only receive distinct app choices returned by the system picker."
            }
            val orderedApps = selectedTargetApps.sortedBy { it.packageName }
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_START
                putStringArrayListExtra(
                    EXTRA_TARGET_PACKAGES,
                    ArrayList(orderedApps.map { it.packageName }),
                )
                putStringArrayListExtra(
                    EXTRA_TARGET_LABELS,
                    ArrayList(orderedApps.map { it.displayName }),
                )
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun requestRecovery(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_RECOVER_AFTER_REBOOT
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_STOP
                },
            )
        }

        fun startTemporaryAccessTimerTest(context: Context) {
            check(BuildConfig.DEBUG) { "Timer simulation is available only in debug builds." }
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_START_ACCESS_TIMER_TEST
                },
            )
        }
    }
}
