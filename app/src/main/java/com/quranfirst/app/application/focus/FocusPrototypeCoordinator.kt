package com.quranfirst.app.application.focus

import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Executor

data class FocusPrototypeCapabilities(
    val usageAccessGranted: Boolean,
    val overlayPermissionGranted: Boolean,
)

data class ForegroundAppObservation(
    val packageName: String,
    val ageSeconds: Long,
)

data class SelectableTargetApp(
    val packageName: String,
    val displayName: String,
)

sealed interface FocusSessionStartOutcome {
    data object Started : FocusSessionStartOutcome
    data object TargetAppSelectionRequired : FocusSessionStartOutcome
    data object SelectedTargetAppsUnavailable : FocusSessionStartOutcome
    data object SessionAlreadyActive : FocusSessionStartOutcome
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

interface FocusPrototypeGateway {
    fun readCapabilities(): FocusPrototypeCapabilities
    fun resolveSelectedTargetApp(packageName: String, activityClassName: String): SelectableTargetApp?
    fun latestForegroundApp(): ForegroundAppObservation?
    fun startFocusSession(selectedTargetApps: List<SelectableTargetApp>): FocusSessionStartOutcome
    fun stopFocusSession(): Result<Unit>
    fun showManualOverlay(onDismiss: () -> Unit): ManualOverlayTestOutcome
    fun removeManualOverlay(): Boolean
    fun exportDiagnostic(
        destination: String,
        usageAccessGranted: Boolean,
        overlayPermissionGranted: Boolean,
    ): Result<Unit>
}

data class FocusPrototypeUiState(
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val selectableTargetApps: List<SelectableTargetApp> = emptyList(),
    val selectedTargetPackages: Set<String> = emptySet(),
    val focusSessionRuntimeStatus: FocusSessionRuntimeStatus = FocusSessionRuntimeStatus.STOPPED,
    val targetAppsLoading: Boolean = false,
    val targetAppsMessage: String = "Belum ada aplikasi dipilih. Tekan Tambah aplikasi untuk memilih.",
    val focusProbeMessage: String = "Belum ada pengujian deteksi aplikasi.",
    val overlayMessage: String = "Overlay belum dijalankan.",
    val focusSessionMessage: String = "Sesi uji belum dijalankan.",
    val exportMessage: String = "Laporan hanya dibuat saat Anda menekan tombol ekspor.",
)

/**
 * Coordinates prototype use cases and exposes immutable snapshots to the UI.
 * Potentially blocking gateway calls run on an injected application-scope
 * executor; no Activity or View reference is retained.
 */
class FocusPrototypeCoordinator(
    private val gateway: FocusPrototypeGateway,
    private val sessionStateStore: FocusSessionStateStore,
    private val worker: Executor = Executor { command -> command.run() },
) {
    private val lock = Any()
    private val observers = CopyOnWriteArraySet<(FocusPrototypeUiState) -> Unit>()

    @Volatile
    private var currentState = FocusPrototypeUiState(
        focusSessionMessage = sessionMessage(sessionStateStore.snapshot()),
        focusSessionRuntimeStatus = sessionStateStore.snapshot().sessionStatus,
    )

    @Suppress("unused")
    private val runtimeSubscription = sessionStateStore.observe { runtime ->
        updateState {
            it.copy(
                focusSessionMessage = sessionMessage(runtime),
                focusSessionRuntimeStatus = runtime.sessionStatus,
            )
        }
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

    /**
     * Adds only the activity explicitly returned by Android's system picker.
     * The package manager lookup is scoped to this one selected component.
     */
    fun addSelectedTargetApp(packageName: String, activityClassName: String) {
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            runtimeStatus == FocusSessionRuntimeStatus.STARTING
        ) {
            updateState {
                it.copy(targetAppsMessage = "Hentikan sesi aktif sebelum menambah aplikasi.")
            }
            return
        }
        if (packageName.isBlank() || activityClassName.isBlank()) {
            targetAppPickerUnavailable()
            return
        }
        if (state().selectableTargetApps.any { it.packageName == packageName }) {
            updateState {
                it.copy(targetAppsMessage = "Aplikasi tersebut sudah ada dalam daftar pilihan.")
            }
            return
        }
        if (state().targetAppsLoading) return

        updateState {
            it.copy(
                targetAppsLoading = true,
                targetAppsMessage = "Menambahkan aplikasi yang Anda pilih...",
            )
        }
        worker.execute {
            val resolution = runCatching {
                gateway.resolveSelectedTargetApp(packageName, activityClassName)
            }
            updateState { current ->
                val selectedApp = resolution.getOrNull()
                when {
                    resolution.isFailure -> current.copy(
                        targetAppsLoading = false,
                        targetAppsMessage = "Detail aplikasi tidak dapat dibaca. Anda dapat mencoba memilihnya lagi.",
                    )
                    selectedApp == null -> current.copy(
                        targetAppsLoading = false,
                        targetAppsMessage = "Aplikasi yang dipilih tidak dapat digunakan.",
                    )
                    current.selectableTargetApps.any { it.packageName == selectedApp.packageName } ->
                        current.copy(
                            targetAppsLoading = false,
                            targetAppsMessage = "Aplikasi tersebut sudah ada dalam daftar pilihan.",
                        )
                    else -> current.copy(
                        selectableTargetApps = (current.selectableTargetApps + selectedApp)
                            .sortedBy { it.displayName.lowercase() },
                        selectedTargetPackages = current.selectedTargetPackages + selectedApp.packageName,
                        targetAppsLoading = false,
                        targetAppsMessage = selectedApp.displayName + " ditambahkan ke pilihan.",
                    )
                }
            }
        }
    }

    fun targetAppPickerCancelled() {
        updateState {
            it.copy(
                targetAppsLoading = false,
                targetAppsMessage = if (it.selectableTargetApps.isEmpty()) {
                    "Belum ada aplikasi dipilih. Anda dapat menambahkannya kapan saja."
                } else {
                    "Pemilihan dibatalkan. Daftar pilihan sebelumnya tetap tersimpan di perangkat."
                },
            )
        }
    }

    fun targetAppPickerUnavailable() {
        updateState {
            it.copy(
                targetAppsLoading = false,
                targetAppsMessage = "Layar pemilihan aplikasi Android tidak tersedia di perangkat ini. Quran First tidak akan memindai seluruh daftar aplikasi.",
            )
        }
    }

    fun rejectOwnAppSelection() {
        updateState {
            it.copy(
                targetAppsLoading = false,
                targetAppsMessage = "Quran First tidak dapat dipilih sebagai aplikasi target.",
            )
        }
    }

    fun setTargetAppSelected(packageName: String, selected: Boolean) {
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            runtimeStatus == FocusSessionRuntimeStatus.STARTING
        ) {
            updateState {
                it.copy(targetAppsMessage = "Hentikan sesi aktif sebelum mengubah pilihan aplikasi.")
            }
            return
        }
        if (state().selectableTargetApps.none { it.packageName == packageName }) {
            updateState {
                it.copy(targetAppsMessage = "Aplikasi tersebut tidak ada dalam daftar pilihan.")
            }
            return
        }
        updateState { current ->
            if (selected) {
                current
            } else {
                current.copy(
                    selectableTargetApps = current.selectableTargetApps.filterNot {
                        it.packageName == packageName
                    },
                    selectedTargetPackages = current.selectedTargetPackages - packageName,
                    targetAppsMessage = "Aplikasi dihapus dari pilihan.",
                )
            }
        }
    }

