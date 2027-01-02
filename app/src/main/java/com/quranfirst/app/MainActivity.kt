package com.quranfirst.app

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import com.quranfirst.app.BuildConfig
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import com.quranfirst.app.application.focus.FocusPrototypeCoordinator
import com.quranfirst.app.application.entry.OnboardingActivityPlan
import com.quranfirst.app.application.focus.FocusPrototypeUiState
import com.quranfirst.app.application.focus.FocusSessionStartOutcome
import com.quranfirst.app.application.verification.TilawaRecordingController
import com.quranfirst.app.application.verification.TilawaRecordingState
import com.quranfirst.app.data.verification.TilawaLocalAssetBundle
import com.quranfirst.app.data.verification.TilawaLocalRecitationVerifier
import com.quranfirst.app.platform.android.audio.AndroidMicrophoneAudioSource
import com.quranfirst.app.platform.android.QuranFirstApplication
import com.quranfirst.app.presentation.QuranFirstRoot
import com.quranfirst.app.presentation.QuranFirstEntryFlow
import com.quranfirst.app.presentation.focus.QuranFirstHome
import com.quranfirst.app.ui.theme.QuranFirstTheme

/**
 * Android Activity adapter: launches system Settings/permission UI, observes
 * immutable application state and forwards user actions. Platform operations
 * and diagnostic I/O are delegated to the application coordinator.
 */
private data class PendingTilawaStart(
    val surah: Int,
    val ayahNumber: Int,
    val canonicalOrder: Int,
    val expectedWordCount: Int,
)

class MainActivity : ComponentActivity() {
    private lateinit var coordinator: FocusPrototypeCoordinator
    private lateinit var tilawaRecordingController: TilawaRecordingController
    private var uiState by mutableStateOf(FocusPrototypeUiState())
    private var tilawaState by mutableStateOf<TilawaRecordingState>(TilawaRecordingState.Idle)
    private var pendingTilawaStart: PendingTilawaStart? = null
    private var stateSubscription: AutoCloseable? = null

