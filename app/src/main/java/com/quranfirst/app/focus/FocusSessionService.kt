package com.quranfirst.app.focus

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
import android.provider.Settings
import com.quranfirst.app.MainActivity
import com.quranfirst.app.application.focus.FocusOverlayCommand
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.focus.FocusPhase

/**
 * Device-feasibility runtime only.
 *
 * A user explicitly starts this service while the Activity is visible. It
 * observes only the two developer test packages and executes overlay commands
 * returned by the application-layer focus controller. This is an overlay
 * feasibility probe only; it does not grant temporary app access or verify
 * Quran reading.
 *
 * START_NOT_STICKY is intentional: if Android kills the process, this prototype
 * does not silently recreate a session whose state has not been persisted and
 * reconciled. Force-stop never triggers a restart.
 */
class FocusSessionService : Service() {
    private lateinit var monitorThread: HandlerThread
    private lateinit var monitorHandler: Handler
    private val mainHandler = Handler(Looper.getMainLooper())
    private var controller: FocusSessionController? = null
    private lateinit var overlayHost: BlockingOverlayHost
    private var targetPackages: Set<String> = emptySet()
    private val seenEventKeys = LinkedHashSet<String>()
    private var sessionStartMillis: Long = 0L

    private val pollTask = object : Runnable {
        override fun run() {
            pollForegroundEvents()
        }
    }

    override fun onCreate() {
        super.onCreate()
        running = false
        monitorThread = HandlerThread("QuranFirstFocusMonitor").apply { start() }
        monitorHandler = Handler(monitorThread.looper)
        overlayHost = BlockingOverlayHost(applicationContext)
        blockingOverlayStatus = "NOT_ATTACHED"
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSession()
            ACTION_START -> startSession()
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
    }

