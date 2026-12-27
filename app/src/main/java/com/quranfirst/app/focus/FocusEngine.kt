package com.quranfirst.app.focus

/**
 * Pure in-memory focus policy. Android services and UI are adapters around this
 * class; this engine never reads UsageStats, displays overlays, stores data, or
 * communicates with a verifier.
 */
enum class FocusPhase {
    IDLE,
    FOCUSING,
    GATE_REQUIRED,
}

data class FocusSnapshot(
    val phase: FocusPhase = FocusPhase.IDLE,
    val targetPackages: Set<String> = emptySet(),
    val lastTargetPackage: String? = null,
)

class FocusEngine(
    private val ownPackageName: String,
) {
    private var snapshot = FocusSnapshot()

    fun current(): FocusSnapshot = snapshot

    fun start(targetPackages: Set<String>): FocusSnapshot {
        require(targetPackages.isNotEmpty()) { "Pilih minimal satu aplikasi target." }
        require(targetPackages.none(String::isBlank)) { "Nama paket aplikasi tidak boleh kosong." }
        require(ownPackageName !in targetPackages) { "Quran First tidak dapat menjadi aplikasi target." }
        snapshot = FocusSnapshot(
            phase = FocusPhase.FOCUSING,
            targetPackages = targetPackages.toSet(),
        )
        return snapshot
    }

    fun onForegroundPackage(packageName: String): FocusSnapshot {
        if (snapshot.phase == FocusPhase.IDLE || packageName == ownPackageName) return snapshot
        if (packageName in snapshot.targetPackages) {
            snapshot = snapshot.copy(
                phase = FocusPhase.GATE_REQUIRED,
                lastTargetPackage = packageName,
            )
        }
        return snapshot
    }

    /**
     * Called only by the explicit reading-flow coordinator after its own
     * completion policy has been satisfied. The verifier itself has no access
     * to this engine or to Android permissions/overlay controls.
     */
    fun acknowledgeReadingRequirement(): FocusSnapshot {
        if (snapshot.phase == FocusPhase.GATE_REQUIRED) {
            snapshot = snapshot.copy(phase = FocusPhase.FOCUSING, lastTargetPackage = null)
        }
        return snapshot
    }

    fun stop(): FocusSnapshot {
        snapshot = FocusSnapshot()
        return snapshot
    }
}