    private val microphonePermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val pending = pendingTilawaStart
        pendingTilawaStart = null
        if (granted && pending != null && ::tilawaRecordingController.isInitialized) {
            tilawaRecordingController.start(
                pending.surah,
                pending.ayahNumber,
                pending.canonicalOrder,
                pending.expectedWordCount,
            )
        } else if (!granted && ::tilawaRecordingController.isInitialized) {
            tilawaRecordingController.permissionDenied()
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
        val quranFirstApplication = application as QuranFirstApplication
        quranFirstApplication.recordMainActivityCreated()
        coordinator = quranFirstApplication.focusPrototypeCoordinator
        uiState = coordinator.state()
        val tilawaVerifier = TilawaLocalRecitationVerifier(this)
        tilawaRecordingController = TilawaRecordingController(
            verifier = tilawaVerifier,
            audioSourceFactory = { onStarted, onDuration ->
                AndroidMicrophoneAudioSource(this, onStarted, onDuration)
            },
            referenceChecksumSha256 = TilawaLocalAssetBundle.REFERENCE_SHA256,
            disposeVerifier = tilawaVerifier::dispose,
            onStateChanged = { state -> tilawaState = state },
        )

        setContent {
            QuranFirstTheme {
                val onboardingEntry = quranFirstApplication.onboardingEntryCoordinator
                val onboardingComplete by onboardingEntry.onboardingComplete.collectAsState(initial = null)
                val activityPlan by onboardingEntry.activityPlan.collectAsState(initial = OnboardingActivityPlan())
                val durationCoordinator = quranFirstApplication.focusAccessDurationCoordinator
                val durationScope = rememberCoroutineScope()
                var durationPreferencesReady by remember { mutableStateOf(false) }
                LaunchedEffect(durationCoordinator) {
                    try {
                        durationCoordinator.restoreStoredDuration()
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                        coordinator.reportAccessDurationPersistenceFailure()
                    }
                    durationPreferencesReady = true
                }
                val updateAccessDuration: (Int) -> Unit = { minutes ->
                    if (!coordinator.state().accessDurationSaving) {
                        coordinator.setAccessDurationSaving(true)
                        durationScope.launch {
                            try {
                                durationCoordinator.setAccessDurationMinutes(minutes)
                            } catch (cancelled: CancellationException) {
                                throw cancelled
                            } catch (_: Exception) {
                                coordinator.reportAccessDurationPersistenceFailure()
                            } finally {
                                coordinator.setAccessDurationSaving(false)
                            }
                        }
                    }
                }
                QuranFirstEntryFlow(
                    onboardingComplete = if (durationPreferencesReady) onboardingComplete else null,
                    focusState = uiState,
                    activityPlan = activityPlan,
                    onOpenUsageSettings = {
                        startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
                    },
                    onOpenOverlaySettings = {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName"),
                            ),
                        )
                    },
                    onOpenNotificationSettings = {
                        startActivity(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                            },
                        )
                    },
                    onAddTargetApp = coordinator::openTargetAppPicker,
                    onTargetAppSelectionChanged = coordinator::setTargetAppSelected,
                    onCatalogTargetAppSelectionChanged = coordinator::setCatalogTargetAppSelected,
                    onDismissTargetAppPicker = coordinator::closeTargetAppPicker,
                    loadVerseCount = { surah ->
                        withContext(Dispatchers.IO) {
                            quranFirstApplication.quranCorpusRepository.loadChapter(surah).verses.size
                        }
                    },
                    onAccessDurationChanged = updateAccessDuration,
                    onCompleteOnboarding = { selectedPlan ->
                        onboardingEntry.completeOnboarding(selectedPlan)
                    },
                ) { startOnFocus, onExitFocusSetup ->
                    QuranFirstRoot(
                        quranCorpusRepository = quranFirstApplication.quranCorpusRepository,
                        tilawaAssetBundle = quranFirstApplication.tilawaAssetBundle,
                        tilawaState = tilawaState,
                        onStartTilawaRecording = ::requestStartTilawaRecording,
                        onStopTilawaRecording = tilawaRecordingController::stop,
                        startOnFocus = startOnFocus,
                        onExitFocusSetup = onExitFocusSetup,
                    ) { focusModifier, onBack ->
                        QuranFirstHome(
                            modifier = focusModifier,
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
                            onOpenNotificationSettings = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
                                }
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
                            onAccessDurationChanged = updateAccessDuration,
                            onTimerTest = coordinator::simulateQualifiedActivityForTimerTest,
                            showTimerTestControls = BuildConfig.DEBUG,
                            onExport = coordinator::exportDiagnostic,
                            onBack = onBack,
                        )
                    }
                }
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
        if (::tilawaRecordingController.isInitialized) {
            // Leaving the foreground interrupts capture; it must not finalize an assessment.
            tilawaRecordingController.interrupt()
        }
        super.onStop()
    }

    override fun onDestroy() {
        // Manual test overlay remains Activity-lifecycle-bound. The started
        // focus-session service and its automatic overlay have separate owners.
        coordinator.removeManualOverlayTest()
        if (::tilawaRecordingController.isInitialized) {
            tilawaRecordingController.close()
        }
        super.onDestroy()
    }

    private fun requestStartTilawaRecording(
        surah: Int,
        ayahNumber: Int,
        canonicalOrderStart: Int,
        expectedWordCount: Int,
    ) {
        if (expectedWordCount < 1) {
            tilawaRecordingController.preparationFailed(
                "Referensi kata untuk ayat yang dipilih belum siap."
            )
            return
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
            tilawaRecordingController.start(surah, ayahNumber, canonicalOrderStart, expectedWordCount)
        } else {
            pendingTilawaStart = PendingTilawaStart(surah, ayahNumber, canonicalOrderStart, expectedWordCount)
            microphonePermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun requestStartFocusSession() {
        val outcome = coordinator.startFocusSession()
        if (outcome == FocusSessionStartOutcome.NotificationPermissionRequired) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}
