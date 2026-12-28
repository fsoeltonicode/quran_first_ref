package com.quranfirst.app.application.focus

import java.util.concurrent.CopyOnWriteArraySet

data class FocusPrototypeCapabilities(
    val usageAccessGranted: Boolean,
    val overlayPermissionGranted: Boolean,
)

data class ForegroundAppObservation(
    val packageName: String,
    val ageSeconds: Long,
)

sealed interface FocusSessionStartOutcome {
    data object Started : FocusSessionStartOutcome
    data object UsageAccessRequired : FocusSessionStartOutcome
    data object OverlayPermissionRequired : FocusSessionStartOutcome
    data object NotificationPermissionRequired : FocusSessionStartOutcome
    data object NotificationsDisabled : FocusSessionStartOutcome
    data class Failed(val reason: String) : FocusSessionStartOutcome
}

enum class ManualOverlayTestOutcome {
    SHOWN,
    ALREADY_SHOWN,
    PERMISSION_REQUIRED,
    FAILED,
}

/**
 * Application-owned port for the Android feasibility prototype. The Android
 * adapter implements this contract; Activity and Compose do not call platform
 * services directly.
 */
interface FocusPrototypeGateway {
    fun readCapabilities(): FocusPrototypeCapabilities
    fun latestForegroundApp(): ForegroundAppObservation?
    fun startFocusSession(): FocusSessionStartOutcome
    fun stopFocusSession(): Result<Unit>
    fun showManualOverlay(onDismiss: () -> Unit): ManualOverlayTestOutcome
    fun removeManualOverlay(): Boolean
    fun exportDiagnostic(
        destination: String,
        usageAccessGranted: Boolean,
        overlayPermissionGranted: Boolean,
    ): Result<Unit>
}

/**
 * Immutable presentation state produced by the application coordinator.
 */
data class FocusPrototypeUiState(
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val focusProbeMessage: String = "Belum ada pengujian deteksi aplikasi.",
    val overlayMessage: String = "Overlay belum dijalankan.",
    val focusSessionMessage: String = "Sesi uji belum dijalankan.",
    val exportMessage: String = "Laporan hanya dibuat saat Anda menekan tombol ekspor.",
)

/**
 * Coordinates prototype use cases and exposes immutable snapshots to the
 * presentation layer. Android-specific work is delegated through the gateway.
 */
