package com.quranfirst.app

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import com.quranfirst.app.BuildConfig
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionStartOutcome
import com.quranfirst.app.platform.android.QuranFirstApplication
import com.quranfirst.app.presentation.focus.QuranFirstHome
import com.quranfirst.app.platform.android.diagnostics.DeviceTestReportActivity
import com.quranfirst.app.ui.theme.QuranFirstTheme

/**
 * Android Activity adapter: launches system Settings/permission UI, observes
 * immutable application state and forwards user actions. Platform operations
 * and diagnostic I/O are delegated to the application coordinator.
 */
class MainActivity : ComponentActivity() {
    private lateinit var coordinator: FocusPrototypeCoordinator
    private var uiState by mutableStateOf(FocusPrototypeUiState())
    private var stateSubscription: AutoCloseable? = null

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            requestStartFocusSession()
        } else if (::coordinator.isInitialized) {
            coordinator.notificationPermissionDenied()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as QuranFirstApplication
        app.reconcileLegacyManualLaunch()
        coordinator = app.focusPrototypeCoordinator
        uiState = coordinator.state()

        setContent {
            QuranFirstTheme {
                QuranFirstHome(
                    state = uiState,
                    onOpenUsageSettings = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onOpenOverlaySettings = {
                        val intent = Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName"),
                        )
                        startActivity(intent)
                    },
                    onProbeForegroundEvent = coordinator::probeForegroundEvent,
                    onStartOverlayTest = coordinator::showManualOverlayTest,
                    onStopOverlayTest = coordinator::removeManualOverlayTest,
                    onAddTargetApp = coordinator::openTargetAppPicker,
                    onTargetAppSelectionChanged = coordinator::setTargetAppSelected,
                    onCatalogTargetAppSelectionChanged = coordinator::setCatalogTargetAppSelected,
                    onDismissTargetAppPicker = coordinator::closeTargetAppPicker,
                    onStartFocusSession = ::requestStartFocusSession,
                    onStopFocusSession = coordinator::stopFocusSession,
                    onAccessDurationChanged = coordinator::setAccessDurationMinutes,
                    onTimerTest = {
                        coordinator.simulateQualifiedActivityForTimerTest(
                            android.os.SystemClock.elapsedRealtime(),
                        )
                    },
                    showTimerTestControls = BuildConfig.DEBUG,
                    onExport = coordinator::exportDiagnostic,
                    onOpenDeviceTestReport = { startActivity(Intent(this@MainActivity, DeviceTestReportActivity::class.java)) },
                )
            }
        }
    }

    override fun onStart() {
        super.onStart()
        stateSubscription = coordinator.observeState { newState ->
            if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) {
                uiState = newState
            } else {
                runOnUiThread { uiState = newState }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        coordinator.refreshSpecialAccess()
        coordinator.restoreActiveSessionTargets()
    }

    override fun onStop() {
        stateSubscription?.close()
        stateSubscription = null
        super.onStop()
    }

    override fun onDestroy() {
        // Manual test overlay remains Activity-lifecycle-bound. The started
        // focus-session service and its automatic overlay have separate owners.
        coordinator.removeManualOverlayTest()
        super.onDestroy()
    }

    private fun requestStartFocusSession() {
        val outcome = coordinator.startFocusSession()
        if (outcome == FocusSessionStartOutcome.NotificationPermissionRequired) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
