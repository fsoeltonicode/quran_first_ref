package com.quranfirst.app.platform.android.focus

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.quranfirst.app.application.focus.FocusPrototypeCapabilities
import com.quranfirst.app.application.focus.FocusPrototypeGateway
import com.quranfirst.app.application.focus.FocusSessionStartOutcome
import com.quranfirst.app.application.focus.FocusSessionStateStore
import com.quranfirst.app.application.focus.ForegroundAppObservation
import com.quranfirst.app.application.focus.ManualOverlayTestOutcome
import com.quranfirst.app.application.focus.SelectableTargetApp
import com.quranfirst.app.platform.android.diagnostics.AndroidDiagnosticExporter

/**
 * Android adapter for permissions, package metadata, system Settings, service,
 * overlay test and document export. Product/UI decisions remain in the
 * application coordinator.
 */
internal class AndroidFocusPrototypeGateway(
    context: Context,
    sessionStateStore: FocusSessionStateStore,
) : FocusPrototypeGateway {
    private val appContext = context.applicationContext
    private val manualOverlayHost = ManualOverlayTestHost(appContext)
    private val diagnosticExporter = AndroidDiagnosticExporter(appContext, sessionStateStore)

    override fun readCapabilities(): FocusPrototypeCapabilities =
        FocusPrototypeCapabilities(
            usageAccessGranted = FocusAccess.hasUsageAccess(appContext),
            overlayPermissionGranted = Settings.canDrawOverlays(appContext),
        )

    override fun selectableTargetApps(): List<SelectableTargetApp> =
        SupportedTargetAppCatalog.installedApps(appContext)

    override fun latestForegroundApp(): ForegroundAppObservation? =
        FocusAccess.latestForegroundApp(appContext)

    override fun startFocusSession(
        selectedTargetPackages: Set<String>,
    ): FocusSessionStartOutcome {
        if (!SupportedTargetAppCatalog.isSupportedSelection(selectedTargetPackages)) {
            return FocusSessionStartOutcome.TargetAppSelectionRequired
        }

        val currentlyInstalledPackages = SupportedTargetAppCatalog.installedApps(appContext)
            .mapTo(mutableSetOf()) { it.packageName }
        if (!currentlyInstalledPackages.containsAll(selectedTargetPackages)) {
            return FocusSessionStartOutcome.SelectedTargetAppsUnavailable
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
            FocusSessionService.start(appContext, selectedTargetPackages)
            FocusSessionStartOutcome.Started
        }.getOrElse { failure ->
            FocusSessionStartOutcome.Failed(failure.javaClass.simpleName)
        }
    }

    override fun stopFocusSession(): Result<Unit> = runCatching {
        FocusSessionService.stop(appContext)
    }

    override fun showManualOverlay(
        onDismiss: () -> Unit,
    ): ManualOverlayTestOutcome = manualOverlayHost.show(onDismiss)

    override fun removeManualOverlay(): Boolean = manualOverlayHost.remove()

    override fun exportDiagnostic(
        destination: String,
        usageAccessGranted: Boolean,
        overlayPermissionGranted: Boolean,
    ): Result<Unit> = diagnosticExporter.export(
        destination = Uri.parse(destination),
        usageAccessGranted = usageAccessGranted,
        overlayPermissionGranted = overlayPermissionGranted,
    )
}
