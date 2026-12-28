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
import android.provider.Settings
import com.quranfirst.app.MainActivity
import com.quranfirst.app.application.focus.BlockingOverlayRuntimeStatus
import com.quranfirst.app.application.focus.FocusOverlayCommand
import com.quranfirst.app.application.focus.FocusSessionController
import com.quranfirst.app.application.focus.FocusSessionRuntimeStatus
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.domain.focus.FocusPhase
import com.quranfirst.app.platform.android.QuranFirstApplication

/**
 * Device-feasibility runtime only.
 *
 * A user explicitly starts this service while the Activity is visible. It
 * observes only packages explicitly selected by the user in Android's system
 * picker and executes overlay commands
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
    private lateinit var controller: FocusSessionController
    private lateinit var overlayHost: BlockingOverlayHost
    private lateinit var stateStore: FocusSessionStateStore
    private var targetPackages: Set<String> = emptySet()
    private var targetDisplayNames: Map<String, String> = emptyMap()
    private val seenEventKeys = LinkedHashSet<String>()
    private var sessionStartMillis: Long = 0L

    @Volatile
    private var sessionRunning: Boolean = false

    private val pollTask = object : Runnable {
        override fun run() {
            pollForegroundEvents()
        }
    }

    override fun onCreate() {
        super.onCreate()
        val app = application as QuranFirstApplication
        stateStore = app.focusSessionStateStore
        controller = app.focusSessionController
        monitorThread = HandlerThread("QuranFirstFocusMonitor").apply { start() }
        monitorHandler = Handler(monitorThread.looper)
        overlayHost = BlockingOverlayHost(applicationContext)
        stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSession()
            ACTION_START -> {
                val packages = intent?.getStringArrayListExtra(EXTRA_TARGET_PACKAGES).orEmpty()
                val labels = intent?.getStringArrayListExtra(EXTRA_TARGET_LABELS).orEmpty()
                val selectedApps = packages.mapIndexed { index, packageName ->
                    SelectableTargetApp(
                        packageName = packageName,
                        displayName = labels.getOrNull(index).orEmpty(),
                    )
                }
                startSession(selectedApps)
            }
            else -> stopSelf(startId)
        }
        return START_NOT_STICKY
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

        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        createNotificationChannel()
        if (!notificationsAvailable()) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.STOPPED)
            stopSelf()
            return
        }

        try {
            val notification = buildNotification(
                "Sesi uji aktif. Memantau aplikasi pilihan secara lokal.",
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
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            stopSelf()
            return
        }

        if (!FocusAccess.hasUsageAccess(this)) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak aktif: izin Usage Access tidak tersedia.")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }
        if (!Settings.canDrawOverlays(this)) {
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            updateNotification("Sesi tidak aktif: izin overlay belum tersedia.")
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return
        }

        targetPackages = selectedPackages
        targetDisplayNames = selectedApps.associate { app ->
            app.packageName to app.displayName.ifBlank { app.packageName }
        }
        controller.start(targetPackages)
        sessionStartMillis = System.currentTimeMillis()
        seenEventKeys.clear()
        sessionRunning = true
        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.RUNNING)
        updateNotification("Sesi uji aktif. Memantau aplikasi pilihan secara lokal.")
        monitorHandler.removeCallbacks(pollTask)
        monitorHandler.post(pollTask)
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

                val isSelectedTarget = observedPackage in targetPackages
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
                if (!seenEventKeys.add(eventKey)) continue

                val transition = controller.observeForegroundPackage(packageForController)
                when (val command = transition.overlayCommand) {
                    is FocusOverlayCommand.Show -> {
                        val displayName = targetDisplayNames[command.targetPackage] ?: "Aplikasi pilihan"
                        updateNotification(TargetAppPresentation.pendingMessage(displayName))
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
        controller.markRuntimeLimited()
        mainHandler.post {
            if (!sessionRunning) return@post
            val result = overlayHost.hide()
            stateStore.updateOverlayStatus(result.toRuntimeStatus())
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
            sessionRunning = false
            updateNotification(message)
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        }
    }

    private fun applyOverlayShow(targetPackage: String) {
        if (!sessionRunning || controller.current().phase != FocusPhase.GATE_REQUIRED) return
        val displayName = targetDisplayNames[targetPackage] ?: "Aplikasi pilihan"
        when (overlayHost.show(displayName)) {
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.ATTACHED)
                updateNotification(TargetAppPresentation.notificationMessage(displayName))
            }
            OverlayOperationResult.PERMISSION_MISSING -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.FAILED)
                controller.markRuntimeLimited()
                updateNotification("Izin overlay tidak tersedia. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.FAILED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.FAILED)
                controller.markRuntimeLimited()
                updateNotification("Gerbang fokus gagal dipasang. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
                controller.markRuntimeLimited()
                updateNotification("Status gerbang fokus tidak dapat dipastikan. Sesi masuk status terbatas.")
            }
        }
    }

    private fun applyOverlayHide() {
        val result = overlayHost.hide()
        when (result) {
            OverlayOperationResult.REMOVED,
            OverlayOperationResult.ALREADY_REMOVED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.NOT_ATTACHED)
                if (sessionRunning && controller.current().phase == FocusPhase.FOCUSING) {
                    updateNotification("Gerbang fokus ditutup. Pemantauan lokal tetap aktif.")
                }
            }
            OverlayOperationResult.PERMISSION_MISSING,
            OverlayOperationResult.FAILED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.FAILED)
                controller.markRuntimeLimited()
                updateNotification("Gerbang fokus gagal ditutup. Sesi masuk status terbatas.")
            }
            OverlayOperationResult.ATTACHED,
            OverlayOperationResult.ALREADY_ATTACHED -> {
                stateStore.updateOverlayStatus(BlockingOverlayRuntimeStatus.UNKNOWN)
                controller.markRuntimeLimited()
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
        controller.onTaskRemoved()
        if (sessionRunning) {
            updateNotification("Layar Quran First ditutup. Sesi uji tetap berjalan.")
        }
        super.onTaskRemoved(rootIntent)
    }

    private fun stopSession() {
        monitorHandler.removeCallbacks(pollTask)
        val overlayResult = overlayHost.hide()
        stateStore.updateOverlayStatus(overlayResult.toRuntimeStatus())
        controller.stop()
        targetPackages = emptySet()
        targetDisplayNames = emptyMap()
        seenEventKeys.clear()
        sessionRunning = false
        stateStore.updateSessionStatus(FocusSessionRuntimeStatus.STOPPED)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        monitorHandler.removeCallbacks(pollTask)
        runCatching {
            val result = overlayHost.hide()
            stateStore.updateOverlayStatus(result.toRuntimeStatus())
        }
        if (sessionRunning) {
            sessionRunning = false
            stateStore.updateSessionStatus(FocusSessionRuntimeStatus.LIMITED)
        }
        monitorThread.quitSafely()
        controller.stop()
        targetPackages = emptySet()
        targetDisplayNames = emptyMap()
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

        fun stop(context: Context) {
            context.startService(
                Intent(context, FocusSessionService::class.java).apply {
                    action = ACTION_STOP
                },
            )
        }
    }
}
