package com.quranfirst.app.application.focus

import java.time.Instant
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
    /** Launcher activity associated with this package in Android's in-app catalog. */
    val activityClassName: String = "",
    /** PNG icon loaded locally from the matching Android ResolveInfo. */
    val iconPngBase64: String = "",
    /** False when Android could not provide a trustworthy label and icon. */
    val metadataComplete: Boolean = true,
    /** Sanitized, package-free outcomes from the metadata lookup pipeline. */
    val metadataDiagnostics: List<TargetAppMetadataDiagnostic> = emptyList(),
    /** Legacy process-local alias flag; the active in-app picker does not request aliases. */
    val customDisplayName: Boolean = false,
)

data class TargetAppMetadataDiagnostic(
    val stage: String,
    val outcome: String,
)

sealed interface FocusSessionStartOutcome {
    data object Started : FocusSessionStartOutcome
    data object TargetAppSelectionRequired : FocusSessionStartOutcome
    data object TargetAppsLoading : FocusSessionStartOutcome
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

data class FocusDiagnosticEvent(
    val occurredAtUtc: String,
    val code: String,
    val status: String,
    val detail: String,
)

data class FocusDiagnosticSnapshot(
    val selectedAppCount: Int,
    val pickerOutcome: String,
    val foregroundProbeOutcome: String,
    val foregroundEventAgeBucket: String?,
    val manualOverlayOutcome: String,
    val events: List<FocusDiagnosticEvent>,
    val droppedEventCount: Int,
)

interface FocusPrototypeGateway {
    fun readCapabilities(): FocusPrototypeCapabilities
    fun launchableTargetApps(): List<SelectableTargetApp>
    fun resolveSelectedTargetApp(packageName: String, activityClassName: String): SelectableTargetApp?
    fun latestForegroundApp(targetPackages: Set<String>): ForegroundAppObservation?
    fun startFocusSession(selectedTargetApps: List<SelectableTargetApp>): FocusSessionStartOutcome
    fun stopFocusSession(): Result<Unit>
    fun showManualOverlay(onDismiss: () -> Unit): ManualOverlayTestOutcome
    fun removeManualOverlay(): Boolean
    fun exportDiagnostic(destination: String, snapshot: FocusDiagnosticSnapshot): Result<Unit>
}

data class FocusPrototypeUiState(
    val usageAccessGranted: Boolean = false,
    val overlayPermissionGranted: Boolean = false,
    val selectableTargetApps: List<SelectableTargetApp> = emptyList(),
    val selectedTargetPackages: Set<String> = emptySet(),
    /** Launcher catalog exists only while the in-app picker is open. */
    val launchableTargetApps: List<SelectableTargetApp> = emptyList(),
    val targetAppPickerOpen: Boolean = false,
    val focusSessionRuntimeStatus: FocusSessionRuntimeStatus = FocusSessionRuntimeStatus.STOPPED,
    val focusOverlayRuntimeStatus: BlockingOverlayRuntimeStatus = BlockingOverlayRuntimeStatus.NOT_ATTACHED,
    val targetAppsLoading: Boolean = false,
    val targetAppsMessage: String = "Belum ada aplikasi dipilih. Tekan Tambah aplikasi untuk memilih.",
    val focusProbeMessage: String = "Belum ada pengujian deteksi aplikasi.",
    val foregroundProbeOutcome: String = "NOT_TESTED",
    val foregroundEventAgeBucket: String? = null,
    val overlayMessage: String = "Overlay belum dijalankan.",
    val manualOverlayOutcome: String = "NOT_TESTED",
    val pickerOutcome: String = "NOT_TESTED",
    val focusSessionMessage: String = "Sesi uji belum dijalankan.",
    val exportMessage: String = "Laporan hanya dibuat saat Anda menekan tombol ekspor.",
) {
    val canProbeForegroundEvent: Boolean
        get() = !targetAppsLoading &&
            !targetAppPickerOpen &&
            usageAccessGranted &&
            selectedTargetPackages.isNotEmpty()

    val probeEligibilityMessage: String
        get() = when {
            targetAppsLoading -> "Sedang menambahkan aplikasi pilihan. Pengujian akan aktif setelah selesai."
            selectedTargetPackages.isEmpty() -> "Pilih minimal satu aplikasi target melalui tombol Tambah aplikasi."
            !usageAccessGranted -> "Aktifkan Usage Access untuk menguji deteksi aplikasi target."
            else -> focusProbeMessage
        }

    val canStartFocusSession: Boolean
        get() = !targetAppsLoading &&
            !targetAppPickerOpen &&
            usageAccessGranted &&
            overlayPermissionGranted &&
            selectedTargetPackages.isNotEmpty() &&
            focusSessionRuntimeStatus != FocusSessionRuntimeStatus.RUNNING &&
            focusSessionRuntimeStatus != FocusSessionRuntimeStatus.STARTING &&
            !(focusSessionRuntimeStatus == FocusSessionRuntimeStatus.LIMITED &&
                focusOverlayRuntimeStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED)

    val focusSessionEligibilityMessage: String
        get() = when {
            targetAppPickerOpen -> "Tutup daftar aplikasi sebelum memulai sesi fokus uji."
            targetAppsLoading -> "Sedang memuat daftar aplikasi pilihan. Sesi dapat dimulai setelah selesai."
            focusSessionRuntimeStatus == FocusSessionRuntimeStatus.LIMITED &&
                focusOverlayRuntimeStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED ->
                "Sesi sebelumnya belum dapat dipastikan berhenti. Gunakan Hentikan sesi pada notifikasi sebelum memulai kembali."
            selectedTargetPackages.isEmpty() -> "Pilih minimal satu aplikasi target melalui tombol Tambah aplikasi."
            !usageAccessGranted -> "Aktifkan Usage Access sebelum memulai sesi fokus uji."
            !overlayPermissionGranted -> "Aktifkan izin overlay sebelum memulai sesi fokus uji."
            focusSessionRuntimeStatus == FocusSessionRuntimeStatus.RUNNING ||
                focusSessionRuntimeStatus == FocusSessionRuntimeStatus.STARTING ->
                "Sesi sedang aktif atau dimulai. Hentikan sesi sebelum mengubah pilihan."
            else -> focusSessionMessage
        }
}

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
    private val diagnosticLock = Any()
    private val diagnosticEvents = ArrayDeque<FocusDiagnosticEvent>()
    private var droppedDiagnosticEvents = 0

