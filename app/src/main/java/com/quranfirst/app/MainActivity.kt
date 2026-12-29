package com.quranfirst.app

import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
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

    private val targetAppPickerLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (!::coordinator.isInitialized) return@registerForActivityResult
        if (result.resultCode != Activity.RESULT_OK) {
            coordinator.targetAppPickerCancelled()
        } else {
            val component = result.data?.component
            when {
                component == null -> coordinator.targetAppPickerUnavailable()
                component.packageName == packageName -> coordinator.rejectOwnAppSelection()
                else -> coordinator.addSelectedTargetApp(
                    packageName = component.packageName,
                    activityClassName = component.className,
                )
            }
        }
    }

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
        coordinator = (application as QuranFirstApplication).focusPrototypeCoordinator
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
                    onAddTargetApp = ::openSystemAppPicker,
                    onTargetAppSelectionChanged = coordinator::setTargetAppSelected,
                    onRenameTargetApp = coordinator::renameSelectedTargetApp,
                    onStartFocusSession = ::requestStartFocusSession,
                    onStopFocusSession = coordinator::stopFocusSession,
                    onExport = coordinator::exportDiagnostic,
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

    private fun openSystemAppPicker() {
        val launchableAppsIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val pickerIntent = Intent(Intent.ACTION_PICK_ACTIVITY).apply {
            putExtra(Intent.EXTRA_INTENT, launchableAppsIntent)
            putExtra(Intent.EXTRA_TITLE, "Pilih aplikasi yang ingin dibatasi")
        }
        try {
            targetAppPickerLauncher.launch(pickerIntent)
        } catch (_: ActivityNotFoundException) {
            coordinator.targetAppPickerUnavailable()
        } catch (_: SecurityException) {
            coordinator.targetAppPickerUnavailable()
        }
    }

    private fun requestStartFocusSession() {
        val outcome = coordinator.startFocusSession()
        if (outcome == FocusSessionStartOutcome.NotificationPermissionRequired) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
