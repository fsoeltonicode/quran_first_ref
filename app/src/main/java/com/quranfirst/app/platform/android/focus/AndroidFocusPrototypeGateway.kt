package com.quranfirst.app.platform.android.focus

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.LauncherApps
import android.os.Process
import com.quranfirst.app.data.local.RoomFocusSessionRepository
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.quranfirst.app.application.focus.FocusDiagnosticSnapshot
import com.quranfirst.app.application.focus.FocusPrototypeCapabilities
import com.quranfirst.app.application.focus.FocusPrototypeGateway
import com.quranfirst.app.application.focus.FocusSessionStartOutcome
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.data.local.QuranFirstDatabase
import java.util.concurrent.CompletableFuture
import com.quranfirst.app.application.focus.ForegroundAppObservation
import com.quranfirst.app.application.focus.ManualOverlayTestOutcome
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.platform.android.diagnostics.AndroidDiagnosticExporter
import com.quranfirst.app.platform.android.diagnostics.FocusDeviceTestJournal

/**
 * Android adapter for permissions, package metadata, system Settings, service,
 * overlay test and document export. Product/UI decisions remain in the
 * application coordinator.
 */
internal class AndroidFocusPrototypeGateway(
    context: Context,
    sessionStateStore: FocusSessionStateStore,
    private val databaseReady: CompletableFuture<QuranFirstDatabase>,
    journal: FocusDeviceTestJournal,
) : FocusPrototypeGateway {
    private val appContext = context.applicationContext
    private val manualOverlayHost = ManualOverlayTestHost(appContext)
    private val diagnosticExporter = AndroidDiagnosticExporter(appContext, sessionStateStore, journal)

    override fun readCapabilities(): FocusPrototypeCapabilities =
        FocusPrototypeCapabilities(
            usageAccessGranted = FocusAccess.hasUsageAccess(appContext),
            overlayPermissionGranted = Settings.canDrawOverlays(appContext),
        )

    override fun launchableTargetApps(): List<SelectableTargetApp> =
        AndroidLaunchableTargetAppCatalog(appContext).load()

    override fun activeSessionSelectedTargetApps(): List<SelectableTargetApp> {
        // Called on the application worker; wait for encrypted DB initialization
        // instead of mistaking an early startup race for an empty target list.
        val checkpoint = RoomFocusSessionRepository(databaseReady).loadActiveSession() ?: return emptyList()
        val launcherApps = appContext.getSystemService(LauncherApps::class.java)
        return checkpoint.selectedTargetPackageIds.map { packageName ->
            val activity = runCatching {
                launcherApps?.getActivityList(packageName, Process.myUserHandle())?.firstOrNull()
            }.getOrNull()
            val activityClassName = activity?.componentName?.className.orEmpty()
            if (activityClassName.isNotBlank()) {
                SelectedTargetAppResolver.resolve(appContext, packageName, activityClassName)
                    ?: SelectableTargetApp(
                        packageName = packageName,
                        displayName = "Nama aplikasi tidak tersedia",
                        activityClassName = activityClassName,
                        metadataComplete = false,
                    )
            } else {
                SelectableTargetApp(
                    packageName = packageName,
                    displayName = "Aplikasi tersimpan (metadata tidak tersedia)",
                    metadataComplete = false,
                )
            }
        }
    }

    override fun resolveSelectedTargetApp(
        packageName: String,
        activityClassName: String,
    ): SelectableTargetApp? = SelectedTargetAppResolver.resolve(
        context = appContext,
        packageName = packageName,
        activityClassName = activityClassName,
    )

    override fun latestForegroundApp(targetPackages: Set<String>): ForegroundAppObservation? =
        FocusAccess.latestForegroundApp(appContext, targetPackages)

    override fun startFocusSession(
        selectedTargetApps: List<SelectableTargetApp>,
    ): FocusSessionStartOutcome {
        if (!databaseReady.isDone || databaseReady.isCompletedExceptionally || databaseReady.isCancelled) {
            return FocusSessionStartOutcome.Failed(
                "Penyimpanan lokal terenkripsi belum siap. Sesi tidak dimulai.",
            )
        }
        if (selectedTargetApps.isEmpty() ||
            selectedTargetApps.any { it.packageName.isBlank() || it.packageName == appContext.packageName } ||
            selectedTargetApps.map { it.packageName }.distinct().size != selectedTargetApps.size
        ) {
            return FocusSessionStartOutcome.TargetAppSelectionRequired
        }

        if (!FocusAccess.hasUsageAccess(appContext)) {
            return FocusSessionStartOutcome.UsageAccessRequired
        }
        if (!Settings.canDrawOverlays(appContext)) {
            return FocusSessionStartOutcome.OverlayPermissionRequired
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            appContext.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            return FocusSessionStartOutcome.NotificationPermissionRequired
        }
        val notificationManager =
            appContext.getSystemService(NotificationManager::class.java)
        if (notificationManager?.areNotificationsEnabled() != true) {
            return FocusSessionStartOutcome.NotificationsDisabled
        }

        return runCatching {
            FocusSessionService.start(appContext, selectedTargetApps)
            FocusSessionStartOutcome.Started
        }.getOrElse { failure ->
            FocusSessionStartOutcome.Failed(failure.javaClass.simpleName)
        }
    }

    override fun stopFocusSession(): Result<Unit> = runCatching {
        FocusSessionService.stop(appContext)
    }

    override fun startTemporaryAccessTimerTest(): Result<Unit> = runCatching {
        FocusSessionService.startTemporaryAccessTimerTest(appContext)
    }

    override fun showManualOverlay(
        onDismiss: () -> Unit,
    ): ManualOverlayTestOutcome = manualOverlayHost.show(onDismiss)

    override fun removeManualOverlay(): Boolean = manualOverlayHost.remove()

    override fun exportDiagnostic(
        destination: String,
        snapshot: FocusDiagnosticSnapshot,
    ): Result<Unit> = diagnosticExporter.export(
        destination = Uri.parse(destination),
        focusSnapshot = snapshot,
    )
}