    fun probeForegroundEvent() {
        if (!state().usageAccessGranted) {
            updateState { it.copy(focusProbeMessage = "Aktifkan Usage Access terlebih dahulu.") }
            return
        }
        updateState { it.copy(focusProbeMessage = "Memeriksa event aplikasi secara lokal...") }
        worker.execute {
            runCatching { gateway.latestForegroundApp() }
                .onSuccess { observation ->
                    val message = if (observation == null) {
                        "Belum ditemukan aplikasi yang dibuka sebelum Quran First dalam 5 menit terakhir. Buka aplikasi lain, kembali ke Quran First, lalu ulangi."
                    } else {
                        "Aplikasi terakhir sebelum Quran First dibuka: " + observation.packageName +
                            " (sekitar " + observation.ageSeconds + " detik lalu). Launcher diabaikan. Hanya ditampilkan sementara di perangkat ini."
                    }
                    updateState { it.copy(focusProbeMessage = message) }
                }
                .onFailure { failure ->
                    updateState {
                        it.copy(focusProbeMessage = "Uji event gagal (" +
                            failure.javaClass.simpleName + ").")
                    }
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
        }.getOrElse { ManualOverlayTestOutcome.FAILED }
        val message = when (outcome) {
            ManualOverlayTestOutcome.SHOWN ->
                "Overlay uji aktif. Pindah ke aplikasi lain untuk memeriksa apakah panel tetap terlihat."
            ManualOverlayTestOutcome.ALREADY_SHOWN ->
                "Overlay uji sudah aktif. Pindah ke aplikasi lain untuk memeriksanya."
            ManualOverlayTestOutcome.PERMISSION_REQUIRED ->
                "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android."
            ManualOverlayTestOutcome.FAILED -> "Gagal menampilkan overlay uji."
        }
        updateState { it.copy(overlayMessage = message) }
    }

    fun removeManualOverlayTest() {
        val removed = runCatching { gateway.removeManualOverlay() }.getOrDefault(false)
        updateState {
            it.copy(
                overlayMessage = if (removed) "Overlay uji sudah ditutup." else it.overlayMessage,
            )
        }
    }

    fun startFocusSession(): FocusSessionStartOutcome {
        val current = state()
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        val outcome = when {
            runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
                runtimeStatus == FocusSessionRuntimeStatus.STARTING ->
                FocusSessionStartOutcome.SessionAlreadyActive
            current.selectedTargetPackages.isEmpty() ->
                FocusSessionStartOutcome.TargetAppSelectionRequired
            else -> runCatching {
                gateway.startFocusSession(current.selectableTargetApps)
            }.getOrElse {
                FocusSessionStartOutcome.Failed(it.javaClass.simpleName)
            }
        }

        if (outcome == FocusSessionStartOutcome.Started) {
            sessionStateStore.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        }
        val message = when (outcome) {
            FocusSessionStartOutcome.Started ->
                "Permintaan memulai sesi dikirim. Pastikan notifikasi Quran First muncul."
            FocusSessionStartOutcome.TargetAppSelectionRequired ->
                "Pilih minimal satu aplikasi yang ingin dibatasi sebelum memulai sesi."
            FocusSessionStartOutcome.SelectedTargetAppsUnavailable ->
                "Salah satu aplikasi pilihan tidak lagi tersedia. Hapus pilihan itu, lalu pilih kembali dari Android."
            FocusSessionStartOutcome.SessionAlreadyActive ->
                "Sesi sudah aktif atau sedang dimulai. Hentikan sesi tersebut sebelum mengubah pilihan."
            FocusSessionStartOutcome.UsageAccessRequired ->
                "Aktifkan Usage Access sebelum memulai sesi uji."
            FocusSessionStartOutcome.OverlayPermissionRequired ->
                "Aktifkan izin overlay agar gerbang fokus otomatis dapat diuji."
            FocusSessionStartOutcome.NotificationPermissionRequired ->
                "Berikan izin notifikasi agar sesi fokus terlihat dan memiliki kontrol berhenti."
            FocusSessionStartOutcome.NotificationsDisabled ->
                "Notifikasi Quran First dinonaktifkan. Aktifkan notifikasi di Pengaturan Android."
            is FocusSessionStartOutcome.Failed ->
                "Gagal memulai sesi uji (" + outcome.reason + ")."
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
                    it.copy(focusSessionMessage = "Gagal mengirim perintah berhenti (" +
                        failure.javaClass.simpleName + ").")
                }
            }
    }

    fun exportDiagnostic(destination: String?) {
        if (destination.isNullOrBlank()) {
            updateState { it.copy(exportMessage = "Ekspor dibatalkan.") }
            return
        }
        updateState { it.copy(exportMessage = "Menyimpan laporan diagnostik di perangkat...") }
        val current = state()
        worker.execute {
            gateway.exportDiagnostic(
                destination = destination,
                usageAccessGranted = current.usageAccessGranted,
                overlayPermissionGranted = current.overlayPermissionGranted,
            ).onSuccess {
                updateState { it.copy(exportMessage = "Laporan diagnostik berhasil disimpan. Lampirkan file JSON ini di chat.") }
            }.onFailure { failure ->
                updateState {
                    it.copy(exportMessage = "Gagal mengekspor laporan (" +
                        failure.javaClass.simpleName + ").")
                }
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
