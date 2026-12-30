package com.quranfirst.app.application.focus

import java.util.concurrent.Executor

/**
 * Owns target-app selection use cases independently from Focus runtime,
 * capability probing and diagnostic export orchestration.
 *
 * The parent coordinator remains the single observable UI state owner.
 */
internal class FocusTargetAppSelectionCoordinator(
    private val gateway: FocusPrototypeGateway,
    private val sessionStateStore: FocusSessionStateStore,
    private val worker: Executor,
    private val stateProvider: () -> FocusPrototypeUiState,
    private val updateStateCallback: ((FocusPrototypeUiState) -> FocusPrototypeUiState) -> Unit,
    private val diagnosticEventCallback: (String, String, String) -> Unit,
    private val metadataSummaryCallback: (List<TargetAppMetadataDiagnostic>) -> String,
) {
    private fun state(): FocusPrototypeUiState = stateProvider()

    private fun updateState(reducer: (FocusPrototypeUiState) -> FocusPrototypeUiState) =
        updateStateCallback(reducer)

    private fun recordDiagnosticEvent(code: String, status: String, detail: String) =
        diagnosticEventCallback(code, status, detail)

    private fun metadataDiagnosticSummary(diagnostics: List<TargetAppMetadataDiagnostic>) =
        metadataSummaryCallback(diagnostics)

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

 }