    @Volatile
    private var currentState = FocusPrototypeUiState(
        focusSessionMessage = sessionMessage(sessionStateStore.snapshot()),
        focusSessionRuntimeStatus = sessionStateStore.snapshot().sessionStatus,
        focusOverlayRuntimeStatus = sessionStateStore.snapshot().overlayStatus,
    )

    @Suppress("unused")
    private val runtimeSubscription = sessionStateStore.observe { runtime ->
        recordDiagnosticEvent(
            "FOCUS_RUNTIME_STATE",
            runtime.sessionStatus.name,
            "Overlay runtime status: " + runtime.overlayStatus.name + ".",
        )
        updateState {
            it.copy(
                focusSessionMessage = sessionMessage(runtime),
                focusSessionRuntimeStatus = runtime.sessionStatus,
                focusOverlayRuntimeStatus = runtime.overlayStatus,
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
                recordDiagnosticEvent(
                    "SPECIAL_ACCESS_REFRESH",
                    "COMPLETED",
                    "Usage Access=" + (if (capabilities.usageAccessGranted) "GRANTED" else "NOT_GRANTED") +
                        "; overlay=" + (if (capabilities.overlayPermissionGranted) "GRANTED" else "NOT_GRANTED") + ".",
                )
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
     * Loads the launcher catalog only after the user opens the in-app picker.
     * The list is temporary presentation data and is cleared when the picker
     * closes. Only checked entries become selected Focus targets.
     */
    fun openTargetAppPicker() {
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            runtimeStatus == FocusSessionRuntimeStatus.STARTING
        ) {
            updateState {
                it.copy(targetAppsMessage = "Hentikan sesi aktif sebelum mengubah pilihan aplikasi.")
            }
            return
        }
        if (state().targetAppsLoading) return

        updateState {
            it.copy(
                targetAppsLoading = true,
                targetAppPickerOpen = false,
                launchableTargetApps = emptyList(),
                targetAppsMessage = "Memuat aplikasi yang tersedia di perangkat...",
            )
        }
        worker.execute {
            val loaded = runCatching { gateway.launchableTargetApps() }
            loaded.onSuccess { apps ->
                val normalizedApps = apps
                    .asSequence()
                    .filter { it.packageName.isNotBlank() }
                    .distinctBy { it.packageName }
                    .sortedBy { it.displayName.lowercase() }
                    .toList()
                val availablePackages = normalizedApps.mapTo(linkedSetOf()) { it.packageName }
                recordDiagnosticEvent(
                    "APP_CATALOG",
                    "LOADED",
                    "Daftar launcher dimuat secara lokal dan sementara.",
                )
                updateState { current ->
                    val remainingSelections = current.selectableTargetApps.filter {
                        it.packageName in availablePackages
                    }
                    val remainingPackages = current.selectedTargetPackages intersect availablePackages
                    val removedUnavailableSelection =
                        remainingSelections.size != current.selectableTargetApps.size
                    current.copy(
                        selectableTargetApps = remainingSelections,
                        selectedTargetPackages = remainingPackages,
                        launchableTargetApps = normalizedApps,
                        targetAppPickerOpen = true,
                        targetAppsLoading = false,
                        targetAppsMessage = when {
                            removedUnavailableSelection ->
                                "Pilihan yang tidak lagi tersedia di launcher telah dihapus. Pilih aplikasi yang ingin dibatasi, lalu tekan Selesai."
                            normalizedApps.isEmpty() ->
                                "Tidak ada aplikasi dengan ikon launcher yang dapat ditampilkan."
                            else ->
                                "Pilih aplikasi yang ingin dibatasi, lalu tekan Selesai."
                        },
                    )
                }
            }.onFailure {
                recordDiagnosticEvent(
                    "APP_CATALOG",
                    "FAILED",
                    "Daftar launcher tidak dapat dimuat.",
                )
                updateState {
                    it.copy(
                        launchableTargetApps = emptyList(),
                        targetAppPickerOpen = false,
                        targetAppsLoading = false,
                        targetAppsMessage = "Daftar aplikasi tidak dapat dimuat. Coba buka pemilih kembali.",
                    )
                }
            }
        }
    }

    /** Clears the full temporary launcher catalog when the picker is dismissed. */
    fun closeTargetAppPicker() {
        updateState {
            it.copy(
                launchableTargetApps = emptyList(),
                targetAppPickerOpen = false,
                targetAppsLoading = false,
                targetAppsMessage = if (it.selectableTargetApps.isEmpty()) {
                    "Belum ada aplikasi dipilih. Tambahkan aplikasi dari daftar."
                } else {
                    "Pilihan aplikasi diperbarui."
                },
            )
        }
    }

    /** Adds/removes only a row currently present in the in-memory launcher catalog. */
    fun setCatalogTargetAppSelected(packageName: String, selected: Boolean) {
        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            runtimeStatus == FocusSessionRuntimeStatus.STARTING
        ) {
            updateState {
                it.copy(targetAppsMessage = "Hentikan sesi aktif sebelum mengubah pilihan aplikasi.")
            }
            return
        }

        val current = state()
        val candidate = current.launchableTargetApps.firstOrNull {
            it.packageName == packageName
        }
        if (!current.targetAppPickerOpen || candidate == null) {
            updateState {
                it.copy(targetAppsMessage = "Aplikasi tidak tersedia dalam daftar yang sedang dibuka.")
            }
            return
        }

        if (selected && current.selectedTargetPackages.contains(packageName)) return
        if (!selected && !current.selectedTargetPackages.contains(packageName)) return

        recordDiagnosticEvent(
            "APP_SELECTION",
            if (selected) "ADDED_FROM_CATALOG" else "REMOVED_FROM_CATALOG",
            "Pilihan launcher diperbarui secara lokal; identitas tidak dicatat.",
        )
        updateState { latest ->
            if (selected) {
                if (latest.selectedTargetPackages.contains(packageName)) {
                    latest
                } else {
                    latest.copy(
                        selectableTargetApps = (latest.selectableTargetApps + candidate)
                            .distinctBy { it.packageName }
                            .sortedBy { it.displayName.lowercase() },
                        selectedTargetPackages = latest.selectedTargetPackages + packageName,
                        targetAppsMessage = "Aplikasi ditambahkan ke pilihan.",
                    )
                }
            } else {
                latest.copy(
                    selectableTargetApps = latest.selectableTargetApps.filterNot {
                        it.packageName == packageName
                    },
                    selectedTargetPackages = latest.selectedTargetPackages - packageName,
                    targetAppsMessage = "Aplikasi dihapus dari pilihan.",
                )
            }
        }
    }

    /**
     * Legacy selected-component enrichment path retained for resolver regression
     * tests; the active UI uses openTargetAppPicker() and the scoped launcher catalog.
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
            recordDiagnosticEvent("APP_SELECTION", "DUPLICATE", "Pilihan sudah ada; tidak ditambahkan dua kali.")
            updateState {
                it.copy(targetAppsMessage = "Aplikasi tersebut sudah ada dalam daftar pilihan.")
            }
            return
        }
        if (state().targetAppsLoading) return

        recordDiagnosticEvent("APP_PICKER_RESULT", "COMPONENT_RECEIVED", "Android mengembalikan satu pilihan; identitas tidak dicatat.")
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
            val candidateApp = resolution.getOrNull()
            val resolvedApp = candidateApp?.takeIf {
                // Never allow a resolver fallback to silently substitute a
                // different launcher activity/package for the picked identity.
                it.packageName == packageName &&
                    it.activityClassName == activityClassName
            }
            if (resolution.isFailure || resolvedApp == null) {
                recordDiagnosticEvent(
                    "APP_SELECTION",
                    "METADATA_UNAVAILABLE",
                    "Pilihan dipertahankan; metadata aplikasi tidak dapat dibaca.",
                )
            }

            val resolvedLabel = resolvedApp?.displayName
                ?.takeIf {
                    it.isNotBlank() && !it.equals(packageName, ignoreCase = true)
                }
            val displayName = resolvedLabel ?: "Nama aplikasi tidak tersedia"
            val iconPngBase64 = resolvedApp?.iconPngBase64.orEmpty()
            val metadataComplete = resolvedApp != null &&
                resolvedApp.metadataComplete &&
                resolvedLabel != null &&
                iconPngBase64.isNotBlank()
            val selectedApp = SelectableTargetApp(
                packageName = packageName,
                displayName = displayName,
                activityClassName = activityClassName,
                iconPngBase64 = iconPngBase64,
                metadataComplete = metadataComplete,
                metadataDiagnostics = resolvedApp?.metadataDiagnostics.orEmpty(),
            )

            val pipelineOutcome = when {
                resolution.isFailure -> "RESOLVER_FAILED"
                candidateApp == null -> "NO_RESULT"
                resolvedApp == null -> "IDENTITY_MISMATCH"
                metadataComplete -> "COMPLETE"
                else -> "PARTIAL"
            }
            val metadataStages = selectedApp.metadataDiagnostics
            recordDiagnosticEvent(
                "APP_METADATA_LOOKUP",
                pipelineOutcome,
                "Tahap=" + metadataDiagnosticSummary(metadataStages.take(7)) +
                    "; identitas aplikasi tidak dicatat.",
            )
            recordDiagnosticEvent(
                "APP_METADATA_PRESENTATION",
                pipelineOutcome,
                "Tahap=" + metadataDiagnosticSummary(metadataStages.drop(7)) +
                    "; identitas aplikasi tidak dicatat.",
            )

            updateState { current ->
                if (current.selectableTargetApps.any { it.packageName == packageName }) {
                    recordDiagnosticEvent(
                        "APP_SELECTION",
                        "DUPLICATE",
                        "Pilihan sudah ada; tidak ditambahkan dua kali.",
                    )
                    current.copy(
                        targetAppsLoading = false,
                        pickerOutcome = "DUPLICATE",
                        targetAppsMessage = "Aplikasi tersebut sudah ada dalam daftar pilihan.",
                    )
                } else {
                    val newCount = current.selectableTargetApps.size + 1
                    val pickerOutcome = if (metadataComplete) "APP_ADDED" else "APP_ADDED_METADATA_PARTIAL"
                    val diagnosticStatus = if (metadataComplete) "ADDED" else "ADDED_METADATA_PARTIAL"
                    recordDiagnosticEvent(
                        "APP_SELECTION",
                        diagnosticStatus,
                        "Satu pilihan baru ditambahkan. Jumlah pilihan: " + newCount + ".",
                    )
                    current.copy(
                        selectableTargetApps = (current.selectableTargetApps + selectedApp)
                            .sortedBy { it.displayName.lowercase() },
                        selectedTargetPackages = current.selectedTargetPackages + packageName,
                        targetAppsLoading = false,
                        pickerOutcome = pickerOutcome,
                        targetAppsMessage = if (metadataComplete) {
                            "$displayName ditambahkan ke pilihan."
                        } else {
                            "Aplikasi pilihan ditambahkan. Nama atau ikon tidak dapat dibaca; target tetap aktif berdasarkan pilihan Anda."
                        },
                    )
                }
            }
        }
    }

    /**
     * Changes only the local presentation label. The selected package and
     * component remain authoritative and are never replaced by the alias.
     * The label is held in process memory and is excluded from diagnostics.
     */
    fun renameSelectedTargetApp(packageName: String, displayName: String) {
        val normalizedName = displayName
            .trim()
            .replace(Regex("\\s+"), " ")
            .take(40)
        if (normalizedName.isBlank()) {
            updateState {
                it.copy(targetAppsMessage = "Nama tampilan tidak boleh kosong.")
            }
            return
        }

        val runtimeStatus = sessionStateStore.snapshot().sessionStatus
        if (runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
            runtimeStatus == FocusSessionRuntimeStatus.STARTING
        ) {
            updateState {
                it.copy(targetAppsMessage = "Hentikan sesi aktif sebelum mengubah nama aplikasi.")
            }
            return
        }

        updateState { current ->
            if (current.selectableTargetApps.none { it.packageName == packageName }) {
                current.copy(targetAppsMessage = "Aplikasi pilihan tidak ditemukan.")
            } else {
                recordDiagnosticEvent(
                    "APP_DISPLAY_NAME",
                    "UPDATED",
                    "Nama tampilan lokal diperbarui; identitas aplikasi tidak dicatat.",
                )
                current.copy(
                    selectableTargetApps = current.selectableTargetApps.map { app ->
                        if (app.packageName == packageName) {
                            app.copy(displayName = normalizedName, customDisplayName = true)
                        } else {
                            app
                        }
                    }.sortedBy { it.displayName.lowercase() },
                    targetAppsMessage = "Nama tampilan diperbarui. Perubahan hanya berlaku selama Quran First tetap terbuka.",
                )
            }
        }
    }

    fun targetAppPickerCancelled() {
        recordDiagnosticEvent("APP_PICKER_RESULT", "CANCELLED", "Pengguna membatalkan pemilihan di layar Android.")
        updateState {
            it.copy(
                targetAppsLoading = false,
                pickerOutcome = "CANCELLED",
                targetAppsMessage = if (it.selectableTargetApps.isEmpty()) {
                    "Belum ada aplikasi dipilih. Anda dapat menambahkannya kapan saja."
                } else {
                    "Pemilihan dibatalkan. Daftar pilihan sebelumnya tetap tersimpan di perangkat."
                },
            )
        }
    }

    fun targetAppPickerUnavailable() {
        recordDiagnosticEvent("APP_PICKER_RESULT", "UNAVAILABLE", "Picker sistem tidak tersedia.")
        updateState {
            it.copy(
                targetAppsLoading = false,
                pickerOutcome = "UNAVAILABLE",
                targetAppsMessage = "Layar pemilihan aplikasi Android tidak tersedia di perangkat ini. Quran First tidak akan memindai seluruh daftar aplikasi.",
            )
        }
    }

    fun rejectOwnAppSelection() {
        recordDiagnosticEvent("APP_SELECTION", "OWN_APP_REJECTED", "Quran First tidak diterima sebagai aplikasi target.")
        updateState {
            it.copy(
                targetAppsLoading = false,
                pickerOutcome = "OWN_APP_REJECTED",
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
        val remainingCount = state().selectedTargetPackages.size - 1
        if (!selected) {
            recordDiagnosticEvent("APP_SELECTION", "REMOVED", "Satu pilihan dihapus. Jumlah tersisa: " + remainingCount + ".")
        }
        updateState { current ->
            if (selected) {
                current
            } else {
                current.copy(
                    pickerOutcome = "APP_REMOVED",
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
        val current = state()
        if (current.targetAppsLoading) {
            updateState {
                it.copy(
                    focusProbeMessage = "Tunggu sampai aplikasi pilihan selesai ditambahkan.",
                    foregroundProbeOutcome = "TARGETS_LOADING",
                    foregroundEventAgeBucket = null,
                )
            }
            return
        }
        if (!current.usageAccessGranted) {
            recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "PERMISSION_REQUIRED", "Usage Access belum aktif.")
            updateState {
                it.copy(
                    focusProbeMessage = "Aktifkan Usage Access terlebih dahulu.",
                    foregroundProbeOutcome = "PERMISSION_REQUIRED",
                    foregroundEventAgeBucket = null,
                )
            }
            return
        }

        val selectedApps = current.selectableTargetApps
        val targetPackages = selectedApps.mapTo(linkedSetOf()) { it.packageName }
        if (targetPackages.isEmpty()) {
            recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "TARGET_SELECTION_REQUIRED", "Belum ada aplikasi target dipilih.")
            updateState {
                it.copy(
                    focusProbeMessage = "Pilih minimal satu aplikasi target sebelum menguji deteksi.",
                    foregroundProbeOutcome = "TARGET_SELECTION_REQUIRED",
                    foregroundEventAgeBucket = null,
                )
            }
            return
        }

        recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "STARTED", "Pemeriksaan event aplikasi target dimulai.")
        updateState {
            it.copy(
                focusProbeMessage = "Memeriksa aplikasi target terakhir secara lokal...",
                foregroundProbeOutcome = "CHECKING",
                foregroundEventAgeBucket = null,
            )
        }
        worker.execute {
            runCatching { gateway.latestForegroundApp(targetPackages) }
                .onSuccess { observation ->
                    if (observation == null) {
                        recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "NO_TARGET_EVENT", "Tidak ada event aplikasi target pada jendela pemeriksaan.")
                        updateState {
                            it.copy(
                                focusProbeMessage = "Belum ada aplikasi pilihan yang terdeteksi sebelum Quran First dibuka dalam 5 menit terakhir. Buka salah satu aplikasi pilihan, kembali ke Quran First, lalu ulangi.",
                                foregroundProbeOutcome = "NO_EVENT",
                                foregroundEventAgeBucket = null,
                            )
                        }
                    } else {
                        val bucket = when {
                            observation.ageSeconds < 10 -> "UNDER_10_SECONDS"
                            observation.ageSeconds < 60 -> "10_TO_59_SECONDS"
                            observation.ageSeconds < 300 -> "1_TO_4_MINUTES"
                            else -> "5_MINUTES_OR_MORE"
                        }
                        val selectedApp = selectedApps.firstOrNull {
                            it.packageName == observation.packageName
                        }
                        if (selectedApp == null) {
                            recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "UNMATCHED_EVENT", "Event tidak cocok dengan pilihan pengguna.")
                            updateState {
                                it.copy(
                                    focusProbeMessage = "Event ditemukan, tetapi tidak cocok dengan aplikasi target yang dipilih.",
                                    foregroundProbeOutcome = "UNMATCHED_EVENT",
                                    foregroundEventAgeBucket = null,
                                )
                            }
                        } else {
                            recordDiagnosticEvent(
                                "FOREGROUND_EVENT_PROBE",
                                "TARGET_EVENT_FOUND",
                                "Aplikasi target ditemukan; identitas tidak dicatat; kelompok umur: " + bucket + ".",
                            )
                            updateState {
                                it.copy(
                                    focusProbeMessage = selectedApp.displayName +
                                        " adalah aplikasi target terakhir yang digunakan, terdeteksi " +
                                        observation.ageSeconds + " detik sebelum Quran First dibuka.",
                                    foregroundProbeOutcome = "EVENT_FOUND",
                                    foregroundEventAgeBucket = bucket,
                                )
                            }
                        }
                    }
                }
                .onFailure { failure ->
                    recordDiagnosticEvent("FOREGROUND_EVENT_PROBE", "FAILED", "Pemeriksaan gagal: " + failure.javaClass.simpleName + ".")
                    updateState {
                        it.copy(
                            focusProbeMessage = "Uji event gagal (" + failure.javaClass.simpleName + ").",
                            foregroundProbeOutcome = "FAILED",
                            foregroundEventAgeBucket = null,
                        )
                    }
                }
        }
    }

    fun showManualOverlayTest() {
        if (!state().overlayPermissionGranted) {
            recordDiagnosticEvent("MANUAL_OVERLAY", "PERMISSION_REQUIRED", "Izin overlay belum aktif.")
            updateState {
                it.copy(
                    overlayMessage = "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android.",
                    manualOverlayOutcome = "PERMISSION_REQUIRED",
                )
            }
            return
        }
        val outcome = runCatching {
            gateway.showManualOverlay {
                recordDiagnosticEvent("MANUAL_OVERLAY", "DISMISSED", "Overlay ditutup melalui tombol pada panel.")
                updateState {
                    it.copy(
                        overlayMessage = "Overlay uji sudah ditutup.",
                        manualOverlayOutcome = "DISMISSED",
                    )
                }
            }
        }.getOrElse { ManualOverlayTestOutcome.FAILED }
        val status = outcome.name
        recordDiagnosticEvent("MANUAL_OVERLAY", status, "Hasil operasi overlay manual.")
        val message = when (outcome) {
            ManualOverlayTestOutcome.SHOWN ->
                "Overlay uji aktif. Pindah ke aplikasi lain untuk memeriksa apakah panel tetap terlihat."
            ManualOverlayTestOutcome.ALREADY_SHOWN ->
                "Overlay uji sudah aktif. Pindah ke aplikasi lain untuk memeriksanya."
            ManualOverlayTestOutcome.PERMISSION_REQUIRED ->
                "Izin overlay belum aktif. Aktifkan melalui Pengaturan Android."
            ManualOverlayTestOutcome.FAILED -> "Gagal menampilkan overlay uji."
        }
        updateState {
            it.copy(overlayMessage = message, manualOverlayOutcome = status)
        }
    }

    fun removeManualOverlayTest() {
        val removed = runCatching { gateway.removeManualOverlay() }.getOrDefault(false)
        recordDiagnosticEvent("MANUAL_OVERLAY", if (removed) "REMOVED" else "NOT_REMOVED", "Perintah penutupan overlay manual selesai.")
        updateState {
            it.copy(
                overlayMessage = if (removed) "Overlay uji sudah ditutup." else it.overlayMessage,
                manualOverlayOutcome = if (removed) "REMOVED" else "NOT_REMOVED",
            )
        }
    }

    fun startFocusSession(): FocusSessionStartOutcome {
        val current = state()
        val runtimeSnapshot = sessionStateStore.snapshot()
        val runtimeStatus = runtimeSnapshot.sessionStatus
        val overlayCleanupUnconfirmed =
            runtimeSnapshot.overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED
        val outcome = when {
            runtimeStatus == FocusSessionRuntimeStatus.RUNNING ||
                runtimeStatus == FocusSessionRuntimeStatus.STARTING ||
                (runtimeStatus == FocusSessionRuntimeStatus.LIMITED && overlayCleanupUnconfirmed) ->
                FocusSessionStartOutcome.SessionAlreadyActive
            current.targetAppsLoading || current.targetAppPickerOpen ->
                FocusSessionStartOutcome.TargetAppsLoading
            current.selectedTargetPackages.isEmpty() || current.selectableTargetApps.isEmpty() ->
                FocusSessionStartOutcome.TargetAppSelectionRequired
            else -> runCatching {
                gateway.startFocusSession(current.selectableTargetApps)
            }.getOrElse {
                FocusSessionStartOutcome.Failed(it.javaClass.simpleName)
            }
        }

        recordDiagnosticEvent("FOCUS_SESSION_START", outcome::class.simpleName ?: "UNKNOWN", "Permintaan memulai sesi uji.")
        if (outcome == FocusSessionStartOutcome.Started) {
            sessionStateStore.updateSessionStatus(FocusSessionRuntimeStatus.STARTING)
        }
        val message = when (outcome) {
            FocusSessionStartOutcome.Started ->
                "Permintaan memulai sesi dikirim. Pastikan notifikasi Quran First muncul."
            FocusSessionStartOutcome.TargetAppSelectionRequired ->
                "Pilih minimal satu aplikasi yang ingin dibatasi sebelum memulai sesi."
            FocusSessionStartOutcome.TargetAppsLoading ->
                if (current.targetAppPickerOpen) {
                    "Tutup daftar aplikasi sebelum memulai sesi fokus."
                } else {
                    "Tunggu sampai aplikasi target selesai ditambahkan sebelum memulai sesi."
                }
            FocusSessionStartOutcome.SelectedTargetAppsUnavailable ->
                "Salah satu aplikasi pilihan tidak lagi tersedia. Hapus pilihan itu, lalu pilih kembali dari Android."
            FocusSessionStartOutcome.SessionAlreadyActive ->
                if (runtimeStatus == FocusSessionRuntimeStatus.LIMITED) {
                    "Sesi sebelumnya belum dapat dipastikan berhenti. Gunakan Hentikan sesi pada notifikasi sebelum memulai kembali."
                } else {
                    "Sesi sudah aktif atau sedang dimulai. Hentikan sesi tersebut sebelum mengubah pilihan."
                }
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
        recordDiagnosticEvent("POST_NOTIFICATIONS", "DENIED", "Izin notifikasi runtime ditolak.")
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
            recordDiagnosticEvent("FOCUS_SESSION_STOP", "NOT_ACTIVE", "Tidak ada sesi aktif saat perintah berhenti diminta.")
            updateState { it.copy(focusSessionMessage = "Tidak ada sesi uji yang sedang berjalan.") }
            return
        }
        gateway.stopFocusSession()
            .onSuccess {
                recordDiagnosticEvent("FOCUS_SESSION_STOP", "REQUESTED", "Perintah berhenti dikirim ke service.")
                updateState {
                    it.copy(focusSessionMessage = "Perintah berhenti dikirim. Periksa notifikasi untuk memastikan sesi berakhir.")
                }
            }
            .onFailure { failure ->
                recordDiagnosticEvent("FOCUS_SESSION_STOP", "FAILED", "Perintah berhenti gagal: " + failure.javaClass.simpleName + ".")
                updateState {
                    it.copy(focusSessionMessage = "Gagal mengirim perintah berhenti (" +
                        failure.javaClass.simpleName + ").")
                }
            }
    }

    fun diagnosticSnapshot(): FocusDiagnosticSnapshot {
        val current = state()
        val eventSnapshot = synchronized(diagnosticLock) { diagnosticEvents.toList() }
        val dropped = synchronized(diagnosticLock) { droppedDiagnosticEvents }
        return FocusDiagnosticSnapshot(
            selectedAppCount = current.selectedTargetPackages.size,
            pickerOutcome = current.pickerOutcome,
            foregroundProbeOutcome = current.foregroundProbeOutcome,
            foregroundEventAgeBucket = current.foregroundEventAgeBucket,
            manualOverlayOutcome = current.manualOverlayOutcome,
            events = eventSnapshot,
            droppedEventCount = dropped,
        )
    }

    /**
     * Only fixed uppercase stage/result tokens may enter an exportable event.
     * Package names, labels, exception messages and arbitrary resolver text
     * are deliberately rejected at this boundary.
     */
    private fun metadataDiagnosticSummary(
        diagnostics: List<TargetAppMetadataDiagnostic>,
    ): String {
        fun isSafeToken(value: String): Boolean =
            value.isNotEmpty() &&
                value.length <= 36 &&
                value.all { it in 'A'..'Z' || it in '0'..'9' || it == '_' }

        val compactStageNames = mapOf(
            "LAUNCHER_GLOBAL_LIST" to "L_ALL_LIST",
            "LAUNCHER_GLOBAL_LIST_COUNT" to "L_ALL_COUNT",
            "LAUNCHER_GLOBAL_MATCH" to "L_ALL_MATCH",
            "LAUNCHER_SERVICE" to "L_SERVICE",
            "LAUNCHER_RESOLVE" to "L_RESOLVE",
            "LAUNCHER_LIST" to "L_LIST",
            "PACKAGE_MANAGER_ACTIVITY" to "PM_ACTIVITY",
            "LAUNCHER_APPLICATION_INFO" to "L_APP_INFO",
            "LAUNCHER_GET_APP_INFO" to "L_GET_APP",
            "PACKAGE_MANAGER_APP_INFO" to "PM_APP_INFO",
            "APPLICATION_LABEL" to "APP_LABEL",
            "LAUNCHER_ACTIVITY_LABEL" to "L_ACTIVITY_LABEL",
            "PACKAGE_MANAGER_ACTIVITY_LABEL" to "PM_ACTIVITY_LABEL",
            "LAUNCHER_BADGED_ICON" to "L_ICON",
            "APPLICATION_ICON" to "APP_ICON",
            "PACKAGE_MANAGER_ACTIVITY_ICON" to "PM_ICON",
            "ICON_ENCODING" to "PNG_ENCODING",
        )
        val compactOutcomes = mapOf(
            "NO_LAUNCHER_ACTIVITY" to "NO_LAUNCHER",
            "NO_APPLICATION_INFO" to "NO_APP_INFO",
            "NO_ACTIVITY_INFO" to "NO_ACTIVITY",
            "NOT_NEEDED_DIRECT_MATCH" to "SKIP_MATCH",
            "SERVICE_UNAVAILABLE" to "NO_SERVICE",
            "SECURITY_EXCEPTION" to "SECURITY",
            "INVALID_ARGUMENT" to "INVALID_ARG",
            "PNG_COMPRESSION_FAILED" to "PNG_FAIL",
            "BITMAP_ALLOCATION_FAILED" to "BITMAP_FAIL",
            "DRAWABLE_CLONE_FAILED" to "CLONE_FAIL",
            "BASE64_ENCODING_FAILED" to "BASE64_FAIL",
        )
        val summary = diagnostics.mapNotNull { item ->
            val compactStage = compactStageNames[item.stage]
            val compactOutcome = compactOutcomes[item.outcome] ?: item.outcome
            if (compactStage != null && isSafeToken(item.stage) && isSafeToken(item.outcome)) {
                compactStage + "=" + compactOutcome
            } else {
                null
            }
        }.joinToString(";")
        return summary.ifBlank { "STAGES_NOT_REPORTED" }.take(180)
    }

    private fun recordDiagnosticEvent(code: String, status: String, detail: String) {
        synchronized(diagnosticLock) {
            if (diagnosticEvents.size >= 100) {
                diagnosticEvents.removeFirst()
                droppedDiagnosticEvents += 1
            }
            diagnosticEvents.addLast(
                FocusDiagnosticEvent(
                    occurredAtUtc = Instant.now().toString(),
                    code = code.take(64),
                    status = status.take(40),
                    detail = detail.take(240),
                ),
            )
        }
    }

    fun exportDiagnostic(destination: String?) {
        if (destination.isNullOrBlank()) {
            recordDiagnosticEvent("DIAGNOSTIC_EXPORT", "CANCELLED", "Penyimpanan file dibatalkan.")
            updateState { it.copy(exportMessage = "Ekspor dibatalkan.") }
            return
        }
        recordDiagnosticEvent("DIAGNOSTIC_EXPORT", "REQUESTED", "Pengguna meminta laporan Focus lokal.")
        updateState { it.copy(exportMessage = "Menyimpan laporan pengujian Focus di perangkat...") }
        val snapshot = diagnosticSnapshot()
        worker.execute {
            gateway.exportDiagnostic(destination, snapshot).onSuccess {
                recordDiagnosticEvent("DIAGNOSTIC_EXPORT", "SAVED", "Laporan Focus berhasil disimpan.")
                updateState {
                    it.copy(exportMessage = "Laporan JSON berhasil disimpan. Tinjau isinya sebelum membagikan ringkasan.")
                }
            }.onFailure { failure ->
                recordDiagnosticEvent("DIAGNOSTIC_EXPORT", "FAILED", "Ekspor gagal: " + failure.javaClass.simpleName + ".")
                updateState {
                    it.copy(exportMessage = "Gagal mengekspor laporan (" + failure.javaClass.simpleName + ").")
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
                if (runtime.overlayStatus != BlockingOverlayRuntimeStatus.NOT_ATTACHED) {
                    "Sesi dibatasi dan status gerbang belum dipastikan tertutup. Gunakan Hentikan sesi pada notifikasi sebelum memulai kembali."
                } else {
                    "Sesi uji tidak aktif karena runtime atau izin terbatas. Periksa notifikasi dan izin Android."
                }
        }
}