    private fun startSession() {
        if (running) {
            updateNotification("Sesi uji aktif. Pemantauan lokal tetap berjalan.")
            return
        }

        createNotificationChannel()
        if (!notificationsAvailable()) {
            stopSelf()
            return
        }

        try {
            val notification = buildNotification(
                "Sesi uji aktif. Memantau dua aplikasi uji secara lokal.",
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
        } catch (_: Exception) {
            stopSelf()
            return
        }

        if (!FocusAccess.hasUsageAccess(this)) {
            updateNotification("Sesi tidak aktif: izin Usage Access tidak tersedia.")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            updateNotification("Sesi tidak aktif: izin overlay belum tersedia.")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        targetPackages = TEST_TARGET_PACKAGES.toSet()
        controller = FocusSessionController(packageName).also { it.start(targetPackages) }
        sessionStartMillis = System.currentTimeMillis()
        seenEventKeys.clear()
        running = true
        updateNotification("Sesi uji aktif. Memantau WhatsApp dan Shopee secara lokal.")
        monitorHandler.removeCallbacks(pollTask)
        monitorHandler.post(pollTask)
    }

    private fun pollForegroundEvents() {
        if (!running) return

        if (!FocusAccess.hasUsageAccess(this)) {
            stopForCapabilityLoss("Izin Usage Access dicabut. Sesi dihentikan.")
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stopForCapabilityLoss("Izin overlay dicabut. Sesi dihentikan.")
            return
        }

        val now = System.currentTimeMillis()
        val queryStart = maxOf(sessionStartMillis, now - EVENT_LOOKBACK_MILLIS)
        val usageStats = getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val events = runCatching { usageStats.queryEvents(queryStart, now) }.getOrNull()

        if (events != null) {
            val event = UsageEvents.Event()
            while (events.hasNextEvent()) {
                events.getNextEvent(event)
                val foregroundTransition =
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                if (!foregroundTransition) continue

                val observedPackage = event.packageName.orEmpty()
                if (observedPackage.isBlank()) continue

                // Keep only a bounded, transient deduplication set. No usage
                // history or target package list is persisted or transmitted.
                val eventKey = "${event.timeStamp}:${event.eventType}:$observedPackage"
                if (!seenEventKeys.add(eventKey)) continue

                val transition = controller?.observeForegroundPackage(observedPackage) ?: continue
                when (val command = transition.overlayCommand) {
                    is FocusOverlayCommand.Show -> {
                        updateNotification(TargetAppPresentation.pendingMessage(command.targetPackage))
                        mainHandler.post { applyOverlayShow(command.targetPackage) }
                    }
                    FocusOverlayCommand.Hide -> {
                        mainHandler.post { applyOverlayHide() }
                    }
                    FocusOverlayCommand.None -> Unit
                }
            }
            trimSeenEvents()
        }

        monitorHandler.removeCallbacks(pollTask)
        monitorHandler.postDelayed(pollTask, POLL_INTERVAL_MILLIS)
    }

    private fun stopForCapabilityLoss(message: String) {
        controller?.markRuntimeLimited()
        mainHandler.post {
            if (!running) return@post
            val result = overlayHost.hide()
            blockingOverlayStatus = when (result) {
                OverlayOperationResult.REMOVED,
                OverlayOperationResult.ALREADY_REMOVED -> "NOT_ATTACHED"
                OverlayOperationResult.PERMISSION_MISSING,
                OverlayOperationResult.FAILED -> "FAILED"
                OverlayOperationResult.ATTACHED,
                OverlayOperationResult.ALREADY_ATTACHED -> "UNKNOWN"
            }
            updateNotification(message)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun applyOverlayShow(targetPackage: String) {
        if (!running || controller?.current()?.phase != FocusPhase.GATE_REQUIRED) return
        when (overlayHost.show(targetPackage)) {
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> {
                blockingOverlayStatus = "ATTACHED"
                updateNotification(TargetAppPresentation.notificationMessage(targetPackage))
            }
            OverlayOperationResult.PERMISSION_MISSING -> {
                blockingOverlayStatus = "FAILED"
                controller?.markRuntimeLimited()
                updateNotification("Izin overlay tidak tersedia. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.FAILED -> {
                blockingOverlayStatus = "FAILED"
                controller?.markRuntimeLimited()
                updateNotification("Gerbang fokus gagal dipasang. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> {
                blockingOverlayStatus = "UNKNOWN"
                controller?.markRuntimeLimited()
                updateNotification("Status gerbang fokus tidak dapat dipastikan. Sesi masuk status terbatas.")
            }
        }
    }

    private fun applyOverlayHide() {
        when (overlayHost.hide()) {
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> {
                blockingOverlayStatus = "NOT_ATTACHED"
                if (running && controller?.current()?.phase == FocusPhase.FOCUSING) {
                    updateNotification("Gerbang fokus ditutup. Pemantauan lokal tetap aktif.")
                }
            }
            OverlayOperationResult.PERMISSION_MISSING,
            OverlayOperationResult.FAILED -> {
                blockingOverlayStatus = "FAILED"
                controller?.markRuntimeLimited()
                updateNotification("Gerbang fokus gagal ditutup. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> {
                blockingOverlayStatus = "UNKNOWN"
                controller?.markRuntimeLimited()
                updateNotification("Status penutupan gerbang tidak dapat dipastikan.")
            }
        }
    }

    private fun trimSeenEvents() {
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

    /**
     * Recent Apps task removal is not a Stop Session command. The service does
     * not set stopWithTask and does not stop itself from this callback.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        controller?.onTaskRemoved()
        if (running) {
            updateNotification("Layar Quran First ditutup. Sesi uji tetap berjalan.")
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun stopSession() {
        monitorHandler.removeCallbacks(pollTask)
        val overlayResult = overlayHost.hide()
        blockingOverlayStatus = when (overlayResult) {
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> "NOT_ATTACHED"
            OverlayOperationResult.PERMISSION_MISSING,
            OverlayOperationResult.FAILED -> "FAILED"
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> "UNKNOWN"
        }
        controller?.stop()
        controller = null
        targetPackages = emptySet()
        seenEventKeys.clear()
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitorHandler.removeCallbacks(pollTask)
        runCatching {
            val result = overlayHost.hide()
            blockingOverlayStatus = when (result) {
                OverlayOperationResult.REMOVED,
                OverlayOperationResult.ALREADY_REMOVED -> "NOT_ATTACHED"
                OverlayOperationResult.PERMISSION_MISSING,
                OverlayOperationResult.FAILED -> "FAILED"
                OverlayOperationResult.ATTACHED,
                OverlayOperationResult.ALREADY_ATTACHED -> "UNKNOWN"
            }
        }
        monitorThread.quitSafely()
        controller?.stop()
        controller = null
        running = false
        super.onDestroy()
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
        val openIntent = Intent(this, MainActivity::class.java)
        val openPendingIntent = PendingIntent.getActivity(
            this,
            OPEN_REQUEST_CODE,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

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
        private const val CHANNEL_ID = "quran_first_focus_session"
        private const val NOTIFICATION_ID = 4107
        private const val STOP_REQUEST_CODE = 4108
        private const val OPEN_REQUEST_CODE = 4109
        private const val POLL_INTERVAL_MILLIS = 1_000L
        private const val EVENT_LOOKBACK_MILLIS = 5_000L
        private const val MAX_SEEN_EVENTS = 128

        // Developer-only allowlist for the Samsung device test. Not a user app picker.
        private val TEST_TARGET_PACKAGES = listOf(
            "com.whatsapp",
            "com.shopee.id",
        )

        @Volatile
        var running: Boolean = false
            private set

        @Volatile
        var blockingOverlayStatus: String = "NOT_ATTACHED"
            private set

        fun start(context: Context) {
            val intent = Intent(context, FocusSessionService::class.java).apply {
                action = ACTION_START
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
    }
}