class FocusPrototypeCoordinator(
    private val gateway: FocusPrototypeGateway,
    private val sessionStateStore: FocusSessionStateStore,
) {
    private val lock = Any()
    private val observers = CopyOnWriteArraySet<(FocusPrototypeUiState) -> Unit>()

    @Volatile
    private var currentState = FocusPrototypeUiState(
        focusSessionMessage = sessionMessage(sessionStateStore.snapshot()),
    )

    private val runtimeSubscription = sessionStateStore.observe { runtime ->
        updateState { it.copy(focusSessionMessage = sessionMessage(runtime)) }
    }

    fun state(): FocusPrototypeUiState = currentState

    fun observeState(observer: (FocusPrototypeUiState) -> Unit): AutoCloseable {
        observers += observer
        runCatching { observer(state()) }
        return AutoCloseable { observers -= observer }
    }

    fun refreshSpecialAccess() {
        runCatching { gateway.readCapabilities() }
            .onSuccess { capabilities ->
                updateState {
                    it.copy(
                        usageAccessGranted = capabilities.usageAccessGranted,
                        overlayPermissionGranted = capabilities.overlayPermissionGranted,
                    )
                }
            }
            .onFailure {
                updateState {
                    it.copy(
                        usageAccessGranted = false,
                        overlayPermissionGranted = false,
                    )
                }
            }
    }

    fun probeForegroundEvent() {
        if (!state().usageAccessGranted) {
            updateState { it.copy(focusProbeMessage = "Aktifkan Usage Access terlebih dahulu.") }
            return
        }

        runCatching { gateway.latestForegroundApp() }
            .onSuccess { observation ->
                val message = if (observation == null) {
                    "Belum ditemukan aplikasi yang dibuka sebelum Quran First dalam 5 menit terakhir. Buka aplikasi lain, kembali ke Quran First, lalu ulangi."
                } else {
                    "Aplikasi terakhir sebelum Quran First dibuka: \${observation.packageName} (sekitar \${observation.ageSeconds} detik lalu). Launcher diabaikan. Hanya ditampilkan sementara di perangkat ini."
                }
                updateState { it.copy(focusProbeMessage = message) }
            }
            .onFailure { failure ->
                updateState {
                    it.copy(focusProbeMessage = "Uji event gagal (\${failure.javaClass.simpleName}).")
                }
            }
    }

    fun showManualOverlayTest() {
        if (!state().overlayPermissionGranted) {
            updateState { it.copy(overlayMessage = "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android.") }
            return
        }

        val outcome = runCatching {
            gateway.showManualOverlay {
                updateState { it.copy(overlayMessage = "Overlay uji sudah ditutup.") }
            }
        }.getOrElse {
            ManualOverlayTestOutcome.FAILED
        }

        val message = when (outcome) {
            ManualOverlayTestOutcome.SHOWN ->
                "Overlay uji aktif. Pindah ke aplikasi lain untuk memeriksa apakah panel tetap terlihat."
            ManualOverlayTestOutcome.ALREADY_SHOWN ->
                "Overlay uji sudah aktif. Pindah ke aplikasi lain untuk memeriksanya."
            ManualOverlayTestOutcome.PERMISSION_REQUIRED ->
                "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android."
            ManualOverlayTestOutcome.FAILED ->
                "Gagal menampilkan overlay uji."
        }
        updateState { it.copy(overlayMessage = message) }
    }

    fun removeManualOverlayTest() {
        val removed = runCatching { gateway.removeManualOverlay() }.getOrDefault(false)
        updateState {
            it.copy(
                overlayMessage = if (removed) {
                    "Overlay uji sudah ditutup."
                } else {
                    it.overlayMessage
                },
            )
        }
    }

    fun startFocusSession(): FocusSessionStartOutcome {
        val outcome = runCatching { gateway.startFocusSession() }
            .getOrElse { FocusSessionStartOutcome.Failed(it.javaClass.simpleName) }

        if (outcome == FocusSessionStartOutcome.Started) {
            // The service is started asynchronously. Publish STARTING now so a
            // second user action (Stop) cannot race ahead of onStartCommand.
            sessionStateStore.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        }

        val message = when (outcome) {
            FocusSessionStartOutcome.Started ->
                "Permintaan memulai sesi dikirim. Pastikan notifikasi Quran First muncul."
            FocusSessionStartOutcome.UsageAccessRequired ->
                "Aktifkan Usage Access sebelum memulai sesi uji."
            FocusSessionStartOutcome.OverlayPermissionRequired ->
                "Aktifkan izin overlay agar gerbang fokus otomatis dapat diuji."
            FocusSessionStartOutcome.NotificationPermissionRequired ->
                "Berikan izin notifikasi agar sesi fokus terlihat dan memiliki kontrol berhenti."
            FocusSessionStartOutcome.NotificationsDisabled ->
                "Notifikasi Quran First dinonaktifkan. Aktifkan notifikasi di Pengaturan Android."
            is FocusSessionStartOutcome.Failed ->
                "Gagal memulai sesi uji (\${outcome.reason})."
        }
        updateState { it.copy(focusSessionMessage = message) }
        return outcome
    }

    fun notificationPermissionDenied() {
        updateState {
            it.copy(
                focusSessionMessage = "Izin notifikasi diperlukan agar sesi selalu terlihat dan dapat dihentikan dari notifikasi.",
            )
        }
    }

    fun stopFocusSession() {
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus != FocusSessionRuntimeStatus.RUNNING &&
            runtimeStatus != FocusSessionRuntimeStatus.STARTING
        ) {
            updateState { it.copy(focusSessionMessage = "Tidak ada sesi uji yang sedang berjalan.") }
            return
        }

        gateway.stopFocusSession()
            .onSuccess {
                updateState {
                    it.copy(focusSessionMessage = "Perintah berhenti dikirim. Periksa notifikasi untuk memastikan sesi berakhir.")
                }
            }
            .onFailure { failure ->
                updateState {
                    it.copy(focusSessionMessage = "Gagal mengirim perintah berhenti (\${failure.javaClass.simpleName}).")
                }
            }
    }

    fun exportDiagnostic(destination: String?) {
        if (destination.isNullOrBlank()) {
            updateState { it.copy(exportMessage = "Ekspor dibatalkan.") }
            return
        }

        gateway.exportDiagnostic(
            destination = destination,
            usageAccessGranted = state().usageAccessGranted,
            overlayPermissionGranted = state().overlayPermissionGranted,
        ).onSuccess {
            updateState { it.copy(exportMessage = "Laporan diagnostik berhasil disimpan. Lampirkan file JSON ini di chat.") }
        }.onFailure { failure ->
            updateState {
                it.copy(exportMessage = "Gagal mengekspor laporan (\${failure.javaClass.simpleName}).")
            }
        }
    }

    private fun updateState(reducer: (FocusPrototypeUiState) -> FocusPrototypeUiState) {
        val updated = synchronized(lock) {
            reducer(currentState).also { currentState = it }
        }
        observers.forEach { observer -> runCatching { observer(updated) } }
    }

    private fun sessionMessage(runtime: FocusSessionRuntimeSnapshot): String =
        when (runtime.sessionStatus) {
            FocusSessionRuntimeStatus.STOPPED -> "Sesi uji tidak sedang berjalan."
            FocusSessionRuntimeStatus.STARTING ->
                "Permintaan memulai sesi dikirim. Pastikan notifikasi Quran First muncul."
            FocusSessionRuntimeStatus.RUNNING ->
                if (runtime.overlayStatus == BlockingOverlayRuntimeStatus.FAILED) {
                    "Sesi uji berjalan, tetapi gerbang fokus mengalami kegagalan. Periksa notifikasi."
                } else {
                    "Sesi uji berjalan sebagai service dengan notifikasi aktif."
                }
            FocusSessionRuntimeStatus.LIMITED ->
                "Sesi uji tidak aktif karena runtime atau izin terbatas. Periksa notifikasi dan izin Android."
        }
}
